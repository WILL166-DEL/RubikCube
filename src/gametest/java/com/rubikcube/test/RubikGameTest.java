package com.rubikcube.test;

import java.lang.reflect.Method;
import java.util.*;
import java.util.function.BooleanSupplier;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.*;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.*;

import com.rubikcube.RubikCubeMod;
import com.rubikcube.config.ModConfig;
import com.rubikcube.game.*;

public class RubikGameTest {
	private final List<String> failures = new ArrayList<>();
	private GameTestHelper helper;
	private ServerLevel level;
	private MinecraftServer server;
	private final ServerPlayer[] p = new ServerPlayer[3];
	private BlockPos o;
	private int clock = 1;
	private int stacks;

	private void at(int delay, String name, Runnable action) {
		clock += delay;
		helper.runAfterDelay(clock, () -> {
			try { action.run(); } catch (Throwable e) { failures.add(name); RubikCubeMod.LOGGER.error("RCTEST FAIL {}", name, e); }
		});
	}

	private void check(int delay, String name, BooleanSupplier test) {
		at(delay, name, () -> {
			boolean ok = test.getAsBoolean();
			if (!ok) { failures.add(name); dump(name); }
			RubikCubeMod.LOGGER.info("RCTEST {} {}", ok ? "PASS" : "FAIL", name);
		});
	}

