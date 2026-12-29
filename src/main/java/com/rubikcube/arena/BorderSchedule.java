package com.rubikcube.arena;

/**
 * How far the deathmatch border is from the middle of the arena over time. It waits at the walls, then closes in at a
 * steady speed. Nothing here touches Minecraft.
 *
 * @param start distance from the middle at the start, in blocks
 * @param end distance from the middle once it has closed
 */
public record BorderSchedule(double start, double end, int delayTicks, int closingTicks) {
	/** Distance from the middle to each side of the border. */
	public double reach(int ticks) {
		if (ticks <= delayTicks) return start;
		double progress = Math.min(1, (ticks - delayTicks) / (double) closingTicks);
		return start + (end - start) * progress;
	}

	public boolean isMoving(int ticks) {
		return ticks >= delayTicks && ticks < delayTicks + closingTicks;
	}

	/** Ticks until the border has closed completely, counted from {@code ticks}. */
	public int ticksLeft(int ticks) {
		return Math.max(0, delayTicks + closingTicks - ticks);
	}
}
