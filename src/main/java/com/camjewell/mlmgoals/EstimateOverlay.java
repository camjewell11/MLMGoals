package com.camjewell.mlmgoals;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import net.runelite.client.util.QuantityFormatter;

/**
 * Estimates how many more sacks until the level and reward goals are met, from rolling averages
 * over the player's last {@link MlmGoalsConfig#sacksWindow()} sacks:
 * <ul>
 *     <li>Level: XP still needed / average Mining XP per sack.</li>
 *     <li>Reward: nuggets still needed x 32 = pay-dirt needed; minus the pay-dirt already waiting in
 *     the sack and inventory; divided by average pay-dirt per sack.</li>
 * </ul>
 * Until a sack is recorded, a full sack of the player's size stands in, shown in gray. Rows are
 * kept short so they fit the narrow default width; the supporting detail is in a hover tooltip.
 */
class EstimateOverlay extends OverlayPanel
{
	private static final Color ASSUMED_COLOR = Color.LIGHT_GRAY;

	private final MlmGoalsPlugin plugin;
	private final MlmGoalsConfig config;
	private final Client client;
	private final TooltipManager tooltipManager;

	@Inject
	EstimateOverlay(MlmGoalsPlugin plugin, MlmGoalsConfig config, Client client, TooltipManager tooltipManager)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		this.client = client;
		this.tooltipManager = tooltipManager;

		setPosition(OverlayPosition.TOP_RIGHT);
		setPriority(PRIORITY_LOW);
		panelComponent.setPreferredSize(new Dimension(GoalOverlay.PREFERRED_WIDTH, 0));
		panelComponent.setBorder(new Rectangle(3, 3, 3, 3));
		panelComponent.setGap(new Point(0, 2));
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showEstimatesOverlay())
		{
			return null;
		}

		Goal goal = plugin.getGoal();
		boolean showRewards = !goal.getSelected().isEmpty();
		if (!showRewards && !goal.isLevelGoalEnabled())
		{
			return null;
		}
		if (config.onlyShowAtMlm() && !plugin.isAtMlm())
		{
			return null;
		}

		graphics.setFont(FontManager.getRunescapeSmallFont());

		panelComponent.getChildren().add(LineComponent.builder()
			.left("Sacks remaining")
			.leftFont(FontManager.getRunescapeBoldFont())
			.build());

		if (goal.isLevelGoalEnabled())
		{
			addLevelRow(goal);
		}
		Integer paydirtNeeded = showRewards ? addRewardRow(goal) : null;

		Dimension dimension = super.render(graphics);

		// getBounds() is where the overlay was last drawn, which is where the mouse is pointing.
		net.runelite.api.Point mouse = client.getMouseCanvasPosition();
		if (mouse != null && getBounds().contains(mouse.getX(), mouse.getY()))
		{
			tooltipManager.add(new Tooltip(basisTooltip(paydirtNeeded)));
		}

		return dimension;
	}

	private void addLevelRow(Goal goal)
	{
		String label = goal.isTargetXpOverride()
			? QuantityFormatter.quantityToStackSize(goal.getTargetXp()) + " xp:"
			: "Level " + goal.getTargetLevel() + ":";

		int xpRemaining = goal.getXpRemaining();
		if (xpRemaining <= 0)
		{
			addRow(label, "Done", Color.GREEN);
			return;
		}

		Integer sacks = Goal.sacksForXp(xpRemaining, plugin.getXpPerSack());
		if (sacks == null)
		{
			addRow(label, "fill a sack", Color.GRAY);
			return;
		}
		addRow(label, formatSacks(sacks), plugin.isRatesObserved() ? Color.WHITE : ASSUMED_COLOR);
	}

	/**
	 * @return the pay-dirt still needed (shown in the tooltip), or null if the goal is met
	 */
	private Integer addRewardRow(Goal goal)
	{
		int nuggetsRemaining = goal.getNuggetsRemaining();
		if (nuggetsRemaining <= 0)
		{
			addRow("Rewards:", "Done", Color.GREEN);
			return null;
		}

		int paydirtNeeded = Goal.paydirtForNuggets(nuggetsRemaining);
		Integer sacks = Goal.sacksForPaydirt(paydirtNeeded, plugin.getPaydirtWaiting(), plugin.getPaydirtPerSack());
		if (sacks == null)
		{
			addRow("Rewards:", "fill a sack", Color.GRAY);
		}
		else if (sacks == 0)
		{
			addRow("Rewards:", "Search sack", Color.GREEN);
		}
		else
		{
			addRow("Rewards:", formatSacks(sacks), plugin.isRatesObserved() ? Color.WHITE : ASSUMED_COLOR);
		}
		return paydirtNeeded;
	}

	/**
	 * Hover text saying what the estimates are based on, so a wild number from one unusual sack
	 * reads as such.
	 */
	private String basisTooltip(Integer paydirtNeeded)
	{
		List<String> lines = new ArrayList<>();
		if (paydirtNeeded != null)
		{
			lines.add("Pay-dirt needed: " + QuantityFormatter.formatNumber(paydirtNeeded));
			lines.add("Nugget chance: 1/" + Math.round(1 / Goal.NUGGETS_PER_PAYDIRT) + " per pay-dirt");
			if (plugin.getPaydirtWaiting() > 0)
			{
				lines.add("Already mined: " + QuantityFormatter.formatNumber(plugin.getPaydirtWaiting()) + " pay-dirt");
			}
		}

		int sacks = plugin.getHistory().countInWindow(config.sacksWindow());
		if (sacks == 0)
		{
			lines.add("No sacks recorded yet");
			lines.add("Assuming full " + plugin.getSackCapacity() + " pay-dirt sacks (gray)");
			return String.join("</br>", lines);
		}

		lines.add("Averaged over: " + sacks + (sacks == 1 ? " sack" : " sacks"));
		if (plugin.getPaydirtPerSack() != null)
		{
			lines.add(String.format("Pay-dirt / sack: %.0f", plugin.getPaydirtPerSack()));
		}
		if (plugin.getXpPerSack() != null)
		{
			lines.add("XP / sack: " + QuantityFormatter.quantityToStackSize(Math.round(plugin.getXpPerSack())));
		}
		if (plugin.getNuggetsPerSack() != null)
		{
			lines.add(String.format("Nuggets / sack: %.1f", plugin.getNuggetsPerSack()));
		}
		if (plugin.getMinutesPerSack() != null)
		{
			lines.add(String.format("Time / sack: %.1f min", plugin.getMinutesPerSack()));
		}
		return String.join("</br>", lines);
	}

	private String formatSacks(int sacks)
	{
		String text = QuantityFormatter.formatNumber(sacks);
		if (config.showTimeEstimates() && plugin.getMinutesPerSack() != null)
		{
			text += " (~" + formatMinutes(sacks * plugin.getMinutesPerSack()) + ")";
		}
		return text;
	}

	private static String formatMinutes(double minutes)
	{
		if (minutes < 60)
		{
			return Math.max(1, (int) Math.ceil(minutes)) + "m";
		}
		return String.format("%.1fh", minutes / 60.0);
	}

	private void addRow(String left, String right, Color rightColor)
	{
		panelComponent.getChildren().add(LineComponent.builder()
			.left(left)
			.leftFont(FontManager.getRunescapeFont())
			.right(right)
			.rightFont(FontManager.getRunescapeFont())
			.rightColor(rightColor)
			.build());
	}
}
