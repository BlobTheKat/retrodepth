package com.retrodepth.worldgen;

/**
 * How far down the obsidian spikes around the main end island go. Vanilla builds them from the bottom of the world,
 * which in a deeper end makes them reach far into the void and through anything below.
 *
 * <p>Instead, taller spikes go further down: the shortest vanilla spike (76) starts at Y 0 as in vanilla, the tallest
 * (103) at Y -24, and the ones in between in proportion. They never start below the bottom of the world, so in a
 * world of vanilla height nothing changes.
 */
public final class EndSpikes {
	private static final int SHORTEST = 76;
	private static final int TALLEST = 103;
	private static final int TALLEST_BOTTOM = -24;

	private EndSpikes() {
	}

	/** The lowest Y of a spike with the given top. */
	public static int bottom(int height, int minY) {
		int bottom = (int) Math.round((double) (height - SHORTEST) * TALLEST_BOTTOM / (TALLEST - SHORTEST));
		return Math.max(minY, Math.min(0, bottom));
	}
}
