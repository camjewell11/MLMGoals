package com.camjewell.mlmgoals;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.text.DecimalFormat;
import javax.inject.Inject;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.ComponentOrientation;
import net.runelite.client.ui.overlay.components.ImageComponent;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.PanelComponent;
import net.runelite.client.ui.overlay.components.SplitComponent;
import net.runelite.client.util.QuantityFormatter;

/**
 * Golden nugget progress toward the ticked Nugget Shop rewards. The level goal has its own
 * {@link LevelOverlay}, since the two goals are unrelated.
 *
 * Each bar's name and current/goal amounts sit on a text line above it, leaving only percent and
 * remaining on the bar itself, so nothing overprints at the narrow default width.
 */
class GoalOverlay extends OverlayPanel
{
	static final int PREFERRED_WIDTH = 150;

	private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("0.0");
	private static final int BORDER_SIZE = 3;
	private static final int VERTICAL_GAP = 2;
	private static final int ICON_GAP = 5;
	private static final Rectangle TOP_PANEL_BORDER = new Rectangle(2, 0, 4, 4);
	private static final Color PROGRESS_BAR_BACKGROUND_COLOR = new Color(61, 56, 49);
	private static final Color NUGGET_COLOR = Color.decode("#ffd54f");
	private static final Color NUGGET_PENDING_COLOR = new Color(
		NUGGET_COLOR.getRed(), NUGGET_COLOR.getGreen(), NUGGET_COLOR.getBlue(), 120);

	private final MlmGoalsPlugin plugin;
	private final MlmGoalsConfig config;
	private final ItemManager itemManager;

	private final PanelComponent topPanel = new PanelComponent();

	private BufferedImage cachedRewardIcon;
	private RewardItem cachedRewardItem;

	@Inject
	GoalOverlay(MlmGoalsPlugin plugin, MlmGoalsConfig config, ItemManager itemManager)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		this.itemManager = itemManager;

		setPosition(OverlayPosition.TOP_RIGHT);
		setPriority(PRIORITY_MED);
		panelComponent.setPreferredSize(new Dimension(PREFERRED_WIDTH, 0));
		panelComponent.setBorder(new Rectangle(BORDER_SIZE, BORDER_SIZE, BORDER_SIZE, BORDER_SIZE));
		panelComponent.setGap(new Point(0, VERTICAL_GAP));

		topPanel.setBorder(TOP_PANEL_BORDER);
		topPanel.setBackgroundColor(null);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Goal goal = plugin.getGoal();

		boolean showOwned = config.showOwnedRewards() && !goal.getSkippedOwned().isEmpty();
		if (goal.getSelected().isEmpty() && !showOwned)
		{
			return null;
		}
		if (config.onlyShowAtMlm() && !plugin.isAtMlm())
		{
			return null;
		}

		graphics.setFont(FontManager.getRunescapeSmallFont());

		if (goal.getSelected().isEmpty())
		{
			// Everything ticked is already owned: say so rather than vanish, so it doesn't look
			// like the plugin stopped working.
			panelComponent.getChildren().add(LineComponent.builder()
				.left("Rewards:")
				.leftFont(FontManager.getRunescapeFont())
				.right("All owned")
				.rightFont(FontManager.getRunescapeFont())
				.rightColor(Color.GREEN)
				.build());
			return super.render(graphics);
		}

		addRewardHeader(goal);
		addNuggetSection(goal);
		addFooter();

