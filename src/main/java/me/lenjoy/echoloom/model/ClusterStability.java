package me.lenjoy.echoloom.model;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.storage.EchoLoomConfig;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ClusterStability {

	private final EchoLoomConfig config;
	private final int clusterId;

	@Getter
	private double stability = EchoLoomPlugin.getConfiguration().CLUSTER_MAX_STABILITY;
	@Getter
	private int activePulses = 0;

	public boolean canEmit() {
		return stability > config.CLUSTER_THROTTLE_THRESHOLD && activePulses < config.MAX_ACTIVE_PULSES_PER_CLUSTER;
	}

	public void consumeEmission() {
		stability = Math.max(0, stability - config.COST_PER_PULSE);
	}

	public void incrementActive() {
		activePulses++;
	}

	public void decrementActive() {
		activePulses--;
	}

	public void regenerate(final double added) {
		stability = Math.min(config.CLUSTER_MAX_STABILITY, stability + added);
	}
}
