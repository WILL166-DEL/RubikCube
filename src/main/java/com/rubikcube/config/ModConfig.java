package com.rubikcube.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import net.fabricmc.loader.api.FabricLoader;

import com.rubikcube.RubikCubeMod;

/** Settings read from config/rubikcube.json. Chances run from 0.0 to 1.0. */
public final class ModConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static ModConfig instance = new ModConfig();

	// ---- where things are built
	/** The One Block's position. The button pedestal takes its place. */
	public int originX = 0;
	public int originY = 100;
	public int originZ = 0;
	/** Build the cube by itself when a world starts without one. */
	public boolean autoSpawn = false;
	/** Blocks along one side of a sticker, 1 to 5. The whole cube is this times 3, plus 4. */
	public int stickerSize = 3;
	/** Empty blocks between the button and the front of the cube. */
	public int cubeDistance = 6;

	// ---- spinning
	public double spinSeconds = 4;
	public double cooldownSeconds = 2;
	/** True: solved after exactly spinsToSolve spins. False: each spin has progressChance to complete one of chanceSteps steps. */
	public boolean guaranteedSolve = true;
	public int spinsToSolve = 12;
	public double progressChance = 0.2;
	public int chanceSteps = 3;
	/** Random turns used to scramble the cube. */
	public int scrambleMoves = 24;

	// ---- outcomes
	public double luckyChance = 0.5;
	public int lootRolls = 3;
	public int mobsPerPlayer = 3;
	/** Most event mobs alive at once, to protect the server's tick rate. */
	public int maxChaosMobs = 40;
	public double trapChance = 0.6;
	public double witherChance = 0.05;
	/** False keeps event TNT, creepers and withers from blowing holes in a skyblock island. They still hurt. */
	public boolean chaosBreaksBlocks = false;

	// ---- deathmatch
	/** The deathmatch starts after this many minutes of play, even if the cube is not solved. 0 turns the timer off. */
	public double deathmatchMinutes = 30;
	public int countdownSeconds = 10;
	public int arenaX = 1000;
	public int arenaY = 200;
	public int arenaZ = 1000;
	/** Half the width of the fighting floor, 24 to 40. Walls, stands and towers add 17 blocks on each side. */
	public int arenaRadius = 30;
	/** Hand everyone a basic kit on top of what they carry. */
	public boolean starterKit = false;
	/** Nobody can be hurt for this long after the teleport. */
	public int graceSeconds = 5;
	/** A fighter who leaves the server has this long to come back. */
	public int disconnectSeconds = 60;
	/** Time between the start of the fight and the border starting to move. */
	public int borderDelaySeconds = 15;
	/** Time the border takes to close. */
	public int borderClosingSeconds = 180;
	/** Distance from the middle at which the border stops. */
	public double borderEndRadius = 1.5;
	/** Damage per second outside the border. 2 is one heart. */
	public double borderDamage = 4;
	/** With one player online, the match ends by itself this long after the border starts to move. */
	public int soloSeconds = 60;
	public int victorySeconds = 12;

	public static ModConfig get() {
		return instance;
	}

	/** @return false if the file has an error, in which case the old settings stay active */
	public static boolean load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("rubikcube.json");

		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file)) {
				ModConfig loaded = GSON.fromJson(reader, ModConfig.class);
				if (loaded == null) return false;
				loaded.sanitize();
				instance = loaded;
				return true;
			} catch (IOException | JsonParseException e) {
				RubikCubeMod.LOGGER.error("Could not read {}, keeping the current settings", file, e);
				return false;
			}
		}

		try {
			Files.createDirectories(file.getParent());

			try (Writer writer = Files.newBufferedWriter(file)) {
				GSON.toJson(instance, writer);
			}
		} catch (IOException e) {
			RubikCubeMod.LOGGER.error("Could not write {}", file, e);
		}

		return true;
	}

	private void sanitize() {
		stickerSize = Math.clamp(stickerSize, 1, 5);
		cubeDistance = Math.clamp(cubeDistance, 4, 32);
		spinSeconds = Math.clamp(spinSeconds, 1, 10);
		cooldownSeconds = Math.clamp(cooldownSeconds, 0, 3600);
		scrambleMoves = Math.clamp(scrambleMoves, 10, 60);
		spinsToSolve = Math.clamp(spinsToSolve, 1, scrambleMoves);
		chanceSteps = Math.clamp(chanceSteps, 1, scrambleMoves);
		progressChance = Math.clamp(progressChance, 0.01, 1);
		luckyChance = Math.clamp(luckyChance, 0, 1);
		lootRolls = Math.clamp(lootRolls, 1, 10);
		mobsPerPlayer = Math.clamp(mobsPerPlayer, 1, 10);
		maxChaosMobs = Math.clamp(maxChaosMobs, 1, 200);
		trapChance = Math.clamp(trapChance, 0, 1);
		witherChance = Math.clamp(witherChance, 0, 1);
		deathmatchMinutes = Math.clamp(deathmatchMinutes, 0, 1440);
		borderDelaySeconds = Math.clamp(borderDelaySeconds, 0, 600);
		borderClosingSeconds = Math.clamp(borderClosingSeconds, 10, 3600);
		borderEndRadius = Math.clamp(borderEndRadius, 0.5, 15);
		borderDamage = Math.clamp(borderDamage, 0, 100);
		countdownSeconds = Math.clamp(countdownSeconds, 5, 60);
		arenaRadius = Math.clamp(arenaRadius, 24, 40);
		graceSeconds = Math.clamp(graceSeconds, 0, 60);
		disconnectSeconds = Math.clamp(disconnectSeconds, 0, 600);
		soloSeconds = Math.clamp(soloSeconds, 1, 600);
		victorySeconds = Math.clamp(victorySeconds, 1, 60);
	}
}
