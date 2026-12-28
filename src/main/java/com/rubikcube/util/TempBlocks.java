package com.rubikcube.util;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Traps built from blocks. They only fill empty space, and everything goes back afterwards. */
public final class TempBlocks {
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private record Change(BlockState original, Block temporary) {
	}

	private record Trap(ServerLevel level, Map<BlockPos, Change> changes, long due) {
	}

	private final List<Trap> traps = new ArrayList<>();
	private long now;

	/** Places the blocks that fit into empty space and removes them again after {@code ticks}. */
	public void place(ServerLevel level, Map<BlockPos, BlockState> blocks, int ticks) {
		Map<BlockPos, Change> changes = new LinkedHashMap<>();

		blocks.forEach((pos, state) -> {
			BlockState original = level.getBlockState(pos);
			if (!original.canBeReplaced() || !original.getFluidState().isEmpty() || isTemporary(level, pos)) return;

			changes.put(pos, new Change(original, state.getBlock()));
			// Lava needs a full update to start flowing. AIR marks a spot that the lava will flow into.
			if (!state.isAir()) level.setBlock(pos, state, state.is(Blocks.LAVA) ? Block.UPDATE_ALL : QUIET);
		});

		if (!changes.isEmpty()) traps.add(new Trap(level, changes, now + ticks));
	}

	private boolean isTemporary(ServerLevel level, BlockPos pos) {
		return traps.stream().anyMatch(trap -> trap.level == level && trap.changes.containsKey(pos));
	}

	public void tick() {
		now++;
		Iterator<Trap> iterator = traps.iterator();

		while (iterator.hasNext()) {
			Trap trap = iterator.next();

			if (trap.due <= now) {
				restore(trap);
				iterator.remove();
			}
		}
	}

	public void restoreAll() {
		traps.forEach(TempBlocks::restore);
		traps.clear();
	}

	private static void restore(Trap trap) {
		// Lava first, so it cannot leak out while the walls come down.
		trap.changes.forEach((pos, change) -> {
			if (trap.level.getBlockState(pos).is(Blocks.LAVA)) trap.level.setBlock(pos, change.original, QUIET);
		});
		trap.changes.forEach((pos, change) -> {
			// Blocks a player has placed in the meantime stay.
			if (trap.level.getBlockState(pos).is(change.temporary)) trap.level.setBlock(pos, change.original, QUIET);
		});
	}
}
