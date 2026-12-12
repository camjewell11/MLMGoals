package com.camjewell.mlmgoals;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * The player's most recent completed sacks, used to average pay-dirt, XP and time per sack. A sack
 * is Motherlode Mine's natural unit of play, the way a game is in Guardians of the Rift: fill the
 * pay-dirt sack from empty, then search it back down to empty.
 *
 * Stored as a plain "xp,paydirt,nuggets,ticks;..." string in the RuneScape-profile config so
 * estimates survive client restarts - at one sample per 10-25 minutes, throwing the history away
 * on logout would leave the estimates empty for much of every session.
 */
class SackHistory
{
	/**
	 * Hard cap on stored samples, independent of {@link MlmGoalsConfig#sacksWindow()} (which is
	 * capped lower), so the persisted string stays small however long someone plays.
	 */
	static final int MAX_STORED_SACKS = 100;

	static final int UNKNOWN = -1;

	private final Deque<Sample> samples = new ArrayDeque<>();

	void add(Sample sample)
	{
		samples.addLast(sample);
		while (samples.size() > MAX_STORED_SACKS)
		{
			samples.removeFirst();
		}
	}

	void clear()
	{
		samples.clear();
	}

	int size()
	{
		return samples.size();
	}

	Double averageXp(int window)
	{
		return average(window, Sample::xp);
	}

	Double averagePaydirt(int window)
	{
		return average(window, Sample::paydirt);
	}

	Double averageNuggets(int window)
	{
		return average(window, Sample::nuggets);
	}

	/**
	 * @return mean ticks per sack over the last {@code window} sacks that were timed, or null if
	 * none were
	 */
	Double averageTicks(int window)
	{
		return average(window, Sample::ticks);
	}

	/**
	 * @return how many of the last {@code window} sacks the averages are drawn from
	 */
	int countInWindow(int window)
	{
		return Math.min(Math.max(window, 1), samples.size());
	}

	private Double average(int window, SampleField field)
	{
		int remaining = Math.max(window, 1);
		long total = 0;
		int count = 0;
		Iterator<Sample> it = samples.descendingIterator();
		while (it.hasNext() && remaining > 0)
		{
			int value = field.get(it.next());
			remaining--;
			if (value == UNKNOWN)
			{
				continue;
			}
			total += value;
			count++;
		}
		return count == 0 ? null : total / (double) count;
	}

	String serialize()
	{
		StringBuilder sb = new StringBuilder();
		for (Sample s : samples)
		{
			if (sb.length() > 0)
			{
				sb.append(';');
			}
			sb.append(s.xp()).append(',')
				.append(s.paydirt()).append(',')
				.append(s.nuggets()).append(',')
				.append(s.ticks());
		}
		return sb.toString();
	}

	/**
	 * Replaces the current history with the parsed one. Malformed entries are skipped rather than
	 * failing the whole load, so one bad entry never wipes out every other sack.
	 *
	 * A sack can't give more nuggets than it held pay-dirt, so such a count (from early versions,
	 * which could count a bank withdrawal as sack loot) is loaded as unknown: the rest of that
	 * sack is still good, only its nuggets are left out of the average.
	 */
	void deserialize(String value)
	{
		samples.clear();
		if (value == null || value.isEmpty())
		{
			return;
		}
		for (String entry : value.split(";"))
		{
			String[] parts = entry.split(",");
			if (parts.length != 4)
			{
				continue;
			}
			try
			{
				int paydirt = Integer.parseInt(parts[1].trim());
				int nuggets = Integer.parseInt(parts[2].trim());
				add(new Sample(
					Integer.parseInt(parts[0].trim()),
					paydirt,
					nuggets <= paydirt ? nuggets : UNKNOWN,
					Integer.parseInt(parts[3].trim())));
			}
			catch (NumberFormatException e)
			{
				// skip this entry only
			}
		}
	}

	private interface SampleField
	{
		int get(Sample sample);
	}

	static final class Sample
	{
		private final int xp;
		private final int paydirt;
		private final int nuggets;
		private final int ticks;

		/**
		 * @param xp      Mining XP gained over the sack (mining pay-dirt plus cleaning bonus XP)
		 * @param paydirt pay-dirt that went into the sack
		 * @param nuggets golden nuggets that came out of it, or {@link #UNKNOWN} if miscounted (shown
		 *                for interest; estimates use the expected rate, since a single sack's
		 *                nuggets are mostly luck)
		 * @param ticks   game ticks the sack took, or {@link #UNKNOWN} if it couldn't be timed
		 */
		Sample(int xp, int paydirt, int nuggets, int ticks)
		{
			this.xp = xp;
			this.paydirt = paydirt;
			this.nuggets = nuggets;
			this.ticks = ticks;
		}

		int xp()
		{
			return xp;
		}

		int paydirt()
		{
			return paydirt;
		}

		int nuggets()
		{
			return nuggets;
		}

		int ticks()
		{
			return ticks;
		}
	}
}
