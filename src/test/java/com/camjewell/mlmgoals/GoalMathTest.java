package com.camjewell.mlmgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

public class GoalMathTest
{
	private static final double EPSILON = 1e-9;

	@Test
	public void nuggetChanceIsOneInThirtyTwo()
	{
		assertEquals(0.03125, Goal.NUGGETS_PER_PAYDIRT, EPSILON);
	}

	@Test
	public void paydirtForNuggetsIsThirtyTwoEach()
	{
		// Full prospector kit: 180 nuggets
		assertEquals(5760, Goal.paydirtForNuggets(180));
		assertEquals(32, Goal.paydirtForNuggets(1));
		assertEquals(0, Goal.paydirtForNuggets(0));
		assertEquals(0, Goal.paydirtForNuggets(-5));
	}

	@Test
	public void sacksForPaydirtRoundsUp()
	{
		// 100 nuggets = 3,200 pay-dirt; at 189 a sack that's 16.9 sacks
		assertEquals(Integer.valueOf(17), Goal.sacksForPaydirt(3200, 0, 189.0));
		assertEquals(Integer.valueOf(1), Goal.sacksForPaydirt(108, 0, 108.0));
		assertEquals(Integer.valueOf(2), Goal.sacksForPaydirt(109, 0, 108.0));
	}

	@Test
	public void sacksForPaydirtCountsWhatsAlreadyMined()
	{
		// 54 already in the sack closes half of a one-sack gap.
		assertEquals(Integer.valueOf(1), Goal.sacksForPaydirt(162, 54, 108.0));
		assertEquals(Integer.valueOf(0), Goal.sacksForPaydirt(100, 108, 108.0));
	}

	@Test
	public void sacksNeedARate()
	{
		assertNull(Goal.sacksForPaydirt(100, 0, null));
		assertNull(Goal.sacksForPaydirt(100, 0, 0.0));
		assertNull(Goal.sacksForXp(100, null));
		// ...but not when nothing is left to do
		assertEquals(Integer.valueOf(0), Goal.sacksForXp(0, null));
	}

	@Test
	public void sacksForXpRoundsUp()
	{
		assertEquals(Integer.valueOf(4), Goal.sacksForXp(40_000, 10_000.0));
		assertEquals(Integer.valueOf(5), Goal.sacksForXp(40_001, 10_000.0));
	}
}
