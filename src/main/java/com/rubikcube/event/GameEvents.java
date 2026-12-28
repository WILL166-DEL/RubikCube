package com.rubikcube.event;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;

import com.rubikcube.game.CubeGame;
import com.rubikcube.util.Fx;
import com.rubikcube.util.Text;

/** Connects the game to what players do. */
public final class GameEvents {
	private GameEvents() {
	}

	public static void register() {
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (level.isClientSide() || !Protection.isProtected(level, pos)) return true;
			if (player instanceof ServerPlayer breaker) {
				breaker.sendOverlayMessage(Text.of(ChatFormatting.RED, "protected"));
			}

			return false;
		});

		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			CubeGame game = CubeGame.get();
			// The client passes, so it sends the click to the server, and the server decides.
			if (!(player instanceof ServerPlayer presser) || game == null || presser.isSpectator()) {
				return InteractionResult.PASS;
			}

			if (game.cube() == null || game.cube().level() != level || !game.cube().isTrigger(hit.getBlockPos())) {
				return InteractionResult.PASS;
			}

			if (hand == InteractionHand.MAIN_HAND) {
				Component problem = game.spin(false);
				if (problem != null) presser.sendOverlayMessage(problem);
			}

			return InteractionResult.SUCCESS;
		});

		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			Entity direct = source.getDirectEntity();
			// Celebration rockets are only for show.
			if (direct != null && direct.entityTags().contains(Fx.SHOW_TAG)) return false;

			CubeGame game = CubeGame.get();
			return game == null || !(entity instanceof ServerPlayer player) || !game.match().isSafe(player);
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			CubeGame game = CubeGame.get();
			if (game != null && entity instanceof ServerPlayer player) game.match().onDeath(player);
		});
	}
}
