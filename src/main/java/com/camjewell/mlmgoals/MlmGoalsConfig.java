package com.camjewell.mlmgoals;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;

import static com.camjewell.mlmgoals.MlmGoalsConfig.CONFIG_GROUP;

@ConfigGroup(CONFIG_GROUP)
public interface MlmGoalsConfig extends Config
{
	String CONFIG_GROUP = "mlmgoals";

	@ConfigSection(
		name = "Reward Tracking",
		description = "Tick the Prospector Percy rewards and upgrades you're working toward. The overlay shows "
			+ "progress toward their combined golden nugget cost. Rewards you already own are skipped: items once "
			+ "they're seen in your bank, inventory or equipment, upgrades once the plugin sees you using them.",
		position = 0
	)
	String REWARD_TRACKING = "RewardTracking";

	@ConfigItem(
		section = REWARD_TRACKING,
		keyName = "thresholdNotification",
		name = "Threshold notification",
		description = "Fires once when your nuggets meet the combined cost of every selected reward",
		position = 0
	)
	default Notification thresholdNotification()
	{
		return Notification.OFF;
	}

	@ConfigItem(
		section = REWARD_TRACKING,
		keyName = "trackProspectorHelmet",
		name = "Prospector helmet",
		description = "Include the Prospector helmet (40 nuggets) in the tracked total. Skipped once you own one.",
		position = 1
	)
	default boolean trackProspectorHelmet()
	{
		return false;
	}

	@ConfigItem(
		section = REWARD_TRACKING,
		keyName = "trackProspectorJacket",
		name = "Prospector jacket",
		description = "Include the Prospector jacket (60 nuggets) in the tracked total. Skipped once you own one.",
		position = 2
	)
	default boolean trackProspectorJacket()
	{
		return false;
	}

	@ConfigItem(
		section = REWARD_TRACKING,
		keyName = "trackProspectorLegs",
		name = "Prospector legs",
		description = "Include the Prospector legs (50 nuggets) in the tracked total. Skipped once you own one.",
		position = 3
	)
	default boolean trackProspectorLegs()
	{
		return false;
	}

	@ConfigItem(
		section = REWARD_TRACKING,
		keyName = "trackProspectorBoots",
		name = "Prospector boots",
		description = "Include the Prospector boots (30 nuggets) in the tracked total. Skipped once you own one.",
		position = 4
	)
	default boolean trackProspectorBoots()
	{
		return false;
	}

	@ConfigItem(
		section = REWARD_TRACKING,
		keyName = "trackCoalBag",
		name = "Coal bag",
		description = "Include the Coal bag (100 nuggets) in the tracked total. Skipped once you own one.",
		position = 5
	)
	default boolean trackCoalBag()
	{
		return false;
	}

	@ConfigItem(
		section = REWARD_TRACKING,
		keyName = "trackGemBag",
		name = "Gem bag",
		description = "Include the Gem bag (100 nuggets) in the tracked total. Skipped once you own it or "
			+ "any of its upgrades (pouch, satchel, tote, sack).",
		position = 6
	)
	default boolean trackGemBag()
	{
		return false;
	}

	@ConfigItem(
		section = REWARD_TRACKING,
		keyName = "trackUpperLevel",
		name = "Upper level access",
		description = "Include access to the upper level (100 nuggets, needs 57 Mining) in the tracked total. "
			+ "Skipped once you've been seen upstairs.",
		position = 7
	)
	default boolean trackUpperLevel()
	{
		return false;
	}

	@ConfigItem(
		section = REWARD_TRACKING,
		keyName = "trackSuperHopper",
		name = "Upper level hopper",
		description = "Include the upper level's own hopper (50 nuggets, needs upper level access) in the tracked "
			+ "total. Skipped once you've been seen depositing pay-dirt into it.",
		position = 8
	)
	default boolean trackSuperHopper()
	{
		return false;
	}

	@ConfigItem(
		section = REWARD_TRACKING,
		keyName = "trackSackUpgrade",
		name = "Bigger pay-dirt sack",
		description = "Include the sack upgrade (200 nuggets, 108 to 189 pay-dirt) in the tracked total. Skipped "
			+ "once you've bought it.",
		position = 9
	)
	default boolean trackSackUpgrade()
	{
		return false;
	}

	@ConfigSection(
		name = "Level Goal",
		description = "A Mining level (or exact XP) to estimate sacks remaining toward.",
		position = 1
	)
	String LEVEL_GOAL = "LevelGoal";

	@ConfigItem(
		section = LEVEL_GOAL,
		keyName = "trackLevelGoal",
		name = "Track level goal",
		description = "Show progress and sacks remaining toward the Mining target below",
		position = 0
	)
	default boolean trackLevelGoal()
	{
		return false;
	}

	@ConfigItem(
		section = LEVEL_GOAL,
		keyName = "showLevelOverlay",
		name = "Show level overlay",
		description = "Show the XP progress bar overlay. Turn off to keep the level goal only as a row in the "
			+ "estimates overlay.",
		position = 1
	)
	default boolean showLevelOverlay()
	{
		return true;
	}

