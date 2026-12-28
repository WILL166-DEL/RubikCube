package com.rubikcube.game;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import com.rubikcube.config.ModConfig;
import com.rubikcube.event.Protection;
import com.rubikcube.util.Fx;
import com.rubikcube.util.Tasks;
import com.rubikcube.util.TempBlocks;
import com.rubikcube.util.Text;

/** The punishments of an unlucky spin. Everyone gets the same one, so it feels like a shared disaster. */
public final class UnluckyChaos {
	/** Marks everything this class spawns, for clean-up and for the explosion rules. */
	public static final String TAG = "rubikcube_chaos";
	private static final int TRAP_TICKS = 160;

	private enum Wave {
		CREEPERS, WITHER_SKELETONS, RAVAGERS, ZOMBIES
	}

	private enum Trap {
		LIGHTNING, TNT, ANVILS, LAVA, COBWEBS
	}

	private final MinecraftServer server;
	private final Tasks tasks;
	private final TempBlocks traps;
	private final List<Entity> spawned = new ArrayList<>();
	private final List<FallingBlockEntity> anvils = new ArrayList<>();

	public UnluckyChaos(MinecraftServer server, Tasks tasks, TempBlocks traps) {
		this.server = server;
		this.tasks = tasks;
		this.traps = traps;
	}

	/** @return the name of the disaster, for the announcement */
	public Component unleash(RandomSource random) {
		ModConfig config = ModConfig.get();
		List<ServerPlayer> victims = victims();
		Wave wave = Wave.values()[random.nextInt(Wave.values().length)];
		Trap trap = random.nextDouble() < config.trapChance ? Trap.values()[random.nextInt(Trap.values().length)] : null;
		boolean wither = !victims.isEmpty() && random.nextDouble() < config.witherChance;

		if (wither) {
			spawnWither(victims.get(random.nextInt(victims.size())));
		} else {
			for (ServerPlayer victim : victims) spawnWave(victim, wave);
		}

		if (trap != null) {
			for (ServerPlayer victim : victims) spring(victim, trap);
		}

		Component name = Text.of("chaos." + (wither ? "wither" : wave.name().toLowerCase(Locale.ROOT)));
		if (trap == null) return name;
		return Text.of("chaos.both", name, Text.of("trap." + trap.name().toLowerCase(Locale.ROOT)));
	}

	private List<ServerPlayer> victims() {
		return server.getPlayerList().getPlayers().stream()
				.filter(player -> player.isAlive() && !player.isSpectator()).toList();
	}

	// ---------------------------------------------------------------- mobs

	private void spawnWave(ServerPlayer victim, Wave wave) {
		for (int i = 0; i < ModConfig.get().mobsPerPlayer; i++) {
			switch (wave) {
				case CREEPERS -> charge(spawn(victim, EntityTypes.CREEPER));
				case WITHER_SKELETONS -> spawn(victim, EntityTypes.WITHER_SKELETON);
				case ZOMBIES -> arm(spawn(victim, EntityTypes.ZOMBIE));
				case RAVAGERS -> {
					if (i == 0) spawn(victim, EntityTypes.RAVAGER); // One each is plenty.
				}
			}
		}
	}

	private <T extends Mob> T spawn(ServerPlayer victim, EntityType<T> type) {
		ServerLevel level = victim.level();
		spawned.removeIf(Entity::isRemoved);
		if (level.getDifficulty() == Difficulty.PEACEFUL || spawned.size() >= ModConfig.get().maxChaosMobs) return null;

		T mob = type.spawn(level, findSpot(level, victim.blockPosition()), EntitySpawnReason.TRIGGERED);

		if (mob != null) {
			mob.addTag(TAG);
			mob.setTarget(victim);
			spawned.add(mob);
		}

		return mob;
	}

