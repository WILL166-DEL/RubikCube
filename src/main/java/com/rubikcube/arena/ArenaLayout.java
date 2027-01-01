package com.rubikcube.arena;

import com.rubikcube.cube.CubeLayout;

/**
 * The Cube Colosseum: an octagonal arena on a floating island. Its walls look like a scrambled Rubik's Cube, four
 * shattered cubes give cover, and a giant solved cube hangs overhead. Everything is worked out from the position, which
 * is relative to the middle of the floor. Nothing here touches Minecraft.
 */
public final class ArenaLayout {
	public static final int PADS = 16;
	/** The invisible ceiling, above the heads of the fighters and below the hanging cube. */
	public static final int CEILING = 14;
	public static final int TOP = 36;
	public static final int BOTTOM = -20;
	/** Blocks from the edge of the fighting floor to the outside of the towers. */
	private static final int SURROUNDINGS = 17;

	private static final int WALL_HEIGHT = 8;
	private static final int STANDS_START = 2;
	private static final int STANDS_END = 11;
	private static final int RIM_END = 13;
	private static final int RIM_FLOOR = 17;
	private static final int CUBE_BOTTOM = 18;
	private static final int CUBE_STICKER = 3;
	private static final int RUIN_SIZE = 7;
	private static final int MOSAIC = 6;

	/** What a position is made of. The colors are in the order of the cube's faces. */
	public enum Part {
		AIR, BARRIER, BEDROCK,
		ORANGE, RED, YELLOW, WHITE, BLUE, GREEN, BLACK,
		TILES, CRACKED_TILES, POLISHED, BRICKS, CRACKED_BRICKS, CHISELED,
		DARK_BRICKS, CRACKED_DARK_BRICKS, DARK_CHISELED, GILDED, COLUMN,
		GOLD, LAMP, GLOW, GLOW_GLASS, CRYING, AMETHYST, ROCK, DEEP_ROCK,
		/** Stairs that rise away from the middle. */
		SEAT,
		/** Stairs that rise towards the middle. */
		STEP,
		CHAIN, LANTERN, ROD;

		private static final Part[] COLORS = {ORANGE, RED, YELLOW, WHITE, BLUE, GREEN};

		static Part color(int index) {
			return COLORS[Math.floorMod(index, 6)];
		}
	}

	private final int radius;
	/** By position on the floor: 0 for none, 1 around a pad, 2 on its gold middle. */
	private final byte[][] pads;

