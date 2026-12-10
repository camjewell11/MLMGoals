package com.camjewell.mlmgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.EnumSet;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class OwnedRewardsTest
{
	/**
	 * Ticks the gem bag, the upper level and the sack upgrade (100 + 100 + 200 nuggets).
	 */
	private static final MlmGoalsConfig CONFIG = new MlmGoalsConfig()
	{
		@Override
		public boolean trackGemBag()
		{
			return true;
		}

		@Override
		public boolean trackUpperLevel()
		{
			return true;
		}

		@Override
		public boolean trackSackUpgrade()
		{
			return true;
		}
	};

	@Test
	public void gemBagUpgradesCountAsOwningTheGemBag()
	{
		assertEquals(RewardItem.GEM_BAG, RewardItem.ownedBy(ItemID.GEM_BAG));
		assertEquals(RewardItem.GEM_BAG, RewardItem.ownedBy(ItemID.GEM_POUCH));
		assertEquals(RewardItem.GEM_BAG, RewardItem.ownedBy(ItemID.GEM_SATCHEL_OPEN));
		assertEquals(RewardItem.GEM_BAG, RewardItem.ownedBy(ItemID.GEM_TOTE));
		assertEquals(RewardItem.GEM_BAG, RewardItem.ownedBy(ItemID.GEM_SACK));
		assertEquals(RewardItem.GEM_BAG, RewardItem.ownedBy(ItemID.GEM_SACK_OPEN));
	}

	@Test
	public void otherItemsAreRecognised()
	{
		assertEquals(RewardItem.PROSPECTOR_HELMET, RewardItem.ownedBy(ItemID.MOTHERLODE_REWARD_HAT_GOLD));
		assertEquals(RewardItem.COAL_BAG, RewardItem.ownedBy(ItemID.COAL_BAG_OPEN));
		// The consumable bag full of gems is not the gem bag.
		assertNull(RewardItem.ownedBy(ItemID.REWARD_GEM_BAG));
		assertNull(RewardItem.ownedBy(ItemID.MOTHERLODE_NUGGET));
		assertNull(RewardItem.ownedBy(-1));
	}

	@Test
	public void ownedRewardsDropOutOfTheGoal()
	{
		Goal goal = new Goal();
		goal.recalculate(CONFIG, 50, 0, EnumSet.noneOf(RewardItem.class));
		assertEquals(400, goal.getNuggetGoal());
		assertTrue(goal.getSkippedOwned().isEmpty());

		goal.recalculate(CONFIG, 50, 0, EnumSet.of(RewardItem.GEM_BAG, RewardItem.UPPER_LEVEL));
		assertEquals(200, goal.getNuggetGoal());
		assertEquals(1, goal.getSelected().size());
		assertEquals(2, goal.getSkippedOwned().size());
		assertFalse(goal.isMetThreshold());
	}

	@Test
	public void everythingOwnedLeavesNothingSelected()
	{
		Goal goal = new Goal();
		goal.recalculate(CONFIG, 0, 0, EnumSet.of(RewardItem.GEM_BAG, RewardItem.UPPER_LEVEL, RewardItem.SACK_UPGRADE));
		assertTrue(goal.getSelected().isEmpty());
		assertEquals(3, goal.getSkippedOwned().size());
		assertEquals(0, goal.getNuggetGoal());
		assertFalse(goal.isMetThreshold());
	}
}
