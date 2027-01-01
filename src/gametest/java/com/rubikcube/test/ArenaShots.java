package com.rubikcube.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

import com.rubikcube.config.ModConfig;
import com.rubikcube.game.*;

@SuppressWarnings("UnstableApiUsage")
public class ArenaShots implements FabricClientGameTest {
	private static void shot(ClientGameTestContext context, TestSingleplayerContext world, String name) {
		context.waitTicks(260);
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
		System.out.println("RCTEST SHOT " + name);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		context.runOnClient(mc -> mc.options.renderDistance().set(12));
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			ModConfig c = ModConfig.get();
			c.countdownSeconds = 125; c.soloSeconds = 600; c.borderDelaySeconds = 5; c.borderClosingSeconds = 60; c.graceSeconds = 1;
			server.runCommand("time set 1000");
			server.runCommand("rubikcube spawn");
			server.runCommand("gamemode spectator @a");
			server.runCommand("tp @a 13 104 12 facing 0 106 -13");
			shot(context, world, "cube");
			server.runCommand("rubikcube deathmatch");
			context.waitTicks(200);
			server.runCommand("tp @a 1062 238 1072 facing 998 202 998");
			shot(context, world, "outside");
			server.runCommand("tp @a 979.5 202 990.5 facing 1002 207 1001");
			shot(context, world, "inside");
			server.runCommand("tp @a 1000.5 212.5 971 facing 1000.5 200 1002");
			shot(context, world, "overview");
			server.runCommand("tp @a 1009 208.5 991 facing 994 200 1006");
			shot(context, world, "center");
			server.runCommand("time set 13200");
			server.runCommand("tp @a 1055 232 955 facing 1002 206 999");
			shot(context, world, "night");
			context.waitTicks(600);
			server.waitFor(s -> CubeGame.get().data().phase() == Phase.MATCH, 2000);
			server.runCommand("time set 1000"); context.waitTicks(560);
			server.runCommand("tp @a 1000.5 202 997.5 facing 1020 205 1003");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("border").disableCounterPrefix());
		}
	}
}
