package com.camjewell.mlmgoals;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.runelite.api.Experience;

/**
 * Aggregates the ticked Nugget Shop rewards into one combined nugget target, tracks the Mining
 * level/XP target, and holds the pure math the estimate overlay uses to turn "nuggets or XP still
 * needed" into "sacks still needed".
 *
 * The reward chain is nuggets -> pay-dirt -> sacks: shop items cost golden nuggets, nuggets only
 * come (randomly) out of cleaned pay-dirt, and pay-dirt is cleaned a sackful at a time.
 */
class Goal
{
	/**
	 * Each cleaned pay-dirt has a flat 1/32 (3.125%) chance of a golden nugget at every Mining
	 * level, per the OSRS Wiki's Golden nugget page (since the November 2023 change; before that it
	 * was usually 7/256).
	 */
	static final double NUGGETS_PER_PAYDIRT = 1.0 / 32.0;

	/**
	 * Mining XP for each pay-dirt mined. Cleaning bonus XP (from the ore inside) is on top of this
	 * and varies with level, so it's left to the observed per-sack average.
	 */
	static final int XP_PER_PAYDIRT = 60;

	static final int SACK_SIZE = 108;
	static final int UPGRADED_SACK_SIZE = 189;

	private final List<RewardItem> selected = new ArrayList<>();
	private final List<RewardItem> skippedOwned = new ArrayList<>();
	private String displayName = "";
	private RewardItem representativeItem = RewardItem.NONE;

	private int nuggetGoal = 0;
	private int nuggetsOwned = 0;
	private boolean metThreshold = false;

	private boolean levelGoalEnabled = false;
	private int currentXp = 0;
	private int currentLevel = 1;
	private int targetXp = 0;
	private int targetLevel = 1;
	private boolean targetXpOverride = false;

	List<RewardItem> getSelected()
	{
		return selected;
	}

	/**
	 * @return rewards ticked in the config but left out of the total because they're already owned
	 */
	List<RewardItem> getSkippedOwned()
	{
		return skippedOwned;
	}

	String getDisplayName()
	{
		return displayName;
	}

	RewardItem getRepresentativeItem()
	{
		return representativeItem;
	}

	int getNuggetGoal()
	{
		return nuggetGoal;
	}

	int getNuggetsOwned()
	{
		return nuggetsOwned;
	}

	int getNuggetsRemaining()
	{
		return Math.max(nuggetGoal - nuggetsOwned, 0);
	}

	double getNuggetProgress()
	{
		return nuggetGoal == 0 ? 1.0 : Math.min((double) nuggetsOwned / nuggetGoal, 1.0);
	}

	boolean isMetThreshold()
	{
		return metThreshold;
	}

	boolean isLevelGoalEnabled()
	{
		return levelGoalEnabled;
	}

	int getCurrentXp()
	{
		return currentXp;
	}

	int getCurrentLevel()
	{
		return currentLevel;
	}

	int getTargetXp()
	{
		return targetXp;
	}

	int getTargetLevel()
	{
		return targetLevel;
	}

	/**
	 * @return true if the target is an exact XP amount rather than a level
	 */
	boolean isTargetXpOverride()
	{
		return targetXpOverride;
	}

	int getXpRemaining()
	{
		return Math.max(targetXp - currentXp, 0);
	}

	double getXpProgress()
	{
		return targetXp == 0 ? 1.0 : Math.min((double) currentXp / targetXp, 1.0);
	}

