package com.camjewell.mlmgoals;

import net.runelite.api.gameval.ItemID;

/**
 * Everything non-consumable sold by Prospector Percy's Nugget Shop, plus the one-time Motherlode
 * Mine upgrades he sells, and their cost in golden nuggets. The soft clay pack and bag full of
 * gems are left out on purpose: they're consumables you buy over and over, not a goal you work
 * toward once.
 *
 * The upgrades aren't items, so they borrow an icon for the overlay header. Rewards the player
 * already owns drop out of the tracked total (see {@link MlmGoalsPlugin}).
 */
public enum RewardItem
{
	NONE("None", -1, 0),
	PROSPECTOR_HELMET("Prospector helmet", ItemID.MOTHERLODE_REWARD_HAT, 40,
		ItemID.MOTHERLODE_REWARD_HAT, ItemID.MOTHERLODE_REWARD_HAT_GOLD),
	PROSPECTOR_JACKET("Prospector jacket", ItemID.MOTHERLODE_REWARD_TOP, 60,
		ItemID.MOTHERLODE_REWARD_TOP, ItemID.MOTHERLODE_REWARD_TOP_GOLD),
	PROSPECTOR_LEGS("Prospector legs", ItemID.MOTHERLODE_REWARD_LEGS, 50,
		ItemID.MOTHERLODE_REWARD_LEGS, ItemID.MOTHERLODE_REWARD_LEGS_GOLD),
	PROSPECTOR_BOOTS("Prospector boots", ItemID.MOTHERLODE_REWARD_BOOTS, 30,
		ItemID.MOTHERLODE_REWARD_BOOTS, ItemID.MOTHERLODE_REWARD_BOOTS_GOLD),
	COAL_BAG("Coal bag", ItemID.COAL_BAG, 100, ItemID.COAL_BAG, ItemID.COAL_BAG_OPEN),
	// The gem bag's upgrades (pouch, satchel, tote, sack) come from outside the mine, but each is
	// made from a gem bag, so holding any of them means the gem bag was already bought.
	GEM_BAG("Gem bag", ItemID.GEM_BAG, 100,
		ItemID.GEM_BAG, ItemID.GEM_BAG_OPEN,
		ItemID.GEM_POUCH, ItemID.GEM_POUCH_OPEN,
		ItemID.GEM_SATCHEL, ItemID.GEM_SATCHEL_OPEN,
		ItemID.GEM_TOTE, ItemID.GEM_TOTE_OPEN,
		ItemID.GEM_SACK, ItemID.GEM_SACK_OPEN),
	UPPER_LEVEL("Upper level access", ItemID.RUNE_PICKAXE, 100),
	SUPER_HOPPER("Upper level hopper", ItemID.RUNITE_ORE, 50),
	SACK_UPGRADE("Bigger pay-dirt sack", ItemID.PAYDIRT, 200);

	private final String itemName;
	private final int itemId;
	private final int nuggetCost;
	private final int[] ownedItemIds;

	/**
	 * @param ownedItemIds items that mean the player already has this reward: the item itself, its
	 *                     open variant, an upgraded version of it, or the golden prospector piece
	 *                     that replaces it. Empty for the mine upgrades, which the plugin detects
	 *                     another way.
	 */
	RewardItem(String itemName, int itemId, int nuggetCost, int... ownedItemIds)
	{
		this.itemName = itemName;
		this.itemId = itemId;
		this.nuggetCost = nuggetCost;
		this.ownedItemIds = ownedItemIds;
	}

	public String itemName()
	{
		return itemName;
	}

	public int itemId()
	{
		return itemId;
	}

	public int nuggetCost()
	{
		return nuggetCost;
	}

	/**
	 * @return the reward the given item proves the player owns, or null if it isn't one
	 */
	static RewardItem ownedBy(int itemId)
	{
		for (RewardItem reward : values())
		{
			for (int id : reward.ownedItemIds)
			{
				if (id == itemId)
				{
					return reward;
				}
			}
		}
		return null;
	}
}
