package com.rubikcube.cube;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

import com.rubikcube.game.RubikData;

/**
 * The cube, pedestal and button as blocks in the world. The pedestal stands where the One Block was, and the cube
 * floats to its north so that a whole face is in view from the button.
 */
public final class CubeBlocks {
	/** Sends the change to players but skips neighbour updates, which keeps a slice turn cheap. */
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final int PLATFORM_RADIUS = 3;

	/** Indexed by face: orange, red, yellow, white, blue, green. */
	private static final BlockState[] COLORS = {
			Blocks.CONCRETE.orange().defaultBlockState(),
			Blocks.CONCRETE.red().defaultBlockState(),
			Blocks.CONCRETE.yellow().defaultBlockState(),
			Blocks.CONCRETE.white().defaultBlockState(),
			Blocks.CONCRETE.blue().defaultBlockState(),
			Blocks.CONCRETE.green().defaultBlockState()
	};
	private static final BlockState FRAME = Blocks.CONCRETE.black().defaultBlockState();
	private static final BlockState PEDESTAL = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
	private static final BlockState PLATFORM = Blocks.SMOOTH_STONE.defaultBlockState();
	private static final BlockState BUTTON = Blocks.STONE_BUTTON.defaultBlockState()
			.setValue(ButtonBlock.FACE, AttachFace.FLOOR);

	private final ServerLevel level;
	private final BlockPos pedestal;
	private final BlockPos corner;
	private final int sticker;
	private final int size;
	/** The blocks of each sticker, so a turn only touches the ones that change. */
	private final List<List<BlockPos>> stickers = new ArrayList<>();

	private CubeState shown;
	private boolean pressed;

	public CubeBlocks(ServerLevel level, RubikData data) {
		this.level = level;
		pedestal = data.origin().pos();
		sticker = data.stickerSize();
		size = CubeLayout.size(sticker);
		corner = pedestal.offset(-(size / 2), -1, -data.cubeDistance() - size);
		shown = data.cube().copy();

		for (int i = 0; i < CubeState.STICKERS; i++) stickers.add(new ArrayList<>());

		for (BlockPos pos : box()) {
			int index = indexAt(pos);
			if (index >= 0) stickers.get(index).add(pos.immutable());
		}
	}

	/** True if a cube with its pedestal at {@code pedestal} fits between the bottom and top of the world. */
	public static boolean fits(ServerLevel level, BlockPos pedestal, int sticker) {
		return pedestal.getY() - 1 >= level.getMinY() && pedestal.getY() + CubeLayout.size(sticker) <= level.getMaxY();
	}

	public ServerLevel level() {
		return level;
	}

	public BlockPos pedestal() {
		return pedestal;
	}

	public Vec3 center() {
		double half = size / 2.0;
		return new Vec3(corner.getX() + half, corner.getY() + half, corner.getZ() + half);
	}

	public int size() {
		return size;
	}

	/** Where someone lands if their own spot has gone: on the platform, facing the cube. */
	public Vec3 platformSpot() {
		return new Vec3(pedestal.getX() + 0.5, pedestal.getY(), pedestal.getZ() + 2.5);
	}

	// ---------------------------------------------------------------- building

	public void build() {
		for (BlockPos pos : box()) level.setBlock(pos, wanted(pos), QUIET);

		for (BlockPos pos : platform()) {
			if (level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, PLATFORM, QUIET);
		}

		level.setBlock(pedestal, PEDESTAL, QUIET);
		level.setBlock(pedestal.above(), button(), QUIET);
	}

	public void remove() {
		BlockState air = Blocks.AIR.defaultBlockState();
		level.setBlock(pedestal.above(), air, QUIET);
		level.setBlock(pedestal, air, QUIET);

		for (BlockPos pos : platform()) {
			if (level.getBlockState(pos).is(PLATFORM.getBlock())) level.setBlock(pos, air, QUIET);
		}

		for (BlockPos pos : box()) level.setBlock(pos, air, QUIET);
	}

	/** Shows a new cube state, changing only the stickers whose color is different. */
	public void show(CubeState cube) {
		for (int i = 0; i < CubeState.STICKERS; i++) {
			int color = cube.color(i);
			if (color == shown.color(i)) continue;
			for (BlockPos pos : stickers.get(i)) level.setBlock(pos, COLORS[color], QUIET);
		}

		shown = cube.copy();
	}

	public void setPressed(boolean pressed) {
		this.pressed = pressed;
		level.setBlock(pedestal.above(), button(), QUIET);
	}

	/** Puts back anything that withers, pistons or creative players changed. Never loads a chunk. */
	public void repair() {
		for (BlockPos pos : box()) {
			if (indexAt(pos) != CubeLayout.NOT_SURFACE) repair(pos, wanted(pos));
		}

		repair(pedestal, PEDESTAL);
		repair(pedestal.above(), button());
	}

	private void repair(BlockPos pos, BlockState wanted) {
		if (level.hasChunkAt(pos) && level.getBlockState(pos) != wanted) level.setBlock(pos, wanted, QUIET);
	}

	// ---------------------------------------------------------------- queries

	public boolean isTrigger(BlockPos pos) {
		return pos.equals(pedestal) || pos.equals(pedestal.above());
	}

	/** The cube, pedestal and button, which nobody may break. */
	public boolean isProtected(BlockPos pos) {
		return isTrigger(pos) || dx(pos) >= 0 && dx(pos) < size && dy(pos) >= 0 && dy(pos) < size
				&& dz(pos) >= 0 && dz(pos) < size;
	}

	/** Explosions also spare the platform, so nobody is left without a way to the button. */
	public boolean isBlastProof(BlockPos pos) {
		return isProtected(pos) || pos.getY() == pedestal.getY() - 1
				&& Math.abs(pos.getX() - pedestal.getX()) <= PLATFORM_RADIUS
				&& Math.abs(pos.getZ() - pedestal.getZ()) <= PLATFORM_RADIUS;
	}

	// ---------------------------------------------------------------- helpers

	private Iterable<BlockPos> box() {
		return BlockPos.betweenClosed(corner, corner.offset(size - 1, size - 1, size - 1));
	}

	private Iterable<BlockPos> platform() {
		return BlockPos.betweenClosed(pedestal.offset(-PLATFORM_RADIUS, -1, -PLATFORM_RADIUS),
				pedestal.offset(PLATFORM_RADIUS, -1, PLATFORM_RADIUS));
	}

	private int dx(BlockPos pos) {
		return pos.getX() - corner.getX();
	}

	private int dy(BlockPos pos) {
		return pos.getY() - corner.getY();
	}

	private int dz(BlockPos pos) {
		return pos.getZ() - corner.getZ();
	}

	private int indexAt(BlockPos pos) {
		return CubeLayout.stickerAt(sticker, dx(pos), dy(pos), dz(pos));
	}

	private BlockState wanted(BlockPos pos) {
		int index = indexAt(pos);
		return index >= 0 ? COLORS[shown.color(index)] : FRAME; // Solid black inside, so nothing can spawn there.
	}

	private BlockState button() {
		return BUTTON.setValue(ButtonBlock.POWERED, pressed);
	}
}
