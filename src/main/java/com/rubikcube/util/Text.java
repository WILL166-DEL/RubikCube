package com.rubikcube.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import com.rubikcube.RubikCubeMod;

/**
 * Messages from en_us.json. The English text travels with every message, so players without the mod installed read
 * proper sentences instead of raw translation keys.
 */
public final class Text {
	private static final Map<String, String> ENGLISH = new HashMap<>();

	static {
		try (InputStream stream = Text.class.getResourceAsStream("/assets/rubikcube/lang/en_us.json")) {
			if (stream != null) {
				new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), JsonObject.class)
						.entrySet().forEach(entry -> ENGLISH.put(entry.getKey(), entry.getValue().getAsString()));
			}
		} catch (IOException e) {
			RubikCubeMod.LOGGER.error("Could not read en_us.json", e);
		}
	}

	private Text() {
	}

	public static MutableComponent of(String key, Object... args) {
		String full = "rubikcube." + key;
		return Component.translatableWithFallback(full, ENGLISH.getOrDefault(full, full), args);
	}

	public static MutableComponent of(ChatFormatting color, String key, Object... args) {
		return of(key, args).withStyle(color);
	}
}
