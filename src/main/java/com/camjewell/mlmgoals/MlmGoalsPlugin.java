package com.camjewell.mlmgoals;

import com.google.common.collect.ImmutableSet;
import com.google.inject.Provides;
import java.util.EnumSet;
import java.util.Set;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

/**
 * Tracks progress toward a Mining level goal and toward Prospector Percy's Nugget Shop rewards,
 * and estimates how many more Motherlode Mine sacks each will take.
 */
@Slf4j
@PluginDescriptor(
	name = "Motherlode Mine Goals",
	description = "Predicts how many Motherlode Mine sacks until a Mining level or a Nugget Shop reward",
	tags = {"mlm", "motherlode", "mining", "nuggets", "prospector", "overlay", "goal"}
)
public class MlmGoalsPlugin extends Plugin
{
	/**
	 * Every region the Motherlode Mine (lower and upper level) spans, matching RuneLite's built-in
	 * Motherlode plugin. The bank chest and deposit box are inside these too.
	 */
	private static final Set<Integer> MLM_REGIONS = ImmutableSet.of(
		14679, 14680, 14681, 14935, 14936, 14937, 15191, 15192, 15193);

	private static final int TICKS_PER_MINUTE = 100;

	/**
	 * Leaving the mine for longer than this abandons the sack in progress, so XP from somewhere
	 * else (or a long break) never ends up in the per-sack averages.
	 */
	private static final int MAX_AWAY_TICKS = 2 * TICKS_PER_MINUTE;

	/**
	 * A sack is timed from the moment the previous one was emptied, so the first inventory of
	 * pay-dirt counts. If the first pay-dirt takes longer than this to reach the sack, the player
	 * was doing something else in between, so the sack is recorded without a time.
	 */
	private static final int MAX_LEAD_IN_TICKS = 10 * TICKS_PER_MINUTE;

	/**
	 * How many ticks apart a nugget gain and a drop in the sack's count can be and still be the
	 * same search of the sack. The inventory and the sack count can update in either order, and
	 * a tick apart; a bank withdrawal can't come this soon after a search.
	 */
	private static final int SACK_LOOT_WINDOW_TICKS = 2;

	private static final String KEY_BANK_NUGGETS = "bankNuggets";
	private static final String KEY_HISTORY = "sackHistory";
	private static final String KEY_OWNED_ITEMS = "ownedItems";
	private static final String KEY_UPPER_LEVEL = "upperLevelOwned";
	private static final String KEY_SUPER_HOPPER = "superHopperOwned";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private MlmGoalsConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private Notifier notifier;

	@Inject
	private LevelOverlay levelOverlay;

	@Inject
	private GoalOverlay goalOverlay;

	@Inject
	private EstimateOverlay estimateOverlay;

	private final Goal goal = new Goal();
	private final SackHistory history = new SackHistory();

	private int inventoryNuggets = -1;
	private int bankNuggets = -1;
	private int inventoryPaydirt = 0;
	private boolean sackUpgraded = false;

	/**
	 * Item rewards (prospector pieces, bags) the player has: what was in the bank when it was last
	 * opened, plus anything seen in the inventory or worn since. Saved per character.
	 */
	private final Set<RewardItem> ownedItems = EnumSet.noneOf(RewardItem.class);

	/**
	 * The upper level and its hopper have no varbit of their own, so they're remembered (per
	 * character) the first time the player is seen using them.
	 */
	private boolean upperLevelOwned = false;
	private boolean superHopperOwned = false;

	private int tickCounter = 0;

	/**
	 * Pay-dirt in the sack as last read inside the mine, or -1 until it's been read since logging
	 * in. The first read only sets this baseline; changes are counted from then on.
	 */
	private int sackPaydirt = -1;

	private int sackStartTick = -1;
	private int sackStartXp = -1;
	private int firstPaydirtTick = -1;
	private int sackPaydirtTotal = 0;
	private int sackNuggets = 0;

	/**
	 * Nuggets only ever come out of the sack, as the sack's count drops. A nugget gain is held
	 * here until that drop is seen (see {@link #SACK_LOOT_WINDOW_TICKS}), and dropped if it never
	 * is - a bank withdrawal, say.
	 */
	private int pendingNuggets = 0;
	private int pendingNuggetsTick = -1;
	private int lastSackDropTick = -1;

	/**
	 * The tick an emptied sack gets recorded, one tick after it hits 0, so nuggets that arrive
	 * with the very last search of a small sack still count toward it.
	 */
	private int finishAtTick = -1;
	private int ticksAway = 0;

