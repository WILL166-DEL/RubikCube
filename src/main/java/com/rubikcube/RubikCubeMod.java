package com.rubikcube;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.Identifier;

import com.rubikcube.command.RubikCommand;
import com.rubikcube.config.ModConfig;
import com.rubikcube.event.GameEvents;
import com.rubikcube.game.CubeGame;

/** Entry point. All logic runs on the server and only vanilla blocks are used, so unmodded clients can join. */
public final class RubikCubeMod implements ModInitializer {
	public static final String MOD_ID = "rubikcube";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModConfig.load();
		GameEvents.register();

		CommandRegistrationCallback.EVENT.register(
				(dispatcher, buildContext, selection) -> RubikCommand.register(dispatcher));

		ServerLifecycleEvents.SERVER_STARTED.register(CubeGame::start);
		// Runs before the world is saved, so no temporary trap is ever written to disk.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CubeGame.stop());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			CubeGame game = CubeGame.get();
			if (game != null) game.tick();
		});
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
