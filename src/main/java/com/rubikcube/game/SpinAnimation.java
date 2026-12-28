package com.rubikcube.game;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import com.rubikcube.cube.CubeState;

/**
 * One spin: which slices turn, and when. Random turns are followed by the same turns undone and then by the real
 * solving moves, so the cube whirls about but always lands exactly where it should.
 */
public final class SpinAnimation {
	private static final int TURNS = 18;
	/** The last turn takes this many times longer than the first, plus one. */
	private static final double SLOWDOWN = 4;

	private final int[] moves;
	private final int[] dueTicks;
	private int next;
	private int ticks;

	public SpinAnimation(RandomGenerator random, List<Integer> solvingMoves, int durationTicks) {
		int decoys = Math.max(2, (TURNS - solvingMoves.size()) / 2);
		List<Integer> all = new ArrayList<>(CubeState.randomMoves(random, decoys));
		all.addAll(CubeState.invert(all));
		all.addAll(solvingMoves);
		moves = all.stream().mapToInt(Integer::intValue).toArray();

		dueTicks = new int[moves.length];
		double[] elapsed = new double[moves.length];
		double total = 0;

		for (int i = 0; i < moves.length; i++) {
			double progress = i / (double) (moves.length - 1);
			total += 1 + SLOWDOWN * progress * progress;
			elapsed[i] = total;
		}

		for (int i = 0; i < moves.length; i++) {
			dueTicks[i] = (int) Math.round(elapsed[i] / total * durationTicks);
		}
	}

	/** Advances one tick. Returns the moves to play now, which is usually none. */
	public List<Integer> tick() {
		ticks++;
		List<Integer> now = new ArrayList<>(1);
		while (next < moves.length && dueTicks[next] <= ticks) now.add(moves[next++]);
		return now;
	}

	public boolean isFinished() {
		return next >= moves.length;
	}

	/** 0 at the start, 1 on the final turn. */
	public float progress() {
		return next / (float) moves.length;
	}
}
