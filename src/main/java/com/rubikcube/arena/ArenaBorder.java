package com.rubikcube.arena;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;

import com.rubikcube.config.ModConfig;
import com.rubikcube.util.Text;

/**
 * The closing border. Players see and bump into Minecraft's own border, but it is only sent to them and never set on
 * the world, so a crash cannot leave a tiny border behind. The damage outside it is dealt here.
 */
public final class ArenaBorder {
	private static final int RESEND_INTERVAL = 100;
	/** Leeway, because a player's own screen can be slightly behind the server. */
	private static final double LEEWAY = 0.5;

	private final ServerLevel level;
	private final Vec3 middle;
	private final BorderSchedule schedule;
	/** Players who see the border. A respawned player is a new object, so they are sent it again. */
	private final Set<ServerPlayer> informed = Collections.newSetFromMap(new IdentityHashMap<>());

	public ArenaBorder(ArenaBuilder arena) {
		ModConfig config = ModConfig.get();
		level = arena.level();
		middle = arena.middle();
		schedule = new BorderSchedule(arena.innerReach(), Math.min(config.borderEndRadius, arena.innerReach()),
				config.borderDelaySeconds * 20, config.borderClosingSeconds * 20);
	}

	public boolean isMoving(int ticks) {
		return schedule.isMoving(ticks);
	}

	/** Keeps the border on every player's screen. Sent again now and then, in case something else replaced it. */
	public void show(Iterable<ServerPlayer> players, int ticks) {
		if (ticks % RESEND_INTERVAL == 0 || ticks == schedule.delayTicks()) informed.clear();

		for (ServerPlayer player : players) {
			if (player.level() == level && informed.add(player)) {
				player.connection.send(new ClientboundInitializeBorderPacket(picture(ticks)));
			}
		}
	}

	private WorldBorder picture(int ticks) {
		WorldBorder border = new WorldBorder();
		double size = schedule.reach(ticks) * 2;
		border.setCenter(middle.x, middle.z);
		border.setWarningBlocks(3);
		border.setWarningTime(0);

		if (schedule.isMoving(ticks)) {
			border.lerpSizeBetween(size, schedule.end() * 2, schedule.ticksLeft(ticks), level.getGameTime());
		} else {
			border.setSize(size);
		}

		return border;
	}

	/** Gives a player their world's real border back. */
	public static void hide(ServerPlayer player) {
		player.connection.send(new ClientboundInitializeBorderPacket(player.level().getWorldBorder()));
	}

	public boolean isInside(Vec3 pos, int ticks) {
		double reach = schedule.reach(ticks) + LEEWAY;
		return Math.abs(pos.x - middle.x) <= reach && Math.abs(pos.z - middle.z) <= reach;
	}

	/** Hurts a fighter who is outside. Call once a second. */
	public void punish(ServerPlayer player, int ticks) {
		if (!player.isAlive() || player.level() != level || isInside(player.position(), ticks)) return;
		player.sendOverlayMessage(Text.of(ChatFormatting.RED, "border.outside"));
		player.hurtServer(level, level.damageSources().outOfBorder(), (float) ModConfig.get().borderDamage);
	}
}
