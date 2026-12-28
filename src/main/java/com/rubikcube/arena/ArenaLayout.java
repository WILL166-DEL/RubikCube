package com.rubikcube.arena;

/** The shape of the arena, relative to the middle of its floor. Nothing here touches Minecraft. */
public final class ArenaLayout {
	public static final int PADS = 16;
	private static final int SOLID_WALL_HEIGHT = 4;

	public enum Tile {
		OUTSIDE, AIR, BASE, FLOOR, LIGHT, PAD, WALL, BARRIER, PILLAR, COVER
	}

	private ArenaLayout() {
	}

	/** {@code y} is -1 for the bedrock base, 0 for the floor and {@code height} for the invisible ceiling. */
	public static Tile tileAt(int radius, int height, int x, int y, int z) {
		int ax = Math.abs(x);
		int az = Math.abs(z);
		if (ax > radius || az > radius || y < -1 || y > height) return Tile.OUTSIDE;
		if (y == -1) return Tile.BASE;
		if (ax == radius || az == radius) return y <= SOLID_WALL_HEIGHT ? Tile.WALL : Tile.BARRIER;
		if (y == height) return Tile.BARRIER;

		if (y == 0) {
			if (isPad(radius, x, z)) return Tile.PAD;
			return ax % 5 == 0 && az % 5 == 0 ? Tile.LIGHT : Tile.FLOOR;
		}

		int middle = radius * 2 / 5;
		if (Math.abs(ax - middle) <= 1 && Math.abs(az - middle) <= 1 && y <= 5) return Tile.PILLAR;
		if (y <= 2 && (ax == middle && az <= 2 || az == middle && ax <= 2)) return Tile.COVER;
		if (y == 1 && ax <= 1 && az <= 1) return Tile.COVER;
		return Tile.AIR;
	}

	private static int padRadius(int radius) {
		return radius - 4;
	}

	/** Spot number {@code index} of {@code count}, evenly spaced around a circle. Returns {x, z}. */
	public static int[] spot(int radius, int index, int count) {
		double angle = Math.PI * 2 * index / count;
		return new int[] {
				(int) Math.round(Math.cos(angle) * padRadius(radius)),
				(int) Math.round(Math.sin(angle) * padRadius(radius))
		};
	}

	/** Up to 16 fighters share out the gold pads. Bigger groups are spread evenly around the same circle. */
	public static int[] spawn(int radius, int index, int fighters) {
		if (fighters > PADS) return spot(radius, index, fighters);
		return spot(radius, index * PADS / fighters, PADS);
	}

	private static boolean isPad(int radius, int x, int z) {
		for (int i = 0; i < PADS; i++) {
			int[] pad = spot(radius, i, PADS);
			if (pad[0] == x && pad[1] == z) return true;
		}

		return false;
	}
}