	private boolean previouslyMetThreshold = false;

	private Double paydirtPerSack;
	private Double xpPerSack;
	private boolean ratesObserved;
	private Double minutesPerSack;

	@Provides
	MlmGoalsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(MlmGoalsConfig.class);
	}

	@Override
	protected void startUp()
	{
		overlayManager.add(levelOverlay);
		overlayManager.add(goalOverlay);
		overlayManager.add(estimateOverlay);
		resetTracking();
		previouslyMetThreshold = false;
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				loadProfile();
				ItemContainer inventory = client.getItemContainer(InventoryID.INV);
				inventoryNuggets = countItem(inventory, ItemID.MOTHERLODE_NUGGET);
				inventoryPaydirt = countItem(inventory, ItemID.PAYDIRT);
				addOwnedItems(inventory);
				addOwnedItems(client.getItemContainer(InventoryID.WORN));
			}
			refresh();
		});
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(levelOverlay);
		overlayManager.remove(goalOverlay);
		overlayManager.remove(estimateOverlay);
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		loadProfile();
		refresh();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			// A sack in progress can't be watched across a logout or hop, so drop it rather than
			// pair its start with some later sack's end.
			resetTracking();
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		tickCounter++;
		sackUpgraded = client.getVarbitValue(VarbitID.MOTHERLODE_BIGGERSACK) == 1;
		boolean atMlm = isAtMlm();
		if (atMlm)
		{
			updateSack(client.getVarbitValue(VarbitID.MOTHERLODE_SACK_TRANSMIT));
			if (isUpstairs())
			{
				setUpperLevelOwned();
			}
		}
		else if (finishAtTick >= 0 && tickCounter >= finishAtTick)
		{
			finishAtTick = -1;
			finishSack();
		}
		if (pendingNuggets > 0 && tickCounter - pendingNuggetsTick > SACK_LOOT_WINDOW_TICKS)
		{
			log.debug("Ignored {} nuggets that didn't come from the sack", pendingNuggets);
			pendingNuggets = 0;
		}
		trackTimeAway(atMlm);
		refresh();
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.INV)
		{
			ItemContainer inventory = event.getItemContainer();
			int paydirt = countItem(inventory, ItemID.PAYDIRT);
			// The only way to get rid of pay-dirt upstairs is the upper level's own hopper, and it
			// refuses deposits until it's been bought.
			if (paydirt < inventoryPaydirt && isAtMlm() && isUpstairs())
			{
				setSuperHopperOwned();
			}
			inventoryPaydirt = paydirt;
			addOwnedItems(inventory);
			int nuggets = countItem(inventory, ItemID.MOTHERLODE_NUGGET);
			if (inventoryNuggets >= 0)
			{
				onInventoryNuggetsChanged(nuggets - inventoryNuggets);
			}
			inventoryNuggets = nuggets;
		}
		else if (event.getContainerId() == InventoryID.WORN)
		{
			addOwnedItems(event.getItemContainer());
		}
		else if (event.getContainerId() == InventoryID.BANK)
		{
			setBankNuggets(countItem(event.getItemContainer(), ItemID.MOTHERLODE_NUGGET));
			// A full picture of what's owned, so anything sold or destroyed since drops out again.
			ownedItems.clear();
			addOwnedItems(event.getItemContainer());
			addOwnedItems(client.getItemContainer(InventoryID.INV));
			addOwnedItems(client.getItemContainer(InventoryID.WORN));
			saveOwnedItems();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!event.getGroup().equals(MlmGoalsConfig.CONFIG_GROUP))
		{
			return;
		}
		if (MlmGoalsConfig.RESET_AVERAGES_KEY.equals(event.getKey()))
		{
			if (config.resetAverages())
			{
				configManager.setConfiguration(MlmGoalsConfig.CONFIG_GROUP, MlmGoalsConfig.RESET_AVERAGES_KEY, false);
				clientThread.invokeLater(this::resetAverages);
			}
			return;
		}
		clientThread.invokeLater(this::refresh);
	}

	Goal getGoal()
	{
		return goal;
	}

	SackHistory getHistory()
	{
		return history;
	}

	/**
	 * @return true once the bank has been opened (this session or a previous one) so banked
	 * nuggets are included, or the manual total is in use
	 */
	boolean isBankNuggetsKnown()
	{
		return config.useManualNuggets() || bankNuggets >= 0;
	}

	/**
	 * @return true once the sack has been read since logging in
	 */
	boolean isSackKnown()
	{
		return sackPaydirt >= 0;
	}

	int getSackPaydirt()
	{
		return Math.max(sackPaydirt, 0);
	}

	int getSackCapacity()
	{
		return sackUpgraded ? Goal.UPGRADED_SACK_SIZE : Goal.SACK_SIZE;
	}

	/**
	 * @return pay-dirt already mined but not yet searched out of the sack - in the sack and in the
	 * inventory - which is where the next nuggets will come from
	 */
	int getPaydirtWaiting()
	{
		return getSackPaydirt() + inventoryPaydirt;
	}

	/**
	 * @return average pay-dirt per sack from recent sacks, else the sack's capacity
	 */
	Double getPaydirtPerSack()
	{
		return paydirtPerSack;
	}

	/**
	 * @return average Mining XP per sack from recent sacks, else a full sack's mining XP
	 */
	Double getXpPerSack()
	{
		return xpPerSack;
	}

	/**
	 * @return true if the per-sack rates come from recorded sacks rather than the full-sack
	 * fallback
	 */
	boolean isRatesObserved()
	{
		return ratesObserved;
	}

	/**
	 * @return average real-world minutes per sack from recent sacks, or null if none were timed
	 */
	Double getMinutesPerSack()
	{
		return minutesPerSack;
	}

	Double getNuggetsPerSack()
	{
		return history.averageNuggets(config.sacksWindow());
	}

	/**
	 * @return rewards the player already has, which drop out of the tracked total
	 */
	Set<RewardItem> getOwnedRewards()
	{
		Set<RewardItem> owned = EnumSet.noneOf(RewardItem.class);
		owned.addAll(ownedItems);
		if (upperLevelOwned)
		{
			owned.add(RewardItem.UPPER_LEVEL);
		}
		if (superHopperOwned)
		{
			owned.add(RewardItem.SUPER_HOPPER);
		}
		if (sackUpgraded)
		{
			owned.add(RewardItem.SACK_UPGRADE);
		}
		return owned;
	}

	/**
	 * The upper level is the mine's restricted area: the ladders switch between their climbable
	 * and blocked variants on this varbit. Being up there at all means access was bought.
	 */
	private boolean isUpstairs()
	{
		return client.getVarbitValue(VarbitID.MOTHERLODE_IN_RESTRICTED_AREA) == 1;
	}

	boolean isAtMlm()
	{
		Player player = client.getLocalPlayer();
		return player != null && MLM_REGIONS.contains(player.getWorldLocation().getRegionID());
	}

	private void refresh()
	{
		int nuggets = config.useManualNuggets()
			? config.manualNuggets()
			: Math.max(inventoryNuggets, 0) + Math.max(bankNuggets, 0);
		int xp = client.getGameState() == GameState.LOGGED_IN ? client.getSkillExperience(Skill.MINING) : goal.getCurrentXp();
		goal.recalculate(config, nuggets, xp, getOwnedRewards());
		updateAverages();
		checkThresholdNotification();
	}

	/**
	 * Recomputed once per tick rather than per overlay frame. Until a sack is recorded, a full sack
	 * of the player's size stands in, with only the 60 XP per pay-dirt mined (the cleaning bonus
	 * varies by level, so it's left to the real averages).
	 */
	private void updateAverages()
	{
		int window = config.sacksWindow();
		Double observedPaydirt = history.averagePaydirt(window);
		ratesObserved = observedPaydirt != null;
		if (ratesObserved)
		{
			paydirtPerSack = observedPaydirt;
			xpPerSack = history.averageXp(window);
		}
		else
		{
			paydirtPerSack = (double) getSackCapacity();
			xpPerSack = (double) getSackCapacity() * Goal.XP_PER_PAYDIRT;
		}

		Double ticks = history.averageTicks(window);
		minutesPerSack = ticks == null ? null : ticks / TICKS_PER_MINUTE;
	}

	/**
	 * Follows the sack's pay-dirt count. A sack is only recorded if it was watched from empty:
	 * a sack already part-full when tracking began (plugin turned on, logged in, or come back to
	 * after a long time away) would drag the averages down, so it's left out entirely.
	 */
	private void updateSack(int sack)
	{
		if (sackPaydirt < 0)
		{
			sackPaydirt = sack;
			if (sack == 0)
			{
				startSack();
			}
			return;
		}

		if (sack < sackPaydirt)
		{
			lastSackDropTick = tickCounter;
			if (pendingNuggets > 0 && tickCounter - pendingNuggetsTick <= SACK_LOOT_WINDOW_TICKS)
			{
				addSackNuggets(pendingNuggets);
			}
			pendingNuggets = 0;
		}

		// An emptied sack is recorded a tick late (see finishAtTick), or straight away if pay-dirt
		// is already arriving for the next one.
		if (finishAtTick >= 0 && (sack > 0 || tickCounter >= finishAtTick))
		{
			finishAtTick = -1;
			finishSack();
		}

		if (sack > sackPaydirt)
		{
			if (sackStartTick >= 0)
			{
				sackPaydirtTotal += sack - sackPaydirt;
				if (firstPaydirtTick < 0)
				{
					firstPaydirtTick = tickCounter;
				}
			}
		}
		else if (sack == 0 && sackPaydirt > 0)
		{
			finishAtTick = tickCounter + 1;
		}
		else if (sack == 0 && sackStartTick < 0 && finishAtTick < 0)
		{
			// Back from a long time away with an empty sack: start watching again from here.
			startSack();
		}
		sackPaydirt = sack;
	}

	private void startSack()
	{
		sackStartTick = tickCounter;
		sackStartXp = client.getSkillExperience(Skill.MINING);
		firstPaydirtTick = -1;
		sackPaydirtTotal = 0;
		sackNuggets = 0;
		ticksAway = 0;
	}

	private void finishSack()
	{
		if (sackStartTick >= 0 && sackPaydirtTotal > 0)
		{
			int xp = Math.max(client.getSkillExperience(Skill.MINING) - sackStartXp, 0);
			boolean timed = firstPaydirtTick >= 0 && firstPaydirtTick - sackStartTick <= MAX_LEAD_IN_TICKS;
			int ticks = timed ? tickCounter - sackStartTick : SackHistory.UNKNOWN;

			// More nuggets than pay-dirt is impossible, so a miscount is recorded as unknown rather
			// than skewing the nuggets-per-sack average.
			int nuggets = sackNuggets <= sackPaydirtTotal ? sackNuggets : SackHistory.UNKNOWN;
			history.add(new SackHistory.Sample(xp, sackPaydirtTotal, nuggets, ticks));
			configManager.setRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, KEY_HISTORY, history.serialize());
			log.debug("Recorded MLM sack: xp={} paydirt={} nuggets={} ticks={}", xp, sackPaydirtTotal, sackNuggets, ticks);
		}
		else
		{
			log.debug("Skipped MLM sack not watched from empty");
		}
		startSack();
	}

	/**
	 * Counts consecutive ticks spent outside the mine while a sack is being tracked, and abandons
	 * it past {@link #MAX_AWAY_TICKS}.
	 */
	private void trackTimeAway(boolean atMlm)
	{
		if (sackStartTick < 0 || atMlm)
		{
			ticksAway = 0;
			return;
		}
		if (++ticksAway > MAX_AWAY_TICKS)
		{
			log.debug("Left the Motherlode Mine mid-sack; it won't count toward averages");
			sackStartTick = -1;
			ticksAway = 0;
		}
	}

	/**
	 * Nuggets gained count toward the sack in progress only if the sack was searched within
	 * {@link #SACK_LOOT_WINDOW_TICKS}, since that's the only place they come from - so bank withdrawals,
	 * trades and the like are never mistaken for sack loot. Nuggets put in the deposit box are
	 * added to the remembered bank count, since the deposit box never shows the bank's contents.
	 */
	private void onInventoryNuggetsChanged(int delta)
	{
		if (delta > 0)
		{
			if (lastSackDropTick >= 0 && tickCounter - lastSackDropTick <= SACK_LOOT_WINDOW_TICKS)
			{
				addSackNuggets(delta);
			}
			else
			{
				pendingNuggets += delta;
				pendingNuggetsTick = tickCounter;
			}
		}
		else if (delta < 0 && bankNuggets >= 0 && isVisible(InterfaceID.BankDepositbox.UNIVERSE))
		{
			setBankNuggets(bankNuggets - delta);
		}
	}

	private void addSackNuggets(int nuggets)
	{
		if (sackStartTick >= 0)
		{
			sackNuggets += nuggets;
		}
	}

	private boolean isVisible(int componentId)
	{
		Widget widget = client.getWidget(componentId);
		return widget != null && !widget.isHidden();
	}

	/**
	 * Forgets every recorded sack, so the per-sack averages start over. Nuggets are left alone;
	 * they're facts, not averages. A sack in progress is kept and becomes the first sample of the
	 * new baseline.
	 */
	private void resetAverages()
	{
		history.clear();
		configManager.unsetRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, KEY_HISTORY);
		log.debug("Reset MLM sack averages");
		refresh();
	}

	private void resetTracking()
	{
		sackPaydirt = -1;
		sackStartTick = -1;
		sackStartXp = -1;
		firstPaydirtTick = -1;
		sackPaydirtTotal = 0;
		sackNuggets = 0;
		ticksAway = 0;
		pendingNuggets = 0;
		pendingNuggetsTick = -1;
		lastSackDropTick = -1;
		finishAtTick = -1;
		inventoryNuggets = -1;
		// Zero rather than the last count, so the inventory emptying during a hop or logout can't
		// look like a deposit into the upper hopper.
		inventoryPaydirt = 0;
	}

	/**
	 * Adds the item rewards found in the container. Saved only when something new turns up, since
	 * the inventory changes constantly while mining.
	 */
	private void addOwnedItems(ItemContainer container)
	{
		if (container == null)
		{
			return;
		}
		boolean changed = false;
		for (Item item : container.getItems())
		{
			RewardItem reward = RewardItem.ownedBy(item.getId());
			if (reward != null && ownedItems.add(reward))
			{
				changed = true;
				log.debug("Found owned MLM reward: {}", reward);
			}
		}
		if (changed)
		{
			saveOwnedItems();
		}
	}

	private void saveOwnedItems()
	{
		StringBuilder sb = new StringBuilder();
		for (RewardItem reward : ownedItems)
		{
			if (sb.length() > 0)
			{
				sb.append(',');
			}
			sb.append(reward.name());
		}
		configManager.setRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, KEY_OWNED_ITEMS, sb.toString());
	}

	private void setUpperLevelOwned()
	{
		if (!upperLevelOwned)
		{
			upperLevelOwned = true;
			configManager.setRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, KEY_UPPER_LEVEL, true);
			log.debug("Upper level access detected");
		}
	}

	private void setSuperHopperOwned()
	{
		if (!superHopperOwned)
		{
			superHopperOwned = true;
			configManager.setRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, KEY_SUPER_HOPPER, true);
			log.debug("Upper level hopper detected");
		}
	}

	private void setBankNuggets(int nuggets)
	{
		if (nuggets != bankNuggets)
		{
			bankNuggets = nuggets;
			configManager.setRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, KEY_BANK_NUGGETS, nuggets);
		}
	}

	private void loadProfile()
	{
		Integer bank = readProfileInt(KEY_BANK_NUGGETS);
		bankNuggets = bank != null ? bank : -1;
		history.deserialize(configManager.getRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, KEY_HISTORY));

		upperLevelOwned = Boolean.parseBoolean(configManager.getRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, KEY_UPPER_LEVEL));
		superHopperOwned = Boolean.parseBoolean(configManager.getRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, KEY_SUPER_HOPPER));

		ownedItems.clear();
		String owned = configManager.getRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, KEY_OWNED_ITEMS);
		if (owned != null && !owned.isEmpty())
		{
			for (String name : owned.split(","))
			{
				try
				{
					ownedItems.add(RewardItem.valueOf(name.trim()));
				}
				catch (IllegalArgumentException e)
				{
					// a reward removed in a later version; skip it
				}
			}
		}
	}

	private Integer readProfileInt(String key)
	{
		String value = configManager.getRSProfileConfiguration(MlmGoalsConfig.CONFIG_GROUP, key);
		if (value == null)
		{
			return null;
		}
		try
		{
			return Integer.parseInt(value);
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	private void checkThresholdNotification()
	{
		boolean nowMet = goal.isMetThreshold();
		if (nowMet && !previouslyMetThreshold)
		{
			notifier.notify(config.thresholdNotification(),
				"You have enough golden nuggets to purchase your selected Motherlode Mine rewards.");
		}
		previouslyMetThreshold = nowMet;
	}

	private static int countItem(ItemContainer container, int itemId)
	{
		if (container == null)
		{
			return 0;
		}
		int count = 0;
		for (Item item : container.getItems())
		{
			if (item.getId() == itemId)
			{
				count += item.getQuantity();
			}
		}
		return count;
	}
}