	private void cmd(String c) { server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c); }

	private ServerPlayer join(String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer q = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
		Connection c = new Connection(PacketFlow.SERVERBOUND) { @Override public boolean isMemoryConnection() { return true; } };
		new EmbeddedChannel(c);
		server.getPlayerList().placeNewPlayer(c, q, cookie);
		q.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
		return q;
	}

	private void dump(String when) {
		StringBuilder b = new StringBuilder("RCTEST STATE " + when + " " + phase() + " alive=" + CubeGame.get().data().alive().size());
		for (ServerPlayer q : p) b.append(" | ").append(q.getScoreboardName()).append(' ').append(q.gameMode.getGameModeForPlayer()).append(" alive=").append(q.isAlive()).append(" removed=").append(q.isRemoved()).append(" inList=").append(server.getPlayerList().getPlayers().contains(q)).append(" fighter=").append(CubeGame.get().data().isAlive(q.getUUID())).append(" pos=").append(q.position()).append(" hp=").append(q.getHealth());
		RubikCubeMod.LOGGER.info(b.toString());
	}

	private void respawn(int i) {
		var c = p[i].connection;
		c.handleClientCommand(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
		p[i] = c.player;
	}

	private void why(ServerPlayer q) {
		var k = q.level().damageSources().genericKill();
		RubikCubeMod.LOGGER.info("RCTEST STATE why {} loaded={} invulTo={} changing={} invul={} abil={} allow={}", q.getScoreboardName(), q.connection.hasClientLoaded(), q.isInvulnerableTo(q.level(), k), q.isChangingDimension(), q.isInvulnerable(), q.getAbilities().invulnerable, CubeGame.get().match().isSafe(q));
	}

	private void home() {
		for (int i = 0; i < 3; i++) { p[i].snapTo(new Vec3(o.getX() - 1.5 + i * 2, o.getY(), o.getZ() + 2.5)); p[i].setHealth(20); }
	}

	private void clean() { cmd("kill @e[type=!player]"); home(); }
	private boolean is(BlockPos pos, Block b) { return level.getBlockState(pos).is(b); }
	private BlockPos button() { return o.above(); }
	private Phase phase() { return CubeGame.get().data().phase(); }
	private <T extends Entity> List<T> near(Class<T> t) { return level.getEntitiesOfClass(t, new AABB(o).inflate(24)).stream().filter(Entity::isAlive).toList(); }

	private int count(Block b) {
		int n = 0;
		for (BlockPos q : BlockPos.betweenClosed(o.offset(-20, -4, -28), o.offset(20, 16, 14))) if (is(q, b)) n++;
		return n;
	}

	/** Calls the private wave or trap by name, so none is left to chance. */
	private void chaos(String method, String value) {
		try {
			var f = CubeGame.class.getDeclaredField("chaos"); f.setAccessible(true);
			Object target = f.get(CubeGame.get());
			for (Method m : target.getClass().getDeclaredMethods()) {
				if (!m.getName().equals(method)) continue;
				m.setAccessible(true);
				if (m.getParameterCount() == 1) { m.invoke(target, p[0]); return; }
				for (Object c : m.getParameterTypes()[1].getEnumConstants()) if (c.toString().equals(value)) { m.invoke(target, p[0], c); return; }
			}
			throw new IllegalStateException(method + value);
		} catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
	}

	private void press(ServerPlayer q) {
		q.gameMode.useItemOn(q, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(button()), Direction.UP, button(), false));
	}

	private void loaded() { for (ServerPlayer q : p) q.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket()); }
	private void hurt(ServerPlayer q, float amount) { q.hurtServer(q.level(), q.level().damageSources().generic(), amount); }

	@GameTest(maxTicks = 9000)
	public void everything(GameTestHelper context) {
		helper = context; level = context.getLevel(); server = level.getServer();
		o = context.absolutePos(new BlockPos(0, 40, 0));
		for (int i = 0; i < 3; i++) p[i] = join("tester" + i);

		at(1, "setup", () -> { loaded(); for (ServerPlayer q : p) q.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 99999, 4));
			cmd("difficulty normal"); cmd("gamerule pvp false");
			level.setBlock(o, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
			p[0].snapTo(new Vec3(o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5));
			cmd("execute as " + p[0].getUUID() + " at @s run rubikcube spawn here");
			cmd("rubikcube status");
			home();
		});
		check(2, "cube built", () -> is(o, Blocks.POLISHED_BLACKSTONE) && is(button(), Blocks.STONE_BUTTON) && count(Blocks.CONCRETE.white()) == 81 && count(Blocks.CONCRETE.green()) == 81 && phase() == Phase.READY);
		check(1, "button and cube cannot be broken", () -> {
			p[0].gameMode.destroyBlock(button()); p[0].gameMode.destroyBlock(o.offset(0, 5, -7));
			return is(button(), Blocks.STONE_BUTTON) && !level.getBlockState(o.offset(0, 5, -7)).isAir();
		});
		at(1, "real tnt", () -> { cmd("setblock " + (o.getX() + 5) + " " + (o.getY()) + " " + o.getZ() + " dirt"); cmd("summon tnt " + (o.getX() + 2) + " " + (o.getY() + 1) + " " + o.getZ() + " {fuse:2}"); });
		check(8, "explosion spares cube and platform, breaks the rest", () -> is(button(), Blocks.STONE_BUTTON) && is(o.offset(2, -1, 0), Blocks.SMOOTH_STONE) && is(o.offset(5, 0, 0), Blocks.AIR) && near(ItemEntity.class).stream().noneMatch(i -> i.getItem().is(Items.STONE_BUTTON)));

		at(1, "lucky", () -> { clean(); for (ServerPlayer q : p) q.removeAllEffects(); ModConfig.get().luckyChance = 1; press(p[0]); });
		check(5, "spinning locks the button", () -> level.getBlockState(button()).getValue(ButtonBlock.POWERED));
		check(100, "lucky loot reaches everyone", () -> { stacks = 0; for (ServerPlayer q : p) { int n = 0; for (int i = 0; i < 41; i++) if (!q.getInventory().getItem(i).isEmpty()) n++; if (n < 2) return false; stacks += n; } return CubeGame.get().data().spins() == 1; });
		check(1, "gear is enchanted", () -> { for (ServerPlayer q : p) for (int i = 0; i < 41; i++) if (q.getInventory().getItem(i).isEnchanted()) return true; return false; });
		check(60, "fireworks hurt nobody", () -> p[0].getHealth() == 20 && p[1].getHealth() == 20);
		at(1, "unlucky", () -> { clean(); for (ServerPlayer q : p) q.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 99999, 4)); ModConfig.get().luckyChance = 0; press(p[1]); });
		check(100, "unlucky spin runs", () ->  CubeGame.get().data().spins() == 2 && phase() == Phase.READY);

		at(200, "creepers", () -> { clean(); chaos("spawnWave", "CREEPERS"); });
		check(1, "charged creepers", () -> near(Creeper.class).size() == 3 && near(Creeper.class).stream().allMatch(c -> c.isPowered() && c.getHealth() == c.getMaxHealth()));
		at(1, "creeper blast", () -> near(Creeper.class).forEach(Creeper::ignite));
		check(50, "event blasts leave blocks alone", () -> count(Blocks.SMOOTH_STONE) == 49);
		at(1, "zombies", () -> { clean(); chaos("spawnWave", "ZOMBIES"); });
		check(1, "diamond zombies", () -> near(Mob.class).size() == 3 && near(Mob.class).get(0).getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE));
		at(1, "skeletons", () -> { clean(); chaos("spawnWave", "WITHER_SKELETONS"); });
		check(1, "wither skeletons", () -> near(Mob.class).size() == 3);
		at(1, "ravagers", () -> { clean(); chaos("spawnWave", "RAVAGERS"); });
		check(1, "ravager", () -> near(Mob.class).size() == 1);
		at(1, "wither", () -> { clean(); chaos("spawnWither", ""); });
		check(1, "wither boss", () -> near(net.minecraft.world.entity.boss.wither.WitherBoss.class).size() == 1);
		at(1, "tnt", () -> { clean(); chaos("spring", "TNT"); });
		check(2, "falling tnt", () -> near(PrimedTnt.class).size() == 4);
		check(100, "tnt leaves the platform", () -> count(Blocks.SMOOTH_STONE) == 49);
		at(1, "lightning", () -> { clean(); chaos("spring", "LIGHTNING"); });
		check(12, "lightning strikes", () -> !near(LightningBolt.class).isEmpty());
		check(60, "lightning starts no fire", () -> count(Blocks.FIRE) == 0);
		at(1, "anvils", () -> { clean(); chaos("spring", "ANVILS"); });
		check(12, "anvils fall", () -> !near(FallingBlockEntity.class).isEmpty());
		check(150, "anvils are cleared", () -> count(Blocks.ANVIL) == 0 && near(FallingBlockEntity.class).isEmpty());
		for (int k = 0; k < 4; k++) { at(1, "anvils", () -> { clean(); chaos("spring", "ANVILS"); }); check(150, "anvils are cleared again", () -> count(Blocks.ANVIL) + count(Blocks.CHIPPED_ANVIL) + count(Blocks.DAMAGED_ANVIL) == 0 && near(FallingBlockEntity.class).isEmpty() && near(ItemEntity.class).isEmpty()); }
		at(1, "lava", () -> { clean(); chaos("spring", "LAVA"); });
		check(3, "lava cage", () -> count(Blocks.LAVA) > 0 && count(Blocks.GLASS) > 20);
		check(50, "lava flows down inside", () -> count(Blocks.LAVA) >= 2 && count(Blocks.LAVA) <= 3);
		check(130, "lava cage is gone", () -> count(Blocks.LAVA) == 0 && count(Blocks.GLASS) == 0 && count(Blocks.SMOOTH_STONE) == 49);
		at(1, "webs", () -> { clean(); chaos("spring", "COBWEBS"); });
		check(3, "cobweb cage", () -> count(Blocks.COBWEB) > 15);
		check(170, "cobwebs are gone", () -> count(Blocks.COBWEB) == 0);

		at(1, "solve", () -> { clean(); for (ServerPlayer q : p) { q.removeAllEffects(); q.getInventory().clearContent(); } for (ServerPlayer q : p) { q.clearFire(); q.getFoodData().setFoodLevel(3); } p[2].setGameMode(GameType.CREATIVE); cmd("rubikcube solve"); });
		check(1, "solved and frozen", () -> phase() == Phase.COUNTDOWN && CubeGame.get().data().cube().isSolved());
		check(215, "match starts in the arena", () -> phase() == Phase.MATCH && Arrays.stream(p).allMatch(q -> q.getY() == 201 && q.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && q.getHealth() == 20 && q.getFoodData().getFoodLevel() == 20 && q.level().getBlockState(q.blockPosition().below()).is(Blocks.GOLD_BLOCK)));
		check(1, "arena walls", () -> is(new BlockPos(1032, 199, 1000), Blocks.BEDROCK) && is(new BlockPos(1030, 210, 1000), Blocks.BARRIER) && is(new BlockPos(1000, 201, 1000), Blocks.GOLD_BLOCK) && is(new BlockPos(1000, 218, 1000), Blocks.CONCRETE.yellow()) && com.rubikcube.event.Protection.isProtected(level, new BlockPos(1030, 202, 1000)) && level.getGameRules().get(GameRules.PVP));
		check(1, "grace period", () -> { loaded(); hurt(p[0], 4); return p[0].getHealth() == 20; });
		check(100, "damage counts after grace", () -> { loaded(); hurt(p[0], 4); return p[0].getHealth() < 20; });
		at(1, "first death", () -> cmd("kill " + p[0].getUUID()));
		check(1, "eliminated", () -> phase() == Phase.MATCH && CubeGame.get().data().alive().size() == 2);
		at(5, "respawn", () -> respawn(0));
		check(15, "dead player spectates in the arena", () -> p[0].isSpectator() && p[0].getY() > 200 && p[0].getX() > 900);
		at(1, "second death", () -> { why(p[0]); why(p[1]); loaded(); why(p[1]); cmd("kill " + p[1].getUUID()); });
		check(3, "winner declared", () -> phase() == Phase.VICTORY && CubeGame.get().data().isAlive(p[2].getUUID()));
		at(5, "respawn 2", () -> respawn(1));
		check(100, "victory rockets do not hurt the winner", () -> p[2].getHealth() == 20);
		check(200, "everyone is home", () -> phase() == Phase.FINISHED && Arrays.stream(p).allMatch(q -> Math.abs(q.getX() - o.getX()) < 6 && !q.isSpectator()) && p[2].gameMode.getGameModeForPlayer() == GameType.CREATIVE && !level.getGameRules().get(GameRules.PVP));
		at(1, "reset", () -> cmd("rubikcube reset"));
		check(1, "reset scrambles", () -> phase() == Phase.READY && !CubeGame.get().data().cube().isSolved());
		at(1, "timer", () -> { loaded(); for (ServerPlayer q : p) { q.setGameMode(GameType.SURVIVAL); q.setHealth(20); } ModConfig c = ModConfig.get(); c.deathmatchMinutes = 0.05; c.borderDelaySeconds = 1; c.borderClosingSeconds = 10; });
		check(30, "timer still running", () -> phase() == Phase.READY);
		check(40, "time up starts the countdown with an unsolved cube", () -> phase() == Phase.COUNTDOWN && !CubeGame.get().data().cube().isSolved());
		check(215, "timed match teleports everyone", () -> { loaded(); return phase() == Phase.MATCH && Arrays.stream(p).allMatch(q -> q.getY() == 201); });
		at(1, "stand in the middle", () -> p[0].teleportTo(level, 1000.5, 202, 1000.5, Set.of(), 0F, 0F, true));
		at(1, "netherite", () -> { p[2].setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE)); p[2].setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS)); });
		check(110, "no border damage at the walls", () -> p[1].getHealth() == 20 && p[2].getHealth() == 20);
		check(120, "border hurts outside and spares the middle", () -> { dump("border"); return p[0].getHealth() == 20 && p[1].getHealth() < 20 && p[2].getHealth() < 20; });
		check(170, "border decides the match", () -> { dump("end"); return phase() == Phase.VICTORY && CubeGame.get().data().isAlive(p[0].getUUID()); });
		at(1, "respawn both", () -> { respawn(1); respawn(2); });
		check(300, "home after the timed match", () -> phase() == Phase.FINISHED && Arrays.stream(p).allMatch(q -> Math.abs(q.getX() - o.getX()) < 6) && level.getWorldBorder().getSize() > 1000000);
		at(1, "save", () -> server.getDataStorage().saveAndJoin());
		at(1, "remove", () -> cmd("rubikcube remove"));
		check(1, "all removed", () -> count(Blocks.CONCRETE.black()) == 0 && is(button(), Blocks.AIR));
		check(300, "arena is taken down", () -> { int n = 0; for (BlockPos q : BlockPos.betweenClosed(950, 180, 950, 1050, 236, 1050)) if (!level.getBlockState(q).isAir()) n++; RubikCubeMod.LOGGER.info("RCTEST STATE blocks left {}", n); return n == 0; });
		clock += 5;
		helper.runAfterDelay(clock, () -> {
			RubikCubeMod.LOGGER.info("RCTEST DONE failures={}", failures);
			if (failures.isEmpty()) helper.succeed(); else throw new IllegalStateException(failures.toString());
		});
	}
}
