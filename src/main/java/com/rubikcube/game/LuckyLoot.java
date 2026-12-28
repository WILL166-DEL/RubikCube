package com.rubikcube.game;

import java.util.List;
import java.util.function.BiFunction;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.rubikcube.config.ModConfig;

/** The rewards of a lucky spin. */
public final class LuckyLoot {
	private record Prize(int weight, BiFunction<HolderLookup.Provider, RandomSource, List<ItemStack>> items) {
	}

	private static final List<Prize> PRIZES = List.of(
			new Prize(22, (registries, random) -> List.of(armor(registries, random.nextInt(4)))),
			new Prize(12, (registries, random) -> List.of(gear(registries, Items.NETHERITE_SWORD,
					"sharpness", 5, "fire_aspect", 2, "looting", 3, "unbreaking", 3))),
			new Prize(8, (registries, random) -> List.of(gear(registries, Items.NETHERITE_AXE,
					"sharpness", 5, "efficiency", 5, "unbreaking", 3))),
			new Prize(8, (registries, random) -> List.of(gear(registries, Items.BOW,
					"power", 5, "flame", 1, "punch", 1, "unbreaking", 3), new ItemStack(Items.ARROW, 64))),
			new Prize(5, (registries, random) -> List.of(gear(registries, Items.MACE,
					"density", 4, "wind_burst", 1, "unbreaking", 3), new ItemStack(Items.WIND_CHARGE, 16))),
			new Prize(12, (registries, random) -> List.of(new ItemStack(Items.TOTEM_OF_UNDYING))),
			new Prize(8, (registries, random) -> List.of(
					new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1 + random.nextInt(2)))),
			new Prize(12, (registries, random) -> List.of(new ItemStack(Items.GOLDEN_APPLE, 4 + random.nextInt(5)))),
			new Prize(6, (registries, random) -> List.of(gear(registries, Items.ELYTRA, "unbreaking", 3, "mending", 1),
					new ItemStack(Items.FIREWORK_ROCKET, 32))),
			new Prize(7, (registries, random) -> List.of(new ItemStack(Items.ENDER_PEARL, 8), gear(registries,
					Items.SHIELD, "unbreaking", 3)))
	);
	private static final int TOTAL_WEIGHT = PRIZES.stream().mapToInt(Prize::weight).sum();

	private LuckyLoot() {
	}

	/** Goes straight into the inventory. Whatever does not fit drops at the player's feet. */
	public static void give(ServerPlayer player) {
		RandomSource random = player.level().getRandom();

		for (int i = 0; i < ModConfig.get().lootRolls; i++) {
			for (ItemStack stack : roll(random).items().apply(player.registryAccess(), random)) {
				player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
			}
		}
	}

	private static Prize roll(RandomSource random) {
		int ticket = random.nextInt(TOTAL_WEIGHT);

		for (Prize prize : PRIZES) {
			ticket -= prize.weight();
			if (ticket < 0) return prize;
		}

		return PRIZES.getFirst();
	}

	private static ItemStack armor(HolderLookup.Provider registries, int piece) {
		return switch (piece) {
			case 0 -> gear(registries, Items.NETHERITE_HELMET, "protection", 4, "unbreaking", 3, "respiration", 3);
			case 1 -> gear(registries, Items.NETHERITE_CHESTPLATE, "protection", 4, "unbreaking", 3, "thorns", 2);
			case 2 -> gear(registries, Items.NETHERITE_LEGGINGS, "protection", 4, "unbreaking", 3, "swift_sneak", 3);
			default -> gear(registries, Items.NETHERITE_BOOTS, "protection", 4, "unbreaking", 3, "feather_falling", 4);
		};
	}

	/** {@code enchantments} alternates vanilla ids and levels. An id that no longer exists is skipped. */
	private static ItemStack gear(HolderLookup.Provider registries, Item item, Object... enchantments) {
		ItemStack stack = new ItemStack(item);

		for (int i = 0; i < enchantments.length; i += 2) {
			int level = (Integer) enchantments[i + 1];
			registries.lookupOrThrow(Registries.ENCHANTMENT)
					.get(ResourceKey.create(Registries.ENCHANTMENT,
							Identifier.withDefaultNamespace((String) enchantments[i])))
					.ifPresent(enchantment -> stack.enchant(enchantment, level));
		}

		return stack;
	}
}
