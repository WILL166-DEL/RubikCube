package com.rubikcube.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import com.rubikcube.arena.ArenaLayout.Part;
import com.rubikcube.config.ModConfig;

/** Builds or clears the arena a little each tick, and knows which of its blocks are protected. */
public final class ArenaBuilder {
	/** Most positions looked at, and most blocks changed, in one tick. */
	private static final int CHECKS_PER_TICK = 6000;
	private static final int CHANGES_PER_TICK = 3000;
	/** Stops early when a tick gets slow, for example while new chunks are being made. */
	private static final long NANOS_PER_TICK = 20_000_000;
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final int LAYERS = ArenaLayout.TOP - ArenaLayout.BOTTOM + 1;

	private final ServerLevel level;
	private final BlockPos center;
	private final ArenaLayout layout;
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
		layout = new ArenaLayout(radius);
		// Keeps the arena inside the world in every dimension.
		int lowest = level.getMinY() - ArenaLayout.BOTTOM;
		int highest = Math.max(lowest, level.getMaxY() - ArenaLayout.TOP);
		center = new BlockPos(config.arenaX, Math.clamp(config.arenaY, lowest, highest), config.arenaZ);
	}

	public void startBuilding() {
		cursor = 0;
		clearing = false;
		standing = true;
	}

	/** Starts taking the arena down. Keep calling {@link #tick()} until {@link #isWorking()} is false. */
	public void startClearing() {
		cursor = 0;
		clearing = true;
		standing = false;
	}

	/** Does all the work that is left at once. */
	public void finish() {
		while (isWorking()) work(Integer.MAX_VALUE, Integer.MAX_VALUE, Long.MAX_VALUE);
	}

	public boolean isWorking() {
		return cursor >= 0;
	}

	public void tick() {
		if (isWorking()) work(CHECKS_PER_TICK, CHANGES_PER_TICK, NANOS_PER_TICK);
	}

	private void work(int checks, int changes, long nanos) {
		int reach = layout.reach();
		int width = reach * 2 + 1;
		int total = width * width * LAYERS;
		long start = System.nanoTime();

		// Column by column, so each chunk is finished before the next one is loaded.
		while (cursor < total && checks-- > 0 && changes > 0) {
			int y = cursor % LAYERS + ArenaLayout.BOTTOM;
			int z = cursor / LAYERS % width - reach;
			int x = cursor / LAYERS / width - reach;
			BlockState wanted = clearing ? Blocks.AIR.defaultBlockState() : state(layout.partAt(x, y, z), x, z);
			BlockPos pos = center.offset(x, y, z);

			if (level.getBlockState(pos) != wanted) {
				level.setBlock(pos, wanted, QUIET);
				changes--;
			}

			cursor++;
			if (cursor % LAYERS == 0 && System.nanoTime() - start > nanos) break;
		}

		if (cursor >= total) cursor = -1;
	}

	private static BlockState state(Part part, int x, int z) {
		return switch (part) {
			case SEAT -> stairs(Blocks.DEEPSLATE_BRICK_STAIRS, x, z, false);
			case STEP -> stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, x, z, true);
			case LANTERN -> Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
			default -> block(part).defaultBlockState();
		};
	}

	private static BlockState stairs(Block block, int x, int z, boolean inwards) {
		Direction outward = switch (ArenaLayout.outward(x, z)) {
			case 0 -> Direction.NORTH;
			case 1 -> Direction.EAST;
			case 2 -> Direction.SOUTH;
			default -> Direction.WEST;
		};
		return block.defaultBlockState().setValue(StairBlock.FACING, inwards ? outward.getOpposite() : outward);
	}

	private static Block block(Part part) {
		return switch (part) {
			case AIR, SEAT, STEP, LANTERN -> Blocks.AIR;
			case BARRIER -> Blocks.BARRIER;
			case BEDROCK -> Blocks.BEDROCK;
			case ORANGE -> Blocks.CONCRETE.orange();
			case RED -> Blocks.CONCRETE.red();
			case YELLOW -> Blocks.CONCRETE.yellow();
			case WHITE -> Blocks.CONCRETE.white();
			case BLUE -> Blocks.CONCRETE.blue();
			case GREEN -> Blocks.CONCRETE.green();
			case BLACK -> Blocks.CONCRETE.black();
			case TILES -> Blocks.DEEPSLATE_TILES;
			case CRACKED_TILES -> Blocks.CRACKED_DEEPSLATE_TILES;
			case POLISHED -> Blocks.POLISHED_DEEPSLATE;
			case BRICKS -> Blocks.DEEPSLATE_BRICKS;
			case CRACKED_BRICKS -> Blocks.CRACKED_DEEPSLATE_BRICKS;
			case CHISELED -> Blocks.CHISELED_DEEPSLATE;
			case DARK_BRICKS -> Blocks.POLISHED_BLACKSTONE_BRICKS;
			case CRACKED_DARK_BRICKS -> Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS;
			case DARK_CHISELED -> Blocks.CHISELED_POLISHED_BLACKSTONE;
			case GILDED -> Blocks.GILDED_BLACKSTONE;
			case COLUMN -> Blocks.POLISHED_BASALT;
			case GOLD -> Blocks.GOLD_BLOCK;
			case LAMP -> Blocks.SEA_LANTERN;
			case GLOW -> Blocks.SHROOMLIGHT;
			case GLOW_GLASS -> Blocks.STAINED_GLASS.orange();
			case CRYING -> Blocks.CRYING_OBSIDIAN;
			case AMETHYST -> Blocks.AMETHYST_BLOCK;
			case ROCK -> Blocks.BLACKSTONE;
			case DEEP_ROCK -> Blocks.DEEPSLATE;
			case CHAIN -> Blocks.IRON_CHAIN;
			case ROD -> Blocks.END_ROD;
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
		return layout.partAt(pos.getX() - center.getX(), pos.getY() - center.getY(), pos.getZ() - center.getZ()) != Part.AIR;
	}

	public boolean contains(Level where, Vec3 pos) {
		return where == level && Math.abs(pos.x - center.getX() - 0.5) < radius
				&& Math.abs(pos.z - center.getZ() - 0.5) < radius
				&& pos.y >= center.getY() && pos.y <= center.getY() + ArenaLayout.CEILING;
	}

	public Vec3 spawn(int index, int fighters) {
		int[] spot = layout.spawn(index, fighters);
		return new Vec3(center.getX() + spot[0] + 0.5, center.getY() + 1, center.getZ() + spot[1] + 0.5);
	}

	/** The middle of the arena, on top of the podium. */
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
