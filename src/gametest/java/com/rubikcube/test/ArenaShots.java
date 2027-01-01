package com.rubikcube.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

import com.rubikcube.config.ModConfig;
import com.rubikcube.game.*;

@SuppressWarnings("UnstableApiUsage")
public class ArenaShots implements FabricClientGameTest {
	private static void shot(ClientGameTestContext context, TestSingleplayerContext world, String name) {
		context.waitTicks(60);
		try { world.getConnection().waitForChunksRender(); } catch (Throwable e) { System.out.println("RCTEST SHOT chunks " + e); }
		context.waitTicks(20);
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
		System.out.println("RCTEST SHOT " + name);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.runOnClient(mc -> mc.options.renderDistance().set(12));
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			ModConfig c = ModConfig.get();
			c.countdownSeconds = 60; c.soloSeconds = 600; c.borderDelaySeconds = 5; c.borderClosingSeconds = 60; c.graceSeconds = 1;
			server.runCommand("time set 1000");
			server.runCommand("rubikcube spawn");
			server.runCommand("gamemode spectator @a");
			server.runCommand("tp @a 13 104 12 facing 0 106 -13");
			shot(context, world, "cube");
			server.runCommand("rubikcube deathmatch");
			context.waitTicks(200);
			server.runCommand("tp @a 1062 238 1072 facing 998 202 998");
			shot(context, world, "outside");
			server.runCommand("time set 13500");
			server.runCommand("tp @a 979.5 202 990.5 facing 1002 207 1001");
			shot(context, world, "inside");
			server.runCommand("tp @a 1000.5 212.5 971 facing 1000.5 200 1002");
			shot(context, world, "overview");
			context.waitTicks(1000);
			server.waitFor(s -> CubeGame.get().data().phase() == Phase.MATCH, 2000);
			context.waitTicks(450);
			server.runCommand("tp @a 1000.5 203 988.5 facing 1018 203 990");
			context.waitTicks(20);
			context.takeScreenshot(TestScreenshotOptions.of("border").disableCounterPrefix().withSize(1280, 720));
		}
	}
}
