package com.rubikcube.game;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import com.rubikcube.RubikCubeMod;
import com.rubikcube.config.ModConfig;
import com.rubikcube.cube.CubeState;

/** Everything that must survive a restart. Mojang's SavedData is what Yarn used to call PersistentState. */
public final class RubikData extends SavedData {
	private static final Codec<RubikData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Phase.CODEC.optionalFieldOf("phase", Phase.NONE).forGetter(d -> d.phase),
			GlobalPos.CODEC.optionalFieldOf("origin").forGetter(d -> Optional.ofNullable(d.origin)),
			Codec.INT.optionalFieldOf("sticker_size", 3).forGetter(d -> d.stickerSize),
			Codec.INT.optionalFieldOf("cube_distance", 6).forGetter(d -> d.cubeDistance),
			Codec.STRING.optionalFieldOf("cube", "").forGetter(d -> d.cube.encode()),
			Codec.INT.listOf().optionalFieldOf("solution", List.of()).forGetter(d -> d.solution),
			Codec.INT.optionalFieldOf("steps_left", 0).forGetter(d -> d.stepsLeft),
			Codec.INT.optionalFieldOf("spins", 0).forGetter(d -> d.spins),
			Codec.BOOL.optionalFieldOf("arena_built", false).forGetter(d -> d.arenaBuilt),
			Codec.BOOL.optionalFieldOf("restore_pvp_off", false).forGetter(d -> d.restorePvpOff),
			Codec.INT.optionalFieldOf("starting_fighters", 0).forGetter(d -> d.startingFighters),
			UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("alive", List.of()).forGetter(d -> List.copyOf(d.alive)),
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, ReturnPoint.CODEC)
					.optionalFieldOf("returns", Map.of()).forGetter(d -> d.returns),
			Codec.INT.optionalFieldOf("play_ticks", 0).forGetter(d -> d.playTicks),
			Codec.INT.optionalFieldOf("border_ticks", 0).forGetter(d -> d.borderTicks)
	).apply(instance, RubikData::new));

	private static final SavedDataType<RubikData> TYPE = new SavedDataType<>(
			RubikCubeMod.id("cube"), RubikData::new, CODEC, null);

	private Phase phase = Phase.NONE;
	private GlobalPos origin;
	private int stickerSize = 3;
	private int cubeDistance = 6;
	private CubeState cube = CubeState.solved();
	private List<Integer> solution = List.of();
	private int stepsLeft;
	private int spins;
	private boolean arenaBuilt;
	private boolean restorePvpOff;
	private int startingFighters;
	private int playTicks;
	private int borderTicks;
	private final Set<UUID> alive = new LinkedHashSet<>();
	private final Map<UUID, ReturnPoint> returns = new HashMap<>();

	public RubikData() {
	}

	private RubikData(Phase phase, Optional<GlobalPos> origin, int stickerSize, int cubeDistance, String cube,
			List<Integer> solution, int stepsLeft, int spins, boolean arenaBuilt, boolean restorePvpOff,
			int startingFighters, List<UUID> alive, Map<UUID, ReturnPoint> returns, int playTicks,
			int borderTicks) {
		this.origin = origin.orElse(null);
		this.phase = this.origin == null ? Phase.NONE : phase;
		this.stickerSize = Math.clamp(stickerSize, 1, 5);
		this.cubeDistance = cubeDistance;
		this.cube = CubeState.decode(cube);
		this.solution = List.copyOf(solution);
		this.stepsLeft = stepsLeft;
		this.spins = spins;
		this.arenaBuilt = arenaBuilt;
		this.restorePvpOff = restorePvpOff;
		this.startingFighters = startingFighters;
		this.alive.addAll(alive);
		this.returns.putAll(returns);
		this.playTicks = playTicks;
		this.borderTicks = borderTicks;
	}

	public static RubikData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	// ---------------------------------------------------------------- cube

	public void place(GlobalPos origin) {
		this.origin = origin;
		stickerSize = ModConfig.get().stickerSize;
		cubeDistance = ModConfig.get().cubeDistance;
		setDirty();
	}

	/** Starts a new round with a freshly scrambled cube. */
	public void scramble(RandomGenerator random) {
		ModConfig config = ModConfig.get();
		List<Integer> moves = CubeState.scramble(random, config.scrambleMoves);
		cube = CubeState.solved();
		moves.forEach(cube::apply);
		solution = List.copyOf(CubeState.invert(moves));
		stepsLeft = config.guaranteedSolve ? config.spinsToSolve : config.chanceSteps;
		spins = 0;
		playTicks = 0;
		phase = Phase.READY;
		setDirty();
	}

	/** The real moves that this step plays, sharing the solution out evenly over the steps left. */
	public List<Integer> nextMoves() {
		if (stepsLeft <= 1) return solution;
		return solution.subList(0, Math.ceilDiv(solution.size(), stepsLeft));
	}

	/** Records a finished spin. {@code played} is what {@link #nextMoves()} returned, or empty for no progress. */
	public void finishSpin(List<Integer> played) {
		spins++;

		if (!played.isEmpty()) {
			played.forEach(cube::apply);
			solution = List.copyOf(solution.subList(played.size(), solution.size()));
			stepsLeft--;
		}

		setDirty();
	}

	public void solveNow() {
		cube = CubeState.solved();
		solution = List.of();
		stepsLeft = 0;
		setDirty();
	}

	/** Counts one tick of play in this round and returns the total. */
	public int countPlayTick() {
		setDirty();
		return ++playTicks;
	}

	// ---------------------------------------------------------------- match

	/** Counts one tick of fighting and returns the total. The border's place depends on it. */
	public int countBorderTick() {
		setDirty();
		return ++borderTicks;
	}

	public void setPhase(Phase phase) {
		this.phase = phase;
		setDirty();
	}

	public void setArenaBuilt(boolean built) {
		arenaBuilt = built;
		setDirty();
	}

	public void setRestorePvpOff(boolean restore) {
		restorePvpOff = restore;
		setDirty();
	}

	public void startMatch(List<UUID> fighters) {
		alive.clear();
		alive.addAll(fighters);
		startingFighters = fighters.size();
		borderTicks = 0;
		phase = Phase.MATCH;
		setDirty();
	}

	/** @return true if the player was still in the match */
	public boolean eliminate(UUID id) {
		boolean removed = alive.remove(id);
		if (removed) setDirty();
		return removed;
	}

	public void clearFighters() {
		alive.clear();
		setDirty();
	}

	/** Keeps the first saved place, so being moved twice still ends at home. */
	public void rememberReturn(ServerPlayer player) {
		returns.computeIfAbsent(player.getUUID(), id -> ReturnPoint.of(player));
		setDirty();
	}

	public ReturnPoint takeReturn(UUID id) {
		ReturnPoint point = returns.remove(id);
		if (point != null) setDirty();
		return point;
	}

	// ---------------------------------------------------------------- getters

	public Phase phase() {
		return phase;
	}

	public GlobalPos origin() {
		return origin;
	}

	public int stickerSize() {
		return stickerSize;
	}

	public int cubeDistance() {
		return cubeDistance;
	}

	public CubeState cube() {
		return cube;
	}

	public int stepsLeft() {
		return stepsLeft;
	}

	public int spins() {
		return spins;
	}

	public int playTicks() {
		return playTicks;
	}

	public int borderTicks() {
		return borderTicks;
	}

	public boolean isArenaBuilt() {
		return arenaBuilt;
	}

	public boolean shouldRestorePvpOff() {
		return restorePvpOff;
	}

	public int startingFighters() {
		return startingFighters;
	}

	public boolean isAlive(UUID id) {
		return alive.contains(id);
	}

	public List<UUID> alive() {
		return new ArrayList<>(alive);
	}

	public boolean hasReturn(UUID id) {
		return returns.containsKey(id);
	}
}
