package com.rubikcube.game;

import java.util.List;
import java.util.Random;
import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.rubikcube.RubikCubeMod;
import com.rubikcube.arena.ArenaBuilder;
import com.rubikcube.arena.Deathmatch;
import com.rubikcube.config.ModConfig;
import com.rubikcube.cube.CubeBlocks;
import com.rubikcube.cube.CubeState;
import com.rubikcube.util.Fx;
import com.rubikcube.util.Tasks;
import com.rubikcube.util.TempBlocks;
import com.rubikcube.util.Text;

/** Runs the whole event for one server: spinning, outcomes, the countdown and the deathmatch. */
public final class CubeGame {
	private static final int REPAIR_INTERVAL = 20;
	/** A short pause on the final turn before the result is revealed. */
	private static final int REVEAL_TICKS = 12;

	/** Warnings at 15, 10, 5 and 1 minutes to go. */
	private static final Set<Integer> WARNING_TICKS = Set.of(18000, 12000, 6000, 1200);

	private static CubeGame current;

	private final MinecraftServer server;
	private final RubikData data;
	private final Random random = new Random();
	private final Tasks tasks = new Tasks();
	private final TempBlocks traps = new TempBlocks();
	private final UnluckyChaos chaos;
	private final Deathmatch match;

	private CubeBlocks cube;
	private ArenaBuilder arena;
	/** An old arena that is being taken down a little at a time. */
	private ArenaBuilder demolition;

	private SpinAnimation spin;
	private CubeState turning;
	/** The real moves of the running spin. Empty if it makes no progress. */
	private List<Integer> solving = List.of();
	private int revealTicks;
	private int cooldownTicks;
	private int countdownTicks;
	private int ticks;

	private CubeGame(MinecraftServer server) {
		this.server = server;
		data = RubikData.get(server);
		chaos = new UnluckyChaos(server, tasks, traps);
		match = new Deathmatch(this, server, data);
	}

	// ---------------------------------------------------------------- lifecycle

	public static CubeGame get() {
		return current;
	}

	public static void start(MinecraftServer server) {
		current = new CubeGame(server);
		current.load();
	}

	public static void stop() {
		if (current == null) return;
		if (current.demolition != null) current.demolition.finish();
		current.traps.restoreAll();
		current.chaos.clear();
		current = null;
	}

	private void load() {
		if (data.phase() == Phase.NONE) {
			if (ModConfig.get().autoSpawn && spawn(defaultOrigin()) != null) {
				RubikCubeMod.LOGGER.warn("Could not build the cube: originY does not leave enough room");
			}

			return;
		}

		ServerLevel level = server.getLevel(data.origin().dimension());

		if (level == null) {
			RubikCubeMod.LOGGER.warn("The cube's dimension {} no longer exists", data.origin().dimension());
			data.setPhase(Phase.NONE);
			return;
		}

		cube = new CubeBlocks(level, data);
		arena = new ArenaBuilder(level, data.isArenaBuilt());
		if (data.phase() == Phase.COUNTDOWN) beginCountdown();
	}

	public GlobalPos defaultOrigin() {
		ModConfig config = ModConfig.get();
		return GlobalPos.of(Level.OVERWORLD, new BlockPos(config.originX, config.originY, config.originZ));
	}

	public void tick() {
		ticks++;
		tasks.tick();
		traps.tick();
		chaos.tick();

		if (demolition != null) {
			demolition.tick();
			if (!demolition.isWorking()) demolition = null;
		}

		if (cube == null) return;
		if (cooldownTicks > 0) cooldownTicks--;

		switch (data.phase()) {
			case READY -> {
				tickSpin();
				if (data.phase() == Phase.READY) tickPlayTime();
			}
			case COUNTDOWN -> tickCountdown();
			case MATCH, VICTORY -> match.tick();
			default -> {
			}
		}

		if (ticks % REPAIR_INTERVAL == 0) {
			cube.repair();
			if (!data.phase().isMatchRunning()) match.sendHome();
		}
	}

	// ---------------------------------------------------------------- commands. Each returns a problem, or null

	/** Builds a scrambled cube, moving it if one already exists. */
	public Component spawn(GlobalPos origin) {
		ServerLevel level = server.getLevel(origin.dimension());

		if (level == null || !CubeBlocks.fits(level, origin.pos(), ModConfig.get().stickerSize)) {
			return Text.of("command.no_room");
		}

		if (cube != null) remove();
		data.place(origin);
		data.scramble(random);
		arena = new ArenaBuilder(level, false);
		cube = new CubeBlocks(level, data);
		cube.build();
		return null;
	}