		return super.render(graphics);
	}

	private void addRewardHeader(Goal goal)
	{
		topPanel.getChildren().clear();

		var topLine = LineComponent.builder()
			.left(goal.getDisplayName())
			.leftFont(FontManager.getRunescapeFont())
			.build();

		var bottomLine = LineComponent.builder()
			.left("Progress:")
			.leftFont(FontManager.getRunescapeFont())
			.right(DECIMAL_FORMAT.format(goal.getNuggetProgress() * 100) + "%")
			.rightFont(FontManager.getRunescapeFont())
			.rightColor(goal.isMetThreshold() ? Color.GREEN : Color.WHITE)
			.build();

		var textSplit = SplitComponent.builder()
			.first(topLine)
			.second(bottomLine)
			.orientation(ComponentOrientation.VERTICAL)
			.build();

		var rewardImageComponent = new ImageComponent(getRewardImage(goal.getRepresentativeItem()));
		var topInfoSplit = SplitComponent.builder()
			.first(rewardImageComponent)
			.second(textSplit)
			.orientation(ComponentOrientation.HORIZONTAL)
			.gap(new Point(ICON_GAP, 0))
			.build();

		topPanel.getChildren().add(topInfoSplit);
		panelComponent.getChildren().add(topPanel);
	}

	private void addNuggetSection(Goal goal)
	{
		panelComponent.getChildren().add(labelLine("Nuggets", QuantityFormatter.quantityToStackSize(goal.getNuggetsOwned())
			+ "/" + QuantityFormatter.quantityToStackSize(goal.getNuggetGoal())));

		var progressBar = newBar(NUGGET_COLOR, goal.getNuggetProgress());

		// Pay-dirt already mined is nuggets-in-waiting: tint the part of the remaining bar that
		// cleaning it is expected to fill, the same way GotR Goals tints banked reward points.
		if (goal.getNuggetGoal() > 0)
		{
			double expectedNuggets = plugin.getPaydirtWaiting() * Goal.NUGGETS_PER_PAYDIRT;
			double pendingFraction = expectedNuggets / goal.getNuggetGoal();
			if (pendingFraction > 0)
			{
				progressBar.setPendingPercentage(pendingFraction);
				progressBar.setPendingColor(NUGGET_PENDING_COLOR);
			}
		}

		progressBar.setCenterLabel(centerLabel(config.showPercentages(), goal.getNuggetProgress(), goal.getNuggetsRemaining()));
		panelComponent.getChildren().add(progressBar);
	}

	private void addFooter()
	{
		if (config.showSackLine() && plugin.isSackKnown())
		{
			addSmallLine("Sack:", QuantityFormatter.formatNumber(plugin.getSackPaydirt())
				+ "/" + QuantityFormatter.formatNumber(plugin.getSackCapacity()), Color.WHITE);
		}

		int skipped = plugin.getGoal().getSkippedOwned().size();
		if (skipped > 0 && config.showOwnedRewards())
		{
			addSmallLine("Already owned:", skipped + " skipped", Color.GRAY);
		}

		if (!plugin.isBankNuggetsKnown())
		{
			addSmallLine("Bank nuggets:", "open bank", Color.GRAY);
		}
	}

	static OutlinedProgressBarComponent newBar(Color color, double progress)
	{
		var progressBar = new OutlinedProgressBarComponent();
		progressBar.setForegroundColor(color);
		progressBar.setBackgroundColor(PROGRESS_BAR_BACKGROUND_COLOR);
		progressBar.setPercentage(progress);
		return progressBar;
	}

	/**
	 * The text line that sits above a bar: its name on the left, current/goal on the right.
	 */
	static LineComponent labelLine(String left, String right)
	{
		return LineComponent.builder()
			.left(left)
			.leftFont(FontManager.getRunescapeSmallFont())
			.right(right)
			.rightFont(FontManager.getRunescapeSmallFont())
			.build();
	}

	private void addSmallLine(String left, String right, Color color)
	{
		panelComponent.getChildren().add(LineComponent.builder()
			.left(left)
			.leftFont(FontManager.getRunescapeSmallFont())
			.right(right)
			.rightColor(color)
			.rightFont(FontManager.getRunescapeSmallFont())
			.build());
	}

	static String centerLabel(boolean showPercentage, double progress, int remaining)
	{
		String remainingText = remaining > 0 ? "(" + QuantityFormatter.quantityToStackSize(remaining) + ")" : "";
		if (showPercentage)
		{
			String percentText = DECIMAL_FORMAT.format(progress * 100) + "%";
			return remainingText.isEmpty() ? percentText : percentText + " " + remainingText;
		}
		return remainingText;
	}

	private BufferedImage getRewardImage(RewardItem rewardItem)
	{
		if (cachedRewardItem != rewardItem)
		{
			cachedRewardItem = rewardItem;
			cachedRewardIcon = itemManager.getImage(rewardItem.itemId());
		}
		return cachedRewardIcon;
	}
}