	/**
	 * @param owned rewards the player already has, which drop out of the goal so the nuggets
	 *              spent on them don't show up as lost progress
	 */
	void recalculate(MlmGoalsConfig config, int nuggetsOwned, int currentXp, Set<RewardItem> owned)
	{
		selected.clear();
		skippedOwned.clear();
		addIfTicked(config.trackProspectorHelmet(), RewardItem.PROSPECTOR_HELMET, owned);
		addIfTicked(config.trackProspectorJacket(), RewardItem.PROSPECTOR_JACKET, owned);
		addIfTicked(config.trackProspectorLegs(), RewardItem.PROSPECTOR_LEGS, owned);
		addIfTicked(config.trackProspectorBoots(), RewardItem.PROSPECTOR_BOOTS, owned);
		addIfTicked(config.trackCoalBag(), RewardItem.COAL_BAG, owned);
		addIfTicked(config.trackGemBag(), RewardItem.GEM_BAG, owned);
		addIfTicked(config.trackUpperLevel(), RewardItem.UPPER_LEVEL, owned);
		addIfTicked(config.trackSuperHopper(), RewardItem.SUPER_HOPPER, owned);
		addIfTicked(config.trackSackUpgrade(), RewardItem.SACK_UPGRADE, owned);

		if (selected.isEmpty())
		{
			displayName = "";
			representativeItem = RewardItem.NONE;
		}
		else if (selected.size() == 1)
		{
			displayName = selected.get(0).itemName();
			representativeItem = selected.get(0);
		}
		else
		{
			displayName = selected.size() + " rewards";
			representativeItem = selected.get(0);
		}

		int goal = 0;
		for (RewardItem item : selected)
		{
			goal += item.nuggetCost();
		}
		this.nuggetGoal = goal;
		this.nuggetsOwned = nuggetsOwned;
		this.metThreshold = !selected.isEmpty() && nuggetsOwned >= nuggetGoal;

		this.levelGoalEnabled = config.trackLevelGoal();
		this.currentXp = currentXp;
		// getLevelForXp() goes up to virtual level 126; only real levels are meaningful here.
		this.currentLevel = Math.min(Experience.getLevelForXp(currentXp), Experience.MAX_REAL_LEVEL);
		this.targetXpOverride = config.targetXp() > 0;
		if (targetXpOverride)
		{
			this.targetXp = Math.min(config.targetXp(), Experience.MAX_SKILL_XP);
			this.targetLevel = Math.min(Experience.getLevelForXp(this.targetXp), Experience.MAX_REAL_LEVEL);
		}
		else
		{
			// 0 means "next level", so the default is useful at any level without configuring.
			int level = config.targetLevel() > 0 ? config.targetLevel() : currentLevel + 1;
			this.targetLevel = Math.max(2, Math.min(level, Experience.MAX_REAL_LEVEL));
			this.targetXp = Experience.getXpForLevel(this.targetLevel);
		}
	}

	private void addIfTicked(boolean ticked, RewardItem reward, Set<RewardItem> owned)
	{
		if (!ticked)
		{
			return;
		}
		if (owned.contains(reward))
		{
			skippedOwned.add(reward);
		}
		else
		{
			selected.add(reward);
		}
	}

	/**
	 * @return expected pay-dirt to clean for the given nuggets
	 */
	static int paydirtForNuggets(int nuggetsRemaining)
	{
		if (nuggetsRemaining <= 0)
		{
			return 0;
		}
		// The epsilon keeps floating-point noise from rounding an exact answer up by one.
		return (int) Math.ceil(nuggetsRemaining / NUGGETS_PER_PAYDIRT - 1e-9);
	}

	/**
	 * @param paydirtNeeded  pay-dirt still to clean for the nugget goal
	 * @param paydirtWaiting pay-dirt already mined toward it but not yet searched out of the sack
	 * @param perSack        pay-dirt cleaned per sack, or null if unknown
	 * @return sacks remaining (0 if what's waiting already covers it), or null without a rate
	 */
	static Integer sacksForPaydirt(int paydirtNeeded, int paydirtWaiting, Double perSack)
	{
		return roundUp(sacksForDeficit(paydirtNeeded - paydirtWaiting, perSack));
	}

	/**
	 * @return sacks to gain {@code xpRemaining}, 0 if already there, or null without a rate
	 */
	static Integer sacksForXp(int xpRemaining, Double xpPerSack)
	{
		return roundUp(sacksForDeficit(xpRemaining, xpPerSack));
	}

	private static Integer roundUp(Double sacks)
	{
		return sacks == null ? null : (int) Math.ceil(sacks - 1e-9);
	}

	private static Double sacksForDeficit(double deficit, Double perSack)
	{
		if (deficit <= 0)
		{
			return 0.0;
		}
		if (perSack == null || perSack <= 0)
		{
			return null;
		}
		return deficit / perSack;
	}
}