	public Component remove() {
		if (cube == null) return Text.of("command.no_cube");
		stopRound();
		data.setPhase(Phase.NONE);
		match.close();

		if (arena.isStanding()) {
			if (demolition != null) demolition.finish();
			demolition = arena;
			demolition.startClearing();
		}

		data.setArenaBuilt(false);
		cube.remove();
		cube = null;
		arena = null;
		return null;
	}

	/** Starts over with a fresh scramble. Ends a running match and sends everyone home. */
	public Component reset() {
		if (cube == null) return Text.of("command.no_cube");
		stopRound();
		data.scramble(random);
		match.close();
		cube.show(data.cube());
		cube.setPressed(false);
		Fx.chatAll(server, Text.of(ChatFormatting.AQUA, "reset"));
		Fx.sound(cube.level(), cube.center(), "block.beacon.activate", 3, 1);
		return null;
	}

	/** Solves the cube at once, which leads straight to the deathmatch. */
	public Component solve() {
		if (cube == null) return Text.of("command.no_cube");
		if (data.phase() != Phase.READY) return Text.of("command.already_solved");
		stopRound();
		data.solveNow();
		cube.show(data.cube());
		complete();
		return null;
	}

	private void stopRound() {
		spin = null;
		turning = null;
		solving = List.of();
		revealTicks = 0;
		cooldownTicks = 0;
		tasks.clear();
		traps.restoreAll();
		chaos.clear();
	}

	// ---------------------------------------------------------------- spinning

	public Component spin(boolean ignoreCooldown) {
		if (cube == null) return Text.of("command.no_cube");
		if (data.phase() == Phase.FINISHED) return Text.of(ChatFormatting.AQUA, "spin.finished");
		if (data.phase() != Phase.READY) return Text.of(ChatFormatting.RED, "spin.match");
		if (turning != null) return Text.of(ChatFormatting.YELLOW, "spin.busy");
		if (cooldownTicks > 0 && !ignoreCooldown) {
			return Text.of(ChatFormatting.YELLOW, "spin.cooldown", cooldownTicks / 20 + 1);
		}

		ModConfig config = ModConfig.get();
		boolean progress = config.guaranteedSolve || random.nextDouble() < config.progressChance;
		solving = progress ? data.nextMoves() : List.of();
		spin = new SpinAnimation(random, solving, (int) Math.round(config.spinSeconds * 20));
		turning = data.cube().copy();
		cube.setPressed(true);
		Fx.sound(cube.level(), Vec3.atCenterOf(cube.pedestal()), "block.stone_button.click_on", 1, 0.6F);
		return null;
	}

	private void tickSpin() {
		if (turning == null) return;

		if (spin == null) {
			if (--revealTicks <= 0) finishSpin();
			return;
		}

		List<Integer> moves = spin.tick();
		if (moves.isEmpty()) return;
		moves.forEach(turning::apply);
		cube.show(turning);

		// Clicks that drop in pitch as the cube slows down.
		float pitch = 1.8F - spin.progress();
		Fx.sound(cube.level(), cube.center(), "block.piston.extend", 2, pitch);
		Fx.sound(cube.level(), Vec3.atCenterOf(cube.pedestal()), "block.note_block.hat", 1.5F, pitch);

		if (spin.isFinished()) {
			spin = null;
			revealTicks = REVEAL_TICKS;
			Fx.sound(cube.level(), cube.center(), "block.anvil.land", 1.5F, 0.7F);
		}
	}

	private void finishSpin() {
		data.finishSpin(solving);
		turning = null;
		solving = List.of();
		cooldownTicks = (int) Math.round(ModConfig.get().cooldownSeconds * 20);
		cube.show(data.cube());

		if (data.cube().isSolved()) {
			complete();
			return;
		}

		cube.setPressed(false);
		if (random.nextDouble() < ModConfig.get().luckyChance) lucky();
		else unlucky();
		Fx.chatAll(server, Text.of(ChatFormatting.GRAY, "spin.progress", data.stepsLeft()));
	}

	private void lucky() {
		Component title = Text.of(ChatFormatting.GREEN, "lucky.title");
		Fx.titleAll(server, title, Text.of(ChatFormatting.WHITE, "lucky.subtitle"), 40);
		Fx.chatAll(server, Text.of(ChatFormatting.GREEN, "lucky.chat"));
		Fx.soundAll(server, "ui.toast.challenge_complete", 1);
		Fx.soundAll(server, "entity.player.levelup", 1);

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			LuckyLoot.give(player);
			Fx.firework(player.level(), player.position().add(0, 2, 0));
		}