	@ConfigItem(
		section = LEVEL_GOAL,
		keyName = "targetLevel",
		name = "Target level",
		description = "The Mining level you're working toward. 0 always targets your next level.",
		position = 2
	)
	@Range(min = 0, max = 99)
	default int targetLevel()
	{
		return 0;
	}

	@ConfigItem(
		section = LEVEL_GOAL,
		keyName = "targetXp",
		name = "Target XP (overrides level)",
		description = "An exact Mining XP target, e.g. for 200M. Leave at 0 to use Target level instead.",
		position = 3
	)
	@Range(min = 0, max = 200_000_000)
	default int targetXp()
	{
		return 0;
	}

	@ConfigSection(
		name = "Nuggets",
		description = "Golden nuggets are counted from your inventory plus your bank as of the last time you opened "
			+ "it. The field below is a manual fallback, or a way to preview the overlay away from the mine.",
		position = 2
	)
	String NUGGETS = "Nuggets";

	@ConfigItem(
		section = NUGGETS,
		keyName = "useManualNuggets",
		name = "Use manual total",
		description = "When enabled, the field below is used instead of what the plugin counts in-game",
		position = 0
	)
	default boolean useManualNuggets()
	{
		return false;
	}

	@ConfigItem(
		section = NUGGETS,
		keyName = "manualNuggets",
		name = "Golden nuggets",
		description = "Your current golden nuggets (inventory + bank)",
		position = 1
	)
	@Range(min = 0, max = 100_000)
	default int manualNuggets()
	{
		return 0;
	}

	@ConfigSection(
		name = "Overlay",
		description = "Overlay display options",
		position = 3
	)
	String OVERLAY = "Overlay";

	@ConfigItem(
		section = OVERLAY,
		keyName = "onlyShowAtMlm",
		name = "Only show at Motherlode Mine",
		description = "Hide the overlays unless you're in the Motherlode Mine",
		position = 0
	)
	default boolean onlyShowAtMlm()
	{
		return true;
	}

	@ConfigItem(
		section = OVERLAY,
		keyName = "showPercentages",
		name = "Show percent complete",
		description = "Adds percent complete to each progress bar, alongside the remaining amount",
		position = 1
	)
	default boolean showPercentages()
	{
		return true;
	}

	@ConfigItem(
		section = OVERLAY,
		keyName = "showSackLine",
		name = "Show pay-dirt in sack",
		description = "Shows the pay-dirt waiting in the sack under the nugget bar. The translucent part of the bar "
			+ "is the nuggets it's expected to give.",
		position = 2
	)
	default boolean showSackLine()
	{
		return true;
	}

	@ConfigItem(
		section = OVERLAY,
		keyName = "showOwnedRewards",
		name = "Show owned rewards",
		description = "Shows how many ticked rewards were skipped because you already own them, or \"All owned\" "
			+ "when that's all of them. Turn off to tick what you own and never see it again.",
		position = 3
	)
	default boolean showOwnedRewards()
	{
		return true;
	}

	@ConfigSection(
		name = "Completion Estimates",
		description = "A second overlay estimating how many more sacks until your level and reward goals are met. "
			+ "A sack is one full cycle: filling the pay-dirt sack from empty and emptying it again.",
		position = 4
	)
	String ESTIMATES = "Estimates";

	@ConfigItem(
		section = ESTIMATES,
		keyName = "showEstimatesOverlay",
		name = "Show estimates overlay",
		description = "Toggle the sacks remaining overlay",
		position = 0
	)
	default boolean showEstimatesOverlay()
	{
		return false;
	}

	@ConfigItem(
		section = ESTIMATES,
		keyName = "sacksWindow",
		name = "Sacks to average",
		description = "How many of your most recent sacks the pay-dirt, XP and time-per-sack averages use. Fewer "
			+ "reacts faster to a change in how you play (e.g. moving to the upper level); more is steadier.",
		position = 1
	)
	@Range(min = 1, max = 50)
	default int sacksWindow()
	{
		return 10;
	}

	@ConfigItem(
		section = ESTIMATES,
		keyName = "showTimeEstimates",
		name = "Show time estimates",
		description = "Adds an estimated play time in parentheses next to each sacks-remaining count, based on how "
			+ "long your recent sacks took",
		position = 2
	)
	default boolean showTimeEstimates()
	{
		return true;
	}

	String RESET_AVERAGES_KEY = "resetAverages";

	/**
	 * Config panels can't hold buttons, so this acts as one: ticking it clears the recorded sacks
	 * and the plugin immediately unticks it again.
	 */
	@ConfigItem(
		section = ESTIMATES,
		keyName = RESET_AVERAGES_KEY,
		name = "Reset averages",
		description = "Tick to forget every recorded sack and start the per-sack averages from scratch, e.g. after "
			+ "changing how you play. Unticks itself.",
		position = 3
	)
	default boolean resetAverages()
	{
		return false;
	}
}
