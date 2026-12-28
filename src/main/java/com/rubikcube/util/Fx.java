package com.rubikcube.util;

import java.util.List;
import java.util.Set;

import it.unimi.dsi.fastutil.ints.IntList;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;

/** Sounds, titles, fireworks and other small helpers. */
public final class Fx {
	/** Marks celebration rockets, which must not hurt anyone. */
	public static final String SHOW_TAG = "rubikcube_show";
	private static final int[] COLORS = {0xFFFFFF, 0xFFD83D, 0xB02E26, 0xF9801D, 0x3C44AA, 0x5E7C16};

	private Fx() {
	}

	/** Plays at a place, so players further away hear it more quietly. An unknown id simply plays nothing. */
	public static void sound(ServerLevel level, Vec3 at, String id, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, event(id), SoundSource.BLOCKS, volume, pitch);
	}

	/** Plays at full volume for every player, wherever they are. */
	public static void soundAll(MinecraftServer server, String id, float pitch) {
		Holder<SoundEvent> sound = Holder.direct(event(id));

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			player.connection.send(new ClientboundSoundPacket(sound, SoundSource.MASTER,
					player.getX(), player.getY(), player.getZ(), 1.0F, pitch, player.level().getRandom().nextLong()));
		}
	}

	private static SoundEvent event(String id) {
		return SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id));
	}

	public static void titleAll(MinecraftServer server, Component title, Component subtitle, int stayTicks) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(5, stayTicks, 10));
			player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
			player.connection.send(new ClientboundSetTitleTextPacket(title));
		}
	}

	public static void chatAll(MinecraftServer server, Component message) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) player.sendSystemMessage(message);
	}

	public static void actionBarAll(MinecraftServer server, Component message) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) player.sendOverlayMessage(message);
	}

	public static void firework(ServerLevel level, Vec3 at) {
		RandomSource random = level.getRandom();
		int color = COLORS[random.nextInt(COLORS.length)];
		int fade = COLORS[random.nextInt(COLORS.length)];
		ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
		rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(new FireworkExplosion(
				FireworkExplosion.Shape.LARGE_BALL, IntList.of(color), IntList.of(fade), true, true))));
		FireworkRocketEntity entity = new FireworkRocketEntity(level, at.x, at.y, at.z, rocket);
		entity.addTag(SHOW_TAG);
		level.addFreshEntity(entity);
	}

	public static void teleport(ServerPlayer player, ServerLevel level, Vec3 to, float yaw, float pitch) {
		player.stopRiding();
		player.teleportTo(level, to.x, to.y, to.z, Set.of(), yaw, pitch, true);
		player.resetFallDistance();
	}
}
