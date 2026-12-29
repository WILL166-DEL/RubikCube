package com.rubikcube.arena;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import com.rubikcube.config.ModConfig;
import com.rubikcube.game.CubeGame;
import com.rubikcube.game.Phase;
import com.rubikcube.game.ReturnPoint;
import com.rubikcube.game.RubikData;
import com.rubikcube.util.Fx;
import com.rubikcube.util.Text;

/** Last player standing. Who is alive and where everyone came from is saved, so a restart does not end the match. */
public final class Deathmatch {
	private static final int CHECK_INTERVAL = 10;

	private final CubeGame game;
	private final MinecraftServer server;
	private final RubikData data;
	/** How long each missing fighter has been offline. */
	private final Map<UUID, Integer> offlineTicks = new HashMap<>();
	private ArenaBorder border;
	private int graceTicks;
	private int soloTicks;
	private int victoryTicks;
	private int ticks;

	public Deathmatch(CubeGame game, MinecraftServer server, RubikData data) {
		this.game = game;
		this.server = server;
		this.data = data;
		resetTimers();
	}

	private void resetTimers() {
		border = null;
		offlineTicks.clear();
		graceTicks = 0;
		soloTicks = ModConfig.get().soloSeconds * 20;
		victoryTicks = ModConfig.get().victorySeconds * 20;
	}

	// ---------------------------------------------------------------- start

	/** @return false if nobody is able to fight yet */
	public boolean start() {
		List<ServerPlayer> fighters = new ArrayList<>(
				server.getPlayerList().getPlayers().stream().filter(ServerPlayer::isAlive).toList());
		if (fighters.isEmpty()) return false;

		Collections.shuffle(fighters);
		resetTimers();
		graceTicks = ModConfig.get().graceSeconds * 20;

		if (!data.shouldRestorePvpOff() && !rules().get(GameRules.PVP)) {
			rules().set(GameRules.PVP, true, server);
			data.setRestorePvpOff(true);
		}

		// Everyone's way home is saved first, even for players on the death screen.
		server.getPlayerList().getPlayers().forEach(data::rememberReturn);
		data.startMatch(fighters.stream().map(ServerPlayer::getUUID).toList());

		for (int i = 0; i < fighters.size(); i++) prepare(fighters.get(i), i, fighters.size());

		Fx.soundAll(server, "entity.enderman.teleport", 0.8F);
		if (graceTicks == 0) announceFight();
		return true;
	}

	private void prepare(ServerPlayer player, int index, int fighters) {
		moveToPad(player, index, fighters);
		player.setGameMode(GameType.SURVIVAL);
		player.removeAllEffects();
		player.clearFire();
		player.setHealth(player.getMaxHealth());
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(20.0F);
		if (ModConfig.get().starterKit) giveKit(player);
	}

	private void moveToPad(ServerPlayer player, int index, int fighters) {
		Vec3 pad = game.arena().spawn(index, Math.max(1, fighters));
		if (!border().isInside(pad, data.borderTicks())) pad = game.arena().middle();
		Fx.teleport(player, game.arena().level(), pad, game.arena().facingCenter(pad), 0);
	}

	private static void giveKit(ServerPlayer player) {
		wear(player, EquipmentSlot.HEAD, Items.IRON_HELMET);
		wear(player, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE);
		wear(player, EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
		wear(player, EquipmentSlot.FEET, Items.IRON_BOOTS);

		for (ItemStack stack : List.of(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.BOW),
				new ItemStack(Items.ARROW, 16), new ItemStack(Items.COOKED_BEEF, 16), new ItemStack(Items.GOLDEN_APPLE, 2))) {
			player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		}
	}

	/** Never replaces armor from the lucky spins. */
	private static void wear(ServerPlayer player, EquipmentSlot slot, Item item) {
		if (player.getItemBySlot(slot).isEmpty()) player.setItemSlot(slot, new ItemStack(item));
	}

	/** Made on first use, because after a restart the arena is loaded later than this class. */
	private ArenaBorder border() {
		if (border == null) border = new ArenaBorder(game.arena());
		return border;
	}

	private void announceFight() {
		Fx.titleAll(server, Text.of(ChatFormatting.RED, "match.fight"), Text.of(ChatFormatting.GOLD, "match.last_one"), 30);
		Fx.soundAll(server, "entity.ender_dragon.growl", 1.2F);
	}

	// ---------------------------------------------------------------- running

	public void tick() {
		// With nobody online the match waits, which also covers the moments after a restart.
		if (server.getPlayerList().getPlayers().isEmpty()) return;
		if (++ticks % CHECK_INTERVAL == 0) keepEveryoneInPlace();

		border().show(server.getPlayerList().getPlayers(), data.borderTicks());

		if (data.phase() == Phase.VICTORY) {
			tickVictory();
			return;
		}

		if (graceTicks > 0) {
			if (graceTicks % 20 == 0) {
				Fx.actionBarAll(server, Text.of(ChatFormatting.YELLOW, "match.grace", graceTicks / 20));
				Fx.soundAll(server, "block.note_block.hat", 1);
			}

			if (--graceTicks == 0) announceFight();
		} else {
			tickBorder();
		}

		dropMissingFighters();
		boolean solo = data.startingFighters() == 1 && data.alive().size() == 1;
		if (solo && data.borderTicks() > ModConfig.get().borderDelaySeconds * 20) soloTicks--;
		if (solo ? soloTicks <= 0 : data.alive().size() <= 1) finish();
	}

