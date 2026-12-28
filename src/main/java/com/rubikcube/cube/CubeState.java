package com.rubikcube.cube;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A real 3x3x3 Rubik's Cube as 54 stickers. Nothing here touches Minecraft.
 *
 * <p>Axes are 0 = x, 1 = y, 2 = z. A face is {@code axis * 2 + (positive ? 1 : 0)}. On each face a sticker sits at
 * {@code (u, v)}, where u runs along axis + 1 and v along axis + 2 (wrapping round), both from -1 to 1.
 *
 * <p>A move is {@code axis * 6 + (layer + 1) * 2 + direction}, so there are 18 of them (outer faces and middle
 * slices, both ways) and flipping the lowest bit undoes a move.
 */
public final class CubeState {
	public static final int STICKERS = 54;
	public static final int MOVES = 18;

	/** {@code TARGET[move][from]} is where the sticker at {@code from} ends up. */
	private static final int[][] TARGET = new int[MOVES][STICKERS];

	static {
		for (int move = 0; move < MOVES; move++) {
			for (int face = 0; face < 6; face++) {
				for (int u = -1; u <= 1; u++) {
					for (int v = -1; v <= 1; v++) {
						TARGET[move][index(face, u, v)] = turn(move, face, u, v);
					}
				}
			}
		}
	}

	private final byte[] colors = new byte[STICKERS];

	private CubeState() {
	}

	public static CubeState solved() {
		CubeState cube = new CubeState();
		for (int i = 0; i < STICKERS; i++) cube.colors[i] = (byte) (i / 9);
		return cube;
	}

	/** Reads {@link #encode()}. Anything malformed gives a solved cube. */
	public static CubeState decode(String text) {
		if (text == null || !text.matches("[0-5]{54}")) return solved();
		CubeState cube = new CubeState();
		for (int i = 0; i < STICKERS; i++) cube.colors[i] = (byte) (text.charAt(i) - '0');
		return cube;
	}

	public String encode() {
		StringBuilder text = new StringBuilder(STICKERS);
		for (byte color : colors) text.append((char) ('0' + color));
		return text.toString();
	}

	public CubeState copy() {
		CubeState cube = new CubeState();
		System.arraycopy(colors, 0, cube.colors, 0, STICKERS);
		return cube;
	}

	public static int index(int face, int u, int v) {
		return face * 9 + (u + 1) * 3 + v + 1;
	}

	/** The color, numbered by the face it belongs to on a solved cube. */
	public int color(int face, int u, int v) {
		return colors[index(face, u, v)];
	}

	public int color(int index) {
		return colors[index];
	}

	public static int inverse(int move) {
		return move ^ 1;
	}

	private static int axis(int move) {
		return move / 6;
	}

	public void apply(int move) {
		byte[] before = colors.clone();
		for (int i = 0; i < STICKERS; i++) colors[TARGET[move][i]] = before[i];
	}

	/** True when all six faces are one solid color. */
	public boolean isSolved() {
		for (int i = 0; i < STICKERS; i++) {
			if (colors[i] != colors[i / 9 * 9]) return false;
		}

		return true;
	}

	/** Random moves that never turn the same axis twice in a row, so no move cancels the one before it. */
	public static List<Integer> randomMoves(RandomGenerator random, int count) {
		List<Integer> moves = new ArrayList<>(count);

		while (moves.size() < count) {
			int move = random.nextInt(MOVES);
			if (moves.isEmpty() || axis(move) != axis(moves.getLast())) moves.add(move);
		}

		return moves;
	}

	/** Moves that solve the cube which {@code scramble} produces from a solved one. */
	public static List<Integer> invert(List<Integer> scramble) {
		List<Integer> solution = new ArrayList<>(scramble.size());
		for (int move : scramble) solution.add(inverse(move));
		Collections.reverse(solution);
		return solution;
	}

	/** A scramble that never passes through a solved cube, so solving it backwards cannot finish early. */
	public static List<Integer> scramble(RandomGenerator random, int count) {
		while (true) {
			List<Integer> moves = randomMoves(random, count);
			CubeState cube = solved();
			boolean clean = true;

			for (int move : moves) {
				cube.apply(move);
				clean &= !cube.isSolved();
			}

			if (clean) return moves;
		}
	}

	private static int turn(int move, int face, int u, int v) {
		int moveAxis = axis(move);
		int layer = move % 6 / 2 - 1;
		int faceAxis = face / 2;

		int[] cubie = new int[3];
		cubie[faceAxis] = face % 2 == 1 ? 1 : -1;
		cubie[(faceAxis + 1) % 3] = u;
		cubie[(faceAxis + 2) % 3] = v;
		if (cubie[moveAxis] != layer) return index(face, u, v);

		int[] normal = new int[3];
		normal[faceAxis] = cubie[faceAxis];
		boolean forward = move % 2 == 0;
		quarterTurn(cubie, moveAxis, forward);
		quarterTurn(normal, moveAxis, forward);

		for (int axis = 0; axis < 3; axis++) {
			if (normal[axis] != 0) {
				return index(axis * 2 + (normal[axis] > 0 ? 1 : 0), cubie[(axis + 1) % 3], cubie[(axis + 2) % 3]);
			}
		}

		throw new IllegalStateException();
	}

	private static void quarterTurn(int[] vector, int axis, boolean forward) {
		int a = (axis + 1) % 3;
		int b = (axis + 2) % 3;
		int old = vector[a];
		vector[a] = forward ? -vector[b] : vector[b];
		vector[b] = forward ? old : -old;
	}
}
