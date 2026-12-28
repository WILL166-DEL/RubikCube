package com.rubikcube.cube;

/**
 * The shape of the block cube, in positions relative to its lowest corner. Each sticker is {@code sticker} blocks
 * wide with a one-block black line around it, so the default of 3 gives 9x9 colored blocks per face in a 13-block cube.
 */
public final class CubeLayout {
	/** The black frame between stickers. */
	public static final int BORDER = -1;
	/** Inside the cube, or outside it altogether. */
	public static final int NOT_SURFACE = -2;

	private CubeLayout() {
	}

	public static int size(int sticker) {
		return sticker * 3 + 4;
	}

	/** Sticker index from {@link CubeState#index}, or {@link #BORDER}, or {@link #NOT_SURFACE}. */
	public static int stickerAt(int sticker, int x, int y, int z) {
		int last = size(sticker) - 1;
		int[] at = {x, y, z};
		int faceAxis = -1;
		int extremes = 0;

		for (int axis = 0; axis < 3; axis++) {
			if (at[axis] < 0 || at[axis] > last) return NOT_SURFACE;

			if (at[axis] == 0 || at[axis] == last) {
				faceAxis = axis;
				extremes++;
			}
		}

		if (extremes == 0) return NOT_SURFACE;
		if (extremes > 1) return BORDER;

		int u = at[(faceAxis + 1) % 3];
		int v = at[(faceAxis + 2) % 3];
		int step = sticker + 1;
		if (u % step == 0 || v % step == 0) return BORDER;

		return CubeState.index(faceAxis * 2 + (at[faceAxis] == last ? 1 : 0), u / step - 1, v / step - 1);
	}
}
