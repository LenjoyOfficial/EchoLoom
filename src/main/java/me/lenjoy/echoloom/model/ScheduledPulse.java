package me.lenjoy.echoloom.model;

import java.util.List;

public record ScheduledPulse(
		long arrivalTick,
		int waveId,
		int targetAnchorId,
		int previousAnchorId,
		int clusterRootId,
		int frequency,
		double amplitude,
		boolean overdrive,
		int hopCount,
		List<Anchor> plannedPath,
		List<Anchor> visitedAnchors
) {
}