		fireworksAroundCube(8, 5);
	}

	private void unlucky() {
		Component disaster = chaos.unleash(cube.level().getRandom());
		Fx.titleAll(server, Text.of(ChatFormatting.DARK_RED, "unlucky.title"), disaster.copy().withStyle(ChatFormatting.RED), 40);
		Fx.chatAll(server, Text.of(ChatFormatting.RED, "unlucky.chat", disaster));
		Fx.soundAll(server, "entity.wither.spawn", 0.7F);
		Fx.soundAll(server, "entity.lightning_bolt.thunder", 0.8F);
	}

	private void fireworksAroundCube(int count, int interval) {
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 2 * i / Math.min(count, 12);

			tasks.later(1 + i * interval, () -> {
				double reach = cube.size() * 0.5 + 3;
				Fx.firework(cube.level(), cube.center().add(Math.cos(angle) * reach, 0, Math.sin(angle) * reach));
			});
		}
	}

	// ---------------------------------------------------------------- completion

	private void complete() {
		freeze(Text.of(ChatFormatting.GOLD, "complete.title"), Text.of(ChatFormatting.GOLD, "complete.chat"));
		fireworksAroundCube(36, 4);
	}

	/** Counts the time that somebody is online and starts the deathmatch when it runs out. */
	private void tickPlayTime() {
		int limit = (int) Math.round(ModConfig.get().deathmatchMinutes * 1200);
		if (limit == 0 || server.getPlayerList().getPlayers().isEmpty()) return;
		int left = limit - data.countPlayTick();

		if (left <= 0) {
			startDeathmatch();
		} else if (WARNING_TICKS.contains(left)) {
			Fx.chatAll(server, Text.of(ChatFormatting.YELLOW, "time.left", left / 1200));
			Fx.soundAll(server, "block.note_block.pling", 0.8F);
		}
	}

	/** Goes to the deathmatch with the cube as it is. */
	public Component startDeathmatch() {
		if (cube == null) return Text.of("command.no_cube");
		if (data.phase() != Phase.READY) return Text.of("command.already_solved");
		stopRound();
		cube.show(data.cube());
		freeze(Text.of(ChatFormatting.GOLD, "time.title"), Text.of(ChatFormatting.GOLD, "time.chat"));
		return null;
	}

	private void freeze(Component title, Component message) {
		data.setPhase(Phase.COUNTDOWN);
		chaos.clear(); // The deathmatch is between players only.
		traps.restoreAll();
		cube.setPressed(true);

		Fx.titleAll(server, title, Text.of(ChatFormatting.RED, "complete.subtitle"), 80);
		Fx.chatAll(server, message);
		Fx.soundAll(server, "entity.ender_dragon.growl", 1);
		Fx.soundAll(server, "block.beacon.activate", 1);
		beginCountdown();
	}

	private void beginCountdown() {
		// An arena cannot go up while an old one is still coming down.
		if (demolition != null) demolition.finish();
		demolition = null;
		countdownTicks = ModConfig.get().countdownSeconds * 20;
		arena = new ArenaBuilder(cube.level(), true);
		arena.startBuilding();
		data.setArenaBuilt(true);
	}

	private void tickCountdown() {
		arena.tick();
		if (server.getPlayerList().getPlayers().isEmpty()) return; // Waits until someone is there to fight.

		if (countdownTicks > 0) {
			if (countdownTicks % 20 == 0) {
				int seconds = countdownTicks / 20;
				Fx.actionBarAll(server, Text.of(ChatFormatting.RED, "countdown", seconds));
				Fx.soundAll(server, "block.note_block.pling", seconds <= 3 ? 1.6F : 1);
				if (seconds <= 3) Fx.chatAll(server, Text.of(ChatFormatting.RED, "countdown", seconds));
			}

			countdownTicks--;
		} else if (arena.isWorking()) {
			if (ticks % 20 == 0) Fx.actionBarAll(server, Text.of(ChatFormatting.YELLOW, "arena.building"));
		} else {
			match.start();
		}
	}

	// ---------------------------------------------------------------- shared

	/** Whole minutes until the timed deathmatch, rounded up, or -1 if the timer is off or not running. */
	public int minutesLeft() {
		double limit = ModConfig.get().deathmatchMinutes * 1200;
		if (limit == 0 || data.phase() != Phase.READY) return -1;
		return (int) Math.ceil(Math.max(0, limit - data.playTicks()) / 1200);
	}

	/** True if there is something to stand on within three blocks below, so nobody is sent back into the void. */
	public boolean hasFloor(ServerLevel level, BlockPos pos) {
		for (int dy = 0; dy <= 3; dy++) {
			BlockPos below = pos.below(dy);
			if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) return true;
		}

		return false;
	}

	/** Null while no cube has been built. */
	public CubeBlocks cube() {
		return cube;
	}

	public ArenaBuilder arena() {
		return arena;
	}

	public Deathmatch match() {
		return match;
	}

	public RubikData data() {
		return data;
	}
}