	private void tickBorder() {
		boolean wasMoving = data.borderTicks() > 0 && border().isMoving(data.borderTicks());
		int time = data.countBorderTick();

		if (!wasMoving && border().isMoving(time)) {
			Fx.titleAll(server, Text.of(ChatFormatting.RED, "border.title"), Text.of(ChatFormatting.GOLD, "border.subtitle"), 40);
			Fx.chatAll(server, Text.of(ChatFormatting.RED, "border.chat"));
			Fx.soundAll(server, "entity.wither.spawn", 1.4F);
		}

		if (time % 20 != 0) return;

		for (UUID id : data.alive()) {
			ServerPlayer fighter = server.getPlayerList().getPlayer(id);
			if (fighter != null) border().punish(fighter, time);
		}
	}

	/** Fighters stay in the arena, and everyone else watches as a spectator. Also catches late joiners and respawns. */
	private void keepEveryoneInPlace() {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive()) continue; // Still on the death screen.
			boolean inside = game.arena().contains(player.level(), player.position());

			if (data.isAlive(player.getUUID())) {
				if (!inside) moveToPad(player, data.alive().indexOf(player.getUUID()), data.alive().size());
				continue;
			}

			data.rememberReturn(player);
			if (!player.isSpectator()) player.setGameMode(GameType.SPECTATOR);
			if (!inside) Fx.teleport(player, game.arena().level(), game.arena().overview(), player.getYRot(), 60);
		}
	}

	private void dropMissingFighters() {
		for (UUID id : data.alive()) {
			if (server.getPlayerList().getPlayer(id) != null) {
				offlineTicks.remove(id);
			} else if (offlineTicks.merge(id, 1, Integer::sum) > ModConfig.get().disconnectSeconds * 20) {
				data.eliminate(id);
				Fx.chatAll(server, Text.of(ChatFormatting.GRAY, "match.gone", data.alive().size()));
			}
		}
	}

	public void onDeath(ServerPlayer player) {
		if (data.phase() != Phase.MATCH || !data.eliminate(player.getUUID())) return;
		Fx.chatAll(server, Text.of(ChatFormatting.RED, "match.eliminated", player.getDisplayName(), data.alive().size()));
		Fx.soundAll(server, "entity.lightning_bolt.thunder", 1);
	}

	/** True during the grace period and the celebration. */
	public boolean isSafe(ServerPlayer player) {
		boolean peaceful = data.phase() == Phase.VICTORY || data.phase() == Phase.MATCH && graceTicks > 0;
		return peaceful && data.isAlive(player.getUUID()) && game.arena().contains(player.level(), player.position());
	}

	// ---------------------------------------------------------------- end

	private void finish() {
		data.setPhase(Phase.VICTORY);
		victoryTicks = ModConfig.get().victorySeconds * 20;
		ServerPlayer winner = winner();

		// The last fighter can be offline, or the last two can fall together.
		Component title = winner == null
				? Text.of(ChatFormatting.GRAY, "match.draw")
				: Text.of(ChatFormatting.GOLD, "match.winner", winner.getDisplayName());
		Fx.titleAll(server, title, Text.of(ChatFormatting.YELLOW, "match.over"), 80);
		Fx.chatAll(server, title);
		Fx.soundAll(server, "ui.toast.challenge_complete", 1);
	}

	private ServerPlayer winner() {
		List<UUID> alive = data.alive();
		return alive.isEmpty() ? null : server.getPlayerList().getPlayer(alive.getFirst());
	}

	private void tickVictory() {
		ServerPlayer winner = winner();

		if (victoryTicks % 10 == 0) {
			Vec3 center = winner == null ? game.arena().overview() : winner.position().add(0, 2, 0);
			RandomSource random = game.arena().level().getRandom();
			Fx.firework(winner == null ? game.arena().level() : winner.level(),
					center.add(random.nextDouble() * 6 - 3, 0, random.nextDouble() * 6 - 3));
		}

		if (--victoryTicks > 0) return;
		data.setPhase(Phase.FINISHED);
		close();
		Fx.chatAll(server, Text.of(ChatFormatting.AQUA, "match.reset_hint"));
	}

	/** Puts the rules back and sends everyone home. Players who are away come home when they return. */
	public void close() {
		data.clearFighters();
		border = null;

		if (data.shouldRestorePvpOff()) {
			rules().set(GameRules.PVP, false, server);
			data.setRestorePvpOff(false);
		}

		sendHome();
		server.getPlayerList().getPlayers().forEach(ArenaBorder::hide);
	}

	/** Call only while no match is running. */
	public void sendHome() {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive() || !data.hasReturn(player.getUUID())) continue;
			ReturnPoint home = data.takeReturn(player.getUUID());
			ServerLevel level = server.getLevel(home.pos().dimension());

			player.setGameMode(home.gameType());

			if (level != null && game.hasFloor(level, home.pos().pos())) {
				Fx.teleport(player, level, Vec3.atBottomCenterOf(home.pos().pos()), home.yaw(), home.pitch());
			} else if (game.cube() != null) {
				Fx.teleport(player, game.cube().level(), game.cube().platformSpot(), 180, 0);
			}

			player.setHealth(player.getMaxHealth());
			player.clearFire();
		}
	}

	private GameRules rules() {
		return game.arena().level().getGameRules();
	}
}
