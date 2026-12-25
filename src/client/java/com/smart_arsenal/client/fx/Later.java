package com.smart_arsenal.client.fx;

import java.util.ArrayList;
import java.util.List;

/** 몇 틱 뒤에 할 일. 화면에서만 쓴다. */
public final class Later {
	private static final class Job {
		int ticks;
		Runnable run;
	}

	private static final List<Job> JOBS = new ArrayList<>();

	private Later() {
	}

	public static void run(int ticks, Runnable run) {
		Job job = new Job();
		job.ticks = ticks;
		job.run = run;
		JOBS.add(job);
	}

	public static void tick() {
		for (Job job : new ArrayList<>(JOBS)) {
			if (--job.ticks <= 0) {
				JOBS.remove(job);
				job.run.run();
			}
		}
	}

	public static void clear() {
		JOBS.clear();
	}
}
