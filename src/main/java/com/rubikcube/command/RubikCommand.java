package com.rubikcube.command;

import java.util.Locale;
import java.util.function.Function;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import com.rubikcube.config.ModConfig;
import com.rubikcube.game.CubeGame;
import com.rubikcube.util.Text;

/** {@code /rubikcube ...}. Everyone may use status; the rest needs operator rights or cheats. */
public final class RubikCommand {
	private RubikCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("rubikcube")
				.then(admin("spawn")
						.executes(context -> run(context.getSource(), "spawned", game -> game.spawn(game.defaultOrigin())))
						.then(Commands.literal("here").executes(context -> spawnHere(context.getSource()))))
				.then(admin("spin").executes(context -> run(context.getSource(), "spinning", game -> game.spin(true))))
				.then(admin("solve").executes(context -> run(context.getSource(), "solved", CubeGame::solve)))
				.then(admin("deathmatch").executes(context -> run(context.getSource(), "deathmatch", CubeGame::startDeathmatch)))
				.then(admin("reset").executes(context -> run(context.getSource(), "reset", CubeGame::reset)))
				.then(admin("remove").executes(context -> run(context.getSource(), "removed", CubeGame::remove)))
				.then(admin("reload").executes(context -> run(context.getSource(), "reloaded",
						game -> ModConfig.load() ? null : Text.of("command.bad_config"))))
				.then(Commands.literal("status").executes(context -> status(context.getSource()))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
		return Commands.literal(name).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
	}

	/** {@code action} returns what went wrong, or null if it worked. */
	private static int run(CommandSourceStack source, String success, Function<CubeGame, Component> action) {
		CubeGame game = CubeGame.get();
		if (game == null) return 0;
		Component problem = action.apply(game);

		if (problem != null) {
			source.sendFailure(problem);
			return 0;
		}

		source.sendSuccess(() -> Text.of("command." + success), true);
		return 1;
	}

	/** The block under the player's feet becomes the pedestal. */
	private static int spawnHere(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		GlobalPos origin = GlobalPos.of(player.level().dimension(), player.blockPosition().below());
		return run(source, "spawned", game -> game.spawn(origin));
	}

	private static int status(CommandSourceStack source) {
		CubeGame game = CubeGame.get();
		if (game == null) return 0;
		String phase = game.data().phase().name().toLowerCase(Locale.ROOT);
		source.sendSuccess(() -> Text.of("command.status", Text.of("phase." + phase), game.data().spins(),
				game.data().stepsLeft(), game.data().alive().size()), false);
		int minutes = game.minutesLeft();
		if (minutes >= 0) source.sendSuccess(() -> Text.of("time.left", minutes), false);
		return 1;
	}
}
