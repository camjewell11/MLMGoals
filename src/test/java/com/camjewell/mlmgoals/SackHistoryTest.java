package com.camjewell.mlmgoals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

public class SackHistoryTest
{
	private static final double EPSILON = 1e-9;

	@Test
	public void averagesOnlyTheMostRecentWindow()
	{
		SackHistory history = new SackHistory();
		history.add(new SackHistory.Sample(1000, 50, 1, 100));
		history.add(new SackHistory.Sample(6000, 100, 3, 800));
		history.add(new SackHistory.Sample(8000, 108, 4, 1000));

		assertEquals(104.0, history.averagePaydirt(2), EPSILON);
		assertEquals(7000.0, history.averageXp(2), EPSILON);
		assertEquals(3.5, history.averageNuggets(2), EPSILON);
		assertEquals(2, history.countInWindow(2));
		assertEquals(3, history.countInWindow(10));
	}

	@Test
	public void untimedSacksAreLeftOutOfTheTimeAverage()
	{
		SackHistory history = new SackHistory();
		history.add(new SackHistory.Sample(6000, 108, 3, 1200));
		history.add(new SackHistory.Sample(6000, 108, 3, SackHistory.UNKNOWN));

		assertEquals(1200.0, history.averageTicks(10), EPSILON);
		assertEquals(108.0, history.averagePaydirt(10), EPSILON);
	}

	@Test
	public void emptyHistoryHasNoAverages()
	{
		SackHistory history = new SackHistory();
		assertNull(history.averagePaydirt(10));
		assertNull(history.averageTicks(10));
		assertEquals(0, history.countInWindow(10));
	}

	@Test
	public void roundTripsAndSkipsMalformedEntries()
	{
		SackHistory history = new SackHistory();
		history.add(new SackHistory.Sample(6480, 108, 4, 1300));
		history.add(new SackHistory.Sample(11340, 189, 6, SackHistory.UNKNOWN));
		String saved = history.serialize();
		assertEquals("6480,108,4,1300;11340,189,6,-1", saved);

		SackHistory loaded = new SackHistory();
		loaded.deserialize(saved + ";garbage;1,2,3;x,1,2,3");
		assertEquals(2, loaded.size());
		assertEquals(148.5, loaded.averagePaydirt(10), EPSILON);
	}

	@Test
	public void impossibleNuggetCountsLoadAsUnknown()
	{
		// The last ten sacks of a real history, where a bank withdrawal of ~205 nuggets was once
		// counted as sack loot and dragged the nuggets-per-sack average up to ~26.
		SackHistory history = new SackHistory();
		history.deserialize("9107,108,205,1068;15835,189,5,1642;15896,189,6,1820;15775,189,10,1758;"
			+ "15910,189,4,1888;15986,189,5,1947;16122,189,3,2134;15519,189,6,1684;15881,189,6,1850;"
			+ "15670,189,11,1958");

		assertEquals(10, history.size());
		// The bad sack's nuggets are dropped; everything else about it is kept.
		assertEquals(56 / 9.0, history.averageNuggets(10), EPSILON);
		assertEquals((108 + 189 * 9) / 10.0, history.averagePaydirt(10), EPSILON);
		assertEquals("9107,108,-1,1068", history.serialize().split(";")[0]);
	}

	@Test
	public void capsStoredSacks()
	{
		SackHistory history = new SackHistory();
		for (int i = 0; i < SackHistory.MAX_STORED_SACKS + 20; i++)
		{
			history.add(new SackHistory.Sample(i, 108, 3, 1000));
		}
		assertEquals(SackHistory.MAX_STORED_SACKS, history.size());
	}
}
