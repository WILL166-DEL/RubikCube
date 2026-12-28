package com.rubikcube.event;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;

import com.rubikcube.config.ModConfig;
import com.rubikcube.game.CubeGame;
import com.rubikcube.game.UnluckyChaos;

/** Decides which blocks nobody may touch. */
public final class Protection {
	private Protection() {
	}

	/** The cube, the button and the arena's own blocks. Blocks that fighters place in the arena are fair game. */
	public static boolean isProtected(Level level, BlockPos pos) {
		CubeGame game = CubeGame.get();
		if (game == null) return false;
		return game.cube() != null && game.cube().level() == level && game.cube().isProtected(pos)
				|| game.arena() != null && game.arena().isProtected(level, pos);
	}

	/** Takes protected blocks off the list an explosion is about to destroy. */
	public static void filterExplosion(Explosion explosion, List<BlockPos> blocks) {
		CubeGame game = CubeGame.get();
		if (game == null || blocks.isEmpty()) return;

		if (!ModConfig.get().chaosBreaksBlocks
				&& (isChaos(explosion.getDirectSourceEntity()) || isChaos(explosion.getIndirectSourceEntity()))) {
			blocks.clear();
			return;
		}

		Level level = explosion.level();
		blocks.removeIf(pos -> isProtected(level, pos)
				|| game.cube() != null && game.cube().level() == level && game.cube().isBlastProof(pos));
	}

	private static boolean isChaos(Entity entity) {
		return entity != null && entity.entityTags().contains(UnluckyChaos.TAG);
	}
}
