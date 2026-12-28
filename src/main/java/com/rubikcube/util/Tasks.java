package com.rubikcube.util;

import java.util.ArrayList;
import java.util.List;

/** Runs things a few ticks later on the server thread. */
public final class Tasks {
	private record Task(long due, Runnable action) {
	}

	private final List<Task> tasks = new ArrayList<>();
	private long now;

	public void later(int ticks, Runnable action) {
		tasks.add(new Task(now + Math.max(1, ticks), action));
	}

	public void tick() {
		now++;
		if (tasks.isEmpty()) return;

		// Copied first, because a task may schedule another one.
		List<Task> due = tasks.stream().filter(task -> task.due <= now).toList();
		tasks.removeAll(due);
		due.forEach(task -> task.action.run());
	}

	public void clear() {
		tasks.clear();
	}
}