	/** Lightning is how vanilla charges a creeper. The bolt here is only an argument and never appears. */
	private static void charge(Mob creeper) {
		if (creeper == null || !(creeper.level() instanceof ServerLevel level)) return;
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt == null) return;
		creeper.thunderHit(level, bolt);
		creeper.setHealth(creeper.getMaxHealth());
		creeper.clearFire();
	}

	private static void arm(Mob zombie) {
		if (zombie == null) return;
		zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		zombie.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
	}

	private void spawnWither(ServerPlayer victim) {
		WitherBoss wither = spawn(victim, EntityTypes.WITHER);
		if (wither == null) return;
		wither.setPos(victim.position().add(0, 8, 0));
		wither.makeInvulnerable();
	}

	/** A free spot 3 to 7 blocks away on solid ground, or the victim's own spot on a tiny island. */
	private static BlockPos findSpot(ServerLevel level, BlockPos center) {
		RandomSource random = level.getRandom();

		for (int attempt = 0; attempt < 24; attempt++) {
			int reach = attempt < 16 ? 7 : 3;
			BlockPos column = center.offset(random.nextInt(reach * 2 + 1) - reach, 0, random.nextInt(reach * 2 + 1) - reach);
			if (attempt < 16 && column.closerThan(center, 3)) continue;

			for (int dy = 2; dy >= -3; dy--) {
				BlockPos pos = column.above(dy);
				if (isStandable(level, pos)) return pos;
			}
		}

		return center;
	}

	private static boolean isStandable(ServerLevel level, BlockPos pos) {
		return level.hasChunkAt(pos) && level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
				&& level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}

	// ---------------------------------------------------------------- traps

	private void spring(ServerPlayer victim, Trap trap) {
		switch (trap) {
			case LIGHTNING -> {
				for (int i = 0; i < 4; i++) tasks.later(10 + i * 12, () -> strike(victim));
			}
			case TNT -> {
				for (int i = 0; i < 4; i++) dropTnt(victim);
				Fx.sound(victim.level(), victim.position(), "entity.tnt.primed", 1, 1);
			}
			case ANVILS -> {
				for (int i = 0; i < 12; i++) tasks.later(5 + i * 5, () -> dropAnvil(victim));
			}
			case LAVA -> lavaCage(victim);
			case COBWEBS -> cobwebCage(victim);
		}
	}

	private static boolean isGone(ServerPlayer victim) {
		return victim.isRemoved() || !victim.isAlive();
	}

	private static double scatter(RandomSource random, double reach) {
		return (random.nextDouble() * 2 - 1) * reach;
	}

	/** A harmless-looking bolt plus our own damage, because a real one would set wooden islands on fire. */
	private void strike(ServerPlayer victim) {
		if (isGone(victim)) return;
		ServerLevel level = victim.level();
		RandomSource random = level.getRandom();
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt == null) return;

		Vec3 at = victim.position().add(scatter(random, 3), 0, scatter(random, 3));
		bolt.setPos(at);
		bolt.setVisualOnly(true);
		level.addFreshEntity(bolt);

		for (ServerPlayer player : victims()) {
			if (player.level() == level && player.position().distanceTo(at) < 2.5) {
				player.hurtServer(level, level.damageSources().lightningBolt(), 6.0F);
			}
		}
	}

	private void dropTnt(ServerPlayer victim) {
		ServerLevel level = victim.level();
		RandomSource random = level.getRandom();
		PrimedTnt tnt = new PrimedTnt(level, victim.getX() + scatter(random, 3), victim.getY() + 4,
				victim.getZ() + scatter(random, 3), null);
		tnt.setFuse(50 + random.nextInt(30));
		tnt.addTag(TAG);
		level.addFreshEntity(tnt);
	}

	private void dropAnvil(ServerPlayer victim) {
		if (isGone(victim)) return;
		ServerLevel level = victim.level();
		RandomSource random = level.getRandom();
		BlockPos pos = victim.blockPosition().offset(random.nextInt(5) - 2, 10, random.nextInt(5) - 2);
		if (!level.getBlockState(pos).isAir()) return;

		FallingBlockEntity anvil = FallingBlockEntity.fall(level, pos, Blocks.ANVIL.defaultBlockState());
		anvil.setHurtsEntities(2.0F, 12);
		anvil.dropItem = false;
		anvils.add(anvil);
	}

	/** A glass shaft with lava coming down from the top. Punch through the glass to get out in time. */
	private void lavaCage(ServerPlayer victim) {
		BlockPos feet = center(victim);
		Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
		BlockState glass = Blocks.GLASS.defaultBlockState();

		for (int y = -1; y <= 3; y++) {
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					boolean shaft = x == 0 && z == 0 && y >= 0 && y <= 2;
					blocks.put(feet.offset(x, y, z), shaft ? Blocks.AIR.defaultBlockState() : glass);
				}
			}
		}

		// Last, so the walls are up before it starts to flow.
		blocks.remove(feet.above(2));
		blocks.put(feet.above(2), Blocks.LAVA.defaultBlockState());
		placeTrap(victim, blocks);
	}

	private void cobwebCage(ServerPlayer victim) {
		BlockPos feet = center(victim);
		Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();

		for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 2, 1))) {
			blocks.put(pos.immutable(), Blocks.COBWEB.defaultBlockState());
		}

		placeTrap(victim, blocks);
	}

	private void placeTrap(ServerPlayer victim, Map<BlockPos, BlockState> blocks) {
		ServerLevel level = victim.level();
		blocks.keySet().removeIf(pos -> Protection.isProtected(level, pos));
		traps.place(level, blocks, TRAP_TICKS);
	}

	/** Lines the victim up with the block grid, so that no wall is built inside them. */
	private static BlockPos center(ServerPlayer victim) {
		BlockPos feet = victim.blockPosition();
		Fx.teleport(victim, victim.level(), new Vec3(feet.getX() + 0.5, victim.getY(), feet.getZ() + 0.5),
				victim.getYRot(), victim.getXRot());
		return feet;
	}

	// ---------------------------------------------------------------- clean-up

	/** Clears each anvil shortly after it lands. */
	public void tick() {
		anvils.removeIf(anvil -> {
			if (!anvil.isRemoved()) return false;
			if (anvil.level() instanceof ServerLevel level) {
				BlockPos landed = anvil.blockPosition();
				tasks.later(20, () -> removeAnvil(level, landed));
			}

			return true;
		});
	}

	/** Takes the anvils stacked on top as well, because they would otherwise fall again and stay behind. */
	private static void removeAnvil(ServerLevel level, BlockPos landed) {
		BlockPos pos = landed;

		while (level.getBlockState(pos).getBlock() instanceof AnvilBlock) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			pos = pos.above();
		}
	}

	/** Removes the event mobs that are still around, so nobody drags a wither home after the deathmatch. */
	public void clear() {
		spawned.forEach(Entity::discard);
		spawned.clear();
		anvils.forEach(Entity::discard);
		anvils.clear();
	}
}
