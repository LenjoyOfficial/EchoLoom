package me.lenjoy.echoloom.model;

import java.util.List;

import org.jetbrains.annotations.Nullable;

public record ScheduledPulse(
		long arrivalTick,
		int waveId,
		int targetAnchorId,
		int previousAnchorId,
		int nextAnchorId,
		int clusterRootId,
		int frequency,
		double amplitude,
		boolean broadcast,
		boolean overdrive,
		int hopCount,
		List<Anchor> plannedPath,
		List<Anchor> visitedAnchors,
		@Nullable PulseRecord sourceRecord
) {
}
