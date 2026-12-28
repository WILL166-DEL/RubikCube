package com.rubikcube.game;

import com.mojang.serialization.Codec;

/** Saved with the world, so a restart carries on where it left off. */
public enum Phase {
	/** No cube has been built. */
	NONE,
	/** The cube is waiting to be spun. */
	READY,
	/** Solved: counting down while the arena is built. */
	COUNTDOWN,
	/** The deathmatch is running. */
	MATCH,
	/** The winner is being celebrated. */
	VICTORY,
	/** Everyone is home. The solved cube waits for /rubikcube reset. */
	FINISHED;

	public static final Codec<Phase> CODEC = Codec.STRING.xmap(Phase::byName, Phase::name);

	private static Phase byName(String name) {
		for (Phase phase : values()) {
			if (phase.name().equals(name)) return phase;
		}

		return NONE;
	}

	/** True while players may be away in the arena. */
	public boolean isMatchRunning() {
		return this == MATCH || this == VICTORY;
	}
}
