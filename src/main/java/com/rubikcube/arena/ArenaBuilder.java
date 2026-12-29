package com.rubikcube.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import com.rubikcube.arena.ArenaLayout.Tile;
import com.rubikcube.config.ModConfig;

/** Builds or clears the arena a little each tick, and knows which of its blocks are protected. */
public final class ArenaBuilder {
	private static final int HEIGHT = 14;
	private static final int BLOCKS_PER_TICK = 1500;
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private final ServerLevel level;
	private final BlockPos center;
	private final int radius;
	/** Position in the build, or -1 when nothing is being built. */
	private int cursor = -1;
	private boolean clearing;
	private boolean standing;

	public ArenaBuilder(ServerLevel level, boolean standing) {
		ModConfig config = ModConfig.get();
		this.level = level;
		this.standing = standing;
		radius = config.arenaRadius;
		// Keeps the arena inside the world in every dimension.
		center = new BlockPos(config.arenaX,
				Math.clamp(config.arenaY, level.getMinY() + 2, level.getMaxY() - HEIGHT - 1), config.arenaZ);
	}

	public void startBuilding() {
		cursor = 0;
		clearing = false;
		standing = true;
	}

	/** Removes the whole arena at once. */
	public void clear() {
		cursor = 0;
		clearing = true;
		while (isWorking()) tick();
		standing = false;
	}

	public boolean isWorking() {
		return cursor >= 0;
	}

	public void tick() {
		if (cursor < 0) return;
		int width = radius * 2 + 1;
		int layers = HEIGHT + 2;
		int total = width * width * layers;
		int end = Math.min(total, cursor + BLOCKS_PER_TICK);

		// Column by column, so each chunk is finished before the next one is loaded.
		for (; cursor < end; cursor++) {
			int y = cursor % layers - 1;
			int z = cursor / layers % width - radius;
			int x = cursor / layers / width - radius;
			BlockState wanted = clearing ? Blocks.AIR.defaultBlockState() : state(ArenaLayout.tileAt(radius, HEIGHT, x, y, z));
			BlockPos pos = center.offset(x, y, z);
			if (level.getBlockState(pos) != wanted) level.setBlock(pos, wanted, QUIET);
		}

		if (cursor >= total) cursor = -1;
	}

	private static BlockState state(Tile tile) {
		return switch (tile) {
			case OUTSIDE, AIR -> Blocks.AIR.defaultBlockState();
			case BASE, WALL -> Blocks.BEDROCK.defaultBlockState();
			case FLOOR -> Blocks.POLISHED_ANDESITE.defaultBlockState();
			case LIGHT -> Blocks.SEA_LANTERN.defaultBlockState();
			case PAD -> Blocks.GOLD_BLOCK.defaultBlockState();
			case BARRIER -> Blocks.BARRIER.defaultBlockState();
			case PILLAR -> Blocks.CONCRETE.black().defaultBlockState();
			case COVER -> Blocks.STONE_BRICKS.defaultBlockState();
		};
	}

	public ServerLevel level() {
		return level;
	}

	public boolean isStanding() {
		return standing;
	}

	public boolean isProtected(Level where, BlockPos pos) {
		if (!standing || where != level) return false;
		Tile tile = ArenaLayout.tileAt(radius, HEIGHT,
				pos.getX() - center.getX(), pos.getY() - center.getY(), pos.getZ() - center.getZ());
		return tile != Tile.OUTSIDE && tile != Tile.AIR;
	}

	public boolean contains(Level where, Vec3 pos) {
		return where == level && Math.abs(pos.x - center.getX() - 0.5) < radius
				&& Math.abs(pos.z - center.getZ() - 0.5) < radius
				&& pos.y >= center.getY() && pos.y <= center.getY() + HEIGHT;
	}

	public Vec3 spawn(int index, int fighters) {
		int[] spot = ArenaLayout.spawn(radius, index, fighters);
		return new Vec3(center.getX() + spot[0] + 0.5, center.getY() + 1, center.getZ() + spot[1] + 0.5);
	}

	/** The middle of the arena, on top of the low block that stands there. */
	public Vec3 middle() {
		return new Vec3(center.getX() + 0.5, center.getY() + 2, center.getZ() + 0.5);
	}

	/** Distance from the middle to the inside of the walls. */
	public double innerReach() {
		return radius - 0.5;
	}

	/** Above the middle, for spectators. */
	public Vec3 overview() {
		return new Vec3(center.getX() + 0.5, center.getY() + 8, center.getZ() + 0.5);
	}

	/** The yaw that looks from {@code from} to the middle. */
	public float facingCenter(Vec3 from) {
		double x = center.getX() + 0.5 - from.x;
		double z = center.getZ() + 0.5 - from.z;
		return (float) Math.toDegrees(Math.atan2(-x, z));
	}
}