	public ArenaLayout(int radius) {
		this.radius = radius;
		pads = new byte[radius * 2 + 1][radius * 2 + 1];

		for (int i = 0; i < PADS; i++) {
			int[] spot = spot(i, PADS);

			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					pads[spot[0] + x + radius][spot[1] + z + radius] = (byte) (x == 0 && z == 0 ? 2 : 1);
				}
			}
		}
	}

	/** Half the width of everything that is built. */
	public int reach() {
		return radius + SURROUNDINGS;
	}

	// ---------------------------------------------------------------- spawns

	/** Spot number {@code index} of {@code count}, evenly spaced around a circle. Returns {x, z}. */
	private int[] spot(int index, int count) {
		double angle = Math.PI * 2 * index / count;
		return new int[] {
				(int) Math.round(Math.cos(angle) * (radius - 4)),
				(int) Math.round(Math.sin(angle) * (radius - 4))
		};
	}

	/** Up to 16 fighters share out the gold pads. Bigger groups are spread evenly around the same circle. */
	public int[] spawn(int index, int fighters) {
		if (fighters > PADS) return spot(index, fighters);
		return spot(index * PADS / fighters, PADS);
	}

	// ---------------------------------------------------------------- shape

	/** Distance from the middle, measured so that equal distances form an octagon. */
	private static double octagon(int x, int z) {
		int ax = Math.abs(x);
		int az = Math.abs(z);
		return Math.max(Math.max(ax, az), (ax + az) / 1.5);
	}

	/** The direction from the middle to a column: 0 north, 1 east, 2 south, 3 west. */
	public static int outward(int x, int z) {
		if (Math.abs(x) > Math.abs(z)) return x > 0 ? 1 : 3;
		return z > 0 ? 2 : 0;
	}

	public Part partAt(int x, int y, int z) {
		if (y < BOTTOM || y > TOP || Math.abs(x) > reach() || Math.abs(z) > reach()) return Part.AIR;
		double q = octagon(x, z);

		Part tower = tower(x, y, z);
		if (tower != null) return tower;
		if (y < 0) return island(x, y, z, q);
		if (q < radius) return y == 0 ? floor(x, z) : inside(x, y, z);
		if (q < radius + STANDS_START) return wall(x, y, z, q);
		if (q < radius + STANDS_END) return stands(x, y, z, q);
		if (q < radius + RIM_END) return rim(x, y, z, q);
		return Part.AIR;
	}

	// ---------------------------------------------------------------- floor

	private Part floor(int x, int z) {
		int pad = pads[x + radius][z + radius];
		if (pad == 2) return Part.GOLD;
		if (pad == 1) return Part.DARK_CHISELED;

		int ax = Math.abs(x);
		int az = Math.abs(z);
		if (Math.max(ax, az) <= MOSAIC) return mosaic(x, z);

		double distance = Math.sqrt(x * x + z * z);
		if (isGlowing(x, z)) return Part.GLOW_GLASS;
		int band = (int) Math.round(distance);
		if (band == glowRing() - 1 || band == glowRing() + 1) return Part.DARK_BRICKS;
		if (band == colorRing()) return Part.color(sector(x, z));
		if (band == colorRing() - 1 || band == colorRing() + 1) return Part.BLACK;
		if (ax == 1 || az == 1) return Part.DARK_BRICKS;
		if (x % 6 == 0 && z % 6 == 0) return Part.LAMP;

		int dice = hash(x, 0, z) % 100;
		if (dice < 4) return Part.GILDED;
		if (dice < 20) return Part.CRACKED_TILES;
		if (dice < 34) return Part.BRICKS;
		return Math.floorMod(x + z, 2) == 0 ? Part.TILES : Part.POLISHED;
	}

	/** One scrambled face of a cube around the podium, with lamps where its lines cross. */
	private static Part mosaic(int x, int z) {
		int u = x + MOSAIC;
		int v = z + MOSAIC;
		if (u % 4 == 0 && v % 4 == 0) return Part.LAMP;
		if (u % 4 == 0 || v % 4 == 0) return Part.BLACK;
		return Part.color(u / 4 * 2 + v / 4 * 5 + u / 4 * (v / 4));
	}

	private int glowRing() {
		return radius / 2 + 1;
	}

	private int colorRing() {
		return radius - 7;
	}

	/** A glowing ring, and four glowing lines from the mosaic to it. */
	private boolean isGlowing(int x, int z) {
		int band = (int) Math.round(Math.sqrt(x * x + z * z));
		return band == glowRing() || (x == 0 || z == 0) && band < glowRing();
	}

	/** One of six equal slices, one for each color. */
	private static int sector(int x, int z) {
		return (int) Math.floor((Math.atan2(z, x) + Math.PI) / (Math.PI / 3)) % 6;
	}

	// ---------------------------------------------------------------- inside the walls

	private Part inside(int x, int y, int z) {
		if (y == CEILING) return Part.BARRIER;
		if (y > CEILING) return hangingCube(x, y, z);
		if (pads[x + radius][z + radius] != 0) return Part.AIR;

		int ax = Math.abs(x);
		int az = Math.abs(z);
		int far = Math.max(ax, az);

		// The podium in the middle, where the border ends.
		if (y == 1 && far <= 1) return far == 0 ? Part.GOLD : Part.DARK_CHISELED;
		if (y == 1 && far == 2) return ax == 2 && az == 2 ? Part.GILDED : Part.STEP;

		Part ruin = ruin(ax, y, az);
		if (ruin != Part.AIR) return ruin;
		Part gate = gate(far, y, Math.min(ax, az));
		if (gate != Part.AIR) return gate;
		return cover(ax, y, az);
	}

	/** A shattered cube in each corner. The side towards the middle has crumbled into steps that can be climbed. */
	private Part ruin(int ax, int y, int az) {
		int first = (int) Math.round(radius * 0.38) - RUIN_SIZE / 2;
		int u = ax - first;
		int v = az - first;
		int height = y - 1;
		if (u < 0 || v < 0 || u >= RUIN_SIZE || v >= RUIN_SIZE || height >= RUIN_SIZE - 1) return Part.AIR;

		int depth = u + v - height;
		if (depth < 1) return Part.AIR;
		if (depth == 1) return hash(ax, y, az) % 3 == 0 ? Part.AMETHYST : Part.CRYING;

		// It has sunk one block into the floor.
		int sticker = CubeLayout.stickerAt(1, u, height + 1, v);
		if (sticker >= 0) return Part.color(hash(sticker, 7, 3));
		return sticker == CubeLayout.BORDER ? Part.BLACK : Part.CRYING;
	}

	/** An archway in front of each of the four main pads, with low walls on both sides. */
	private Part gate(int out, int y, int side) {
		int line = (int) Math.round(radius * 0.62);
		if (out != line) return Part.AIR;

		if (side == 3 || side == 4) {
			if (y == 1 || y == 6) return Part.DARK_CHISELED;
			if (y < 6) return side == 3 ? Part.COLUMN : Part.DARK_BRICKS;
		}

		if (side <= 5 && y == 7) return Part.DARK_BRICKS;
		if (side <= 3 && y == 8) return side == 0 ? Part.LAMP : Part.GILDED;
		if (side == 0 && y == 6) return Part.LANTERN;
		if (side >= 5 && side <= 7 && y <= 2) return y == 2 && side == 7 ? Part.AIR : Part.CRACKED_DARK_BRICKS;
		return Part.AIR;
	}

	/** Low walls around the mosaic, for the end of the match. */
	private static Part cover(int ax, int y, int az) {
		int far = Math.max(ax, az);
		int near = Math.min(ax, az);
		if (far != MOSAIC + 1 || near < 2 || near > 4) return Part.AIR;
		if (y == 1) return Part.BRICKS;
		if (y == 2) return near == 3 ? Part.CHISELED : Part.CRACKED_BRICKS;
		return y == 3 && near == 3 ? Part.ROD : Part.AIR;
	}

	/** The solved cube above the arena, with chains and lanterns below it. */
	private static Part hangingCube(int x, int y, int z) {
		int size = CubeLayout.size(CUBE_STICKER);
		int half = size / 2;
		int sticker = CubeLayout.stickerAt(CUBE_STICKER, x + half, y - CUBE_BOTTOM, z + half);

		if (sticker >= 0) return Part.color(sticker / 9);

		if (sticker == CubeLayout.BORDER) {
			boolean corner = (x + half) % 4 == 0 && (y - CUBE_BOTTOM) % 4 == 0 && (z + half) % 4 == 0;
			return corner ? Part.LAMP : Part.BLACK;
		}

		int ax = Math.abs(x);
		int az = Math.abs(z);

		if (y < CUBE_BOTTOM && (ax == half && az == half || ax == 2 && az == 2)) {
			return y == CEILING + 1 ? Part.LANTERN : Part.CHAIN;
		}

		return Part.AIR;
	}

	// ---------------------------------------------------------------- walls and stands

	/** Counts along the wall, so that patterns follow it round the octagon. */
	private static int along(int x, int z) {
		int ax = Math.abs(x);
		int az = Math.abs(z);
		if (ax >= az * 2) return z;
		if (az >= ax * 2) return x;
		return ax - az;
	}

	/** Two rows of 3x3 stickers all the way round: one giant scrambled cube. */
	private Part wall(int x, int y, int z, double q) {
		boolean front = q < radius + 1;

		if (y > WALL_HEIGHT) {
			if (front && y <= CEILING) return Part.BARRIER;
			return !front && y == WALL_HEIGHT + 1 && Math.floorMod(along(x, z), 2) == 0 ? Part.DARK_BRICKS : Part.AIR;
		}

		if (!front) return Part.BRICKS;
		if (y == 0) return Part.DARK_BRICKS;

		int column = Math.floorMod(along(x, z) + 2, 4);
		if (column == 0 || y % 4 == 0) return column == 0 && y % 4 == 0 ? Part.LAMP : Part.BLACK;
		int tile = Math.floorDiv(along(x, z) + 2, 4);
		return Part.color(hash(tile, y / 4, outward(x, z) * 2 + (Math.abs(x) * 2 > Math.abs(z) && Math.abs(z) * 2 > Math.abs(x) ? 1 : 0)));
	}

	private Part stands(int x, int y, int z, double q) {
		int row = (int) (q - radius - STANDS_START);
		int height = WALL_HEIGHT + row;
		if (y > height) return Part.AIR;

		boolean aisle = Math.floorMod(along(x, z), 12) == 6;
		if (y < height) return y == 0 ? Part.DARK_BRICKS : Part.BRICKS;
		if (aisle) return row % 3 == 1 ? Part.LAMP : Part.SEAT;
		return row % 3 == 2 ? Part.color(sector(x, z)) : Part.SEAT;
	}

	/** The colonnade around the top of the stands, with banners hanging in every other bay. */
	private Part rim(int x, int y, int z, double q) {
		boolean outer = q >= radius + STANDS_END + 1;
		int step = Math.floorMod(along(x, z) + 1, 6);
		int bay = Math.floorDiv(along(x, z) + 1, 6);
		boolean pillar = step == 0 || step == 1;

		if (y < RIM_FLOOR) {
			if (!outer) return Part.BRICKS;
			if (pillar) return Part.DARK_BRICKS;
			// Glowing windows on the outside.
			return (y == 5 || y == 6 || y == 11 || y == 12) && (step == 3 || step == 4) ? Part.GLOW : Part.CRACKED_BRICKS;
		}

		if (y == RIM_FLOOR) return Part.DARK_BRICKS;

		if (y < RIM_FLOOR + 8) {
			if (pillar) return y == RIM_FLOOR + 1 || y == RIM_FLOOR + 7 ? Part.DARK_CHISELED : Part.COLUMN;
			if (!outer && y == RIM_FLOOR + 7 && (step == 2 || step == 5)) return Part.DARK_BRICKS;

			if (outer && Math.floorMod(bay, 2) == 0 && (step == 3 || step == 4)) {
				int length = y - RIM_FLOOR;
				return length >= 3 ? length == 3 || length == 6 ? Part.BLACK : Part.color(sector(x, z)) : Part.AIR;
			}

			return !outer && Math.floorMod(bay, 2) != 0 && step == 3 && y == RIM_FLOOR + 7 ? Part.LANTERN : Part.AIR;
		}

		if (y == RIM_FLOOR + 8) return pillar ? Part.GILDED : Part.DARK_BRICKS;
		if (y == RIM_FLOOR + 9) return Part.BRICKS;
		return y == RIM_FLOOR + 10 && outer && step % 2 == 0 ? Part.DARK_BRICKS : Part.AIR;
	}

	/** A round tower on each corner of the octagon, with a glowing crown in one of the cube's colors. */
	private Part tower(int x, int y, int z) {
		int far = radius + RIM_END - 1;
		int ax = Math.abs(x);
		int az = Math.abs(z);
		int dx = Math.max(ax, az) - far;
		int dz = Math.min(ax, az) - far / 2;
		int distance = dx * dx + dz * dz;
		if (distance > 17 || y < -4) return null;

		Part color = Part.color(outward(x, z) * 2 + (x > 0 == z > 0 ? 0 : 1));
		if (y == TOP) return distance == 0 ? Part.ROD : Part.AIR;
		if (y == TOP - 1) return distance <= 1 ? color : Part.AIR;
		if (y == TOP - 2) return distance <= 2 ? Part.GLOW : Part.AIR;
		if (y == TOP - 3) return distance <= 5 ? color : Part.AIR;
		if (y == TOP - 4) return distance <= 10 ? Part.BLACK : Part.AIR;
		if (y == TOP - 5) return distance <= 17 ? Part.DARK_BRICKS : Part.AIR;
		if (distance > 10) return null;

		if (y > RIM_FLOOR && y < TOP - 5 && distance > 5) {
			int band = y % 6;
			if (band == 0) return color;
			if (band == 3 && (dx == 0 || dz == 0)) return Part.GLOW;
		}

		if (y % 6 == 1) return Part.DARK_CHISELED;
		return hash(x, y, z) % 5 == 0 ? Part.CRACKED_DARK_BRICKS : Part.DARK_BRICKS;
	}

	// ---------------------------------------------------------------- below

	private Part island(int x, int y, int z, double q) {
		double edge = radius + RIM_END;
		if (q >= edge) return Part.AIR;

		if (y == -1) {
			if (q < radius && pads[x + radius][z + radius] == 0 && Math.max(Math.abs(x), Math.abs(z)) > MOSAIC
					&& isGlowing(x, z)) return Part.GLOW;
			return Part.BEDROCK;
		}

		// A rough cone, with clusters that hang lower.
		double thickness = -BOTTOM * (1 - Math.pow(q / edge, 2)) + 2;
		thickness += hash(Math.floorDiv(x, 3), 1, Math.floorDiv(z, 3)) % 5 - 2 + hash(x, 2, z) % 3 - 1;
		if (-y > thickness) return Part.AIR;
		int dice = hash(x, y, z) % 100;
		if (-y > thickness - 1.5 && dice < 12) return Part.AMETHYST;
		if (dice < 3) return Part.CRYING;
		return dice < 45 || y > -5 ? Part.DEEP_ROCK : Part.ROCK;
	}

	/** A fixed number for a position that looks random. Never negative. */
	private static int hash(int x, int y, int z) {
		int h = x * 73428767 ^ y * 912931 ^ z * 42317861;
		h = (h ^ h >>> 13) * 1274126177;
		return (h ^ h >>> 16) & 0x7FFFFFFF;
	}
}
