package com.rubikcube.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Where a player was, and in which game mode, before the deathmatch. */
public record ReturnPoint(GlobalPos pos, float yaw, float pitch, int gameMode) {
	public static final Codec<ReturnPoint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			GlobalPos.CODEC.fieldOf("pos").forGetter(ReturnPoint::pos),
			Codec.FLOAT.fieldOf("yaw").forGetter(ReturnPoint::yaw),
			Codec.FLOAT.fieldOf("pitch").forGetter(ReturnPoint::pitch),
			Codec.INT.fieldOf("game_mode").forGetter(ReturnPoint::gameMode)
	).apply(instance, ReturnPoint::new));

	public static ReturnPoint of(ServerPlayer player) {
		return new ReturnPoint(GlobalPos.of(player.level().dimension(), player.blockPosition()),
				player.getYRot(), player.getXRot(), player.gameMode.getGameModeForPlayer().getId());
	}

	public GameType gameType() {
		return GameType.byId(gameMode);
	}
}
