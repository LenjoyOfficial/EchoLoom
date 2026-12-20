package me.lenjoy.echoloom.storage;

import java.util.HashMap;
import java.util.Map;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.AnchorRole;

public final class EchoLoomConfig {

	public int SPATIAL_GRID_CELL_SIZE;
	public int MAX_LINK_RADIUS;

	public double MAX_ATTENUATION_COST;
	public double GLASS_ATTENUATION_PER_BLOCK;
	public double SOLID_ATTENUATION_PER_BLOCK;
	public double AMETHYST_AMPLIFICATION_PER_BLOCK;
	public double MIN_EDGE_WEIGHT;
	public double PULSE_TRAVEL_SPEED;
	public int MIN_HOP_DELAY_TICKS;

	public final Map<AnchorRole, Double> BASE_AMPLIFICATIONS = new HashMap<>();
	public double AMPLITUDE_DECAY_PER_WEIGHT;
	public int EMITTER_COOLDOWN_TICKS;
	public int MAX_HOPS;

	public int MAX_PULSES_PER_TICK;
	public int MAX_QUEUED_PULSES;
	public double CLUSTER_MAX_STABILITY;
	public double CLUSTER_THROTTLE_THRESHOLD;
	public double COST_PER_PULSE;
	public double REGEN_PER_SECOND;
	public int MAX_ACTIVE_PULSES_PER_CLUSTER;

	public int LINK_VISUAL_RADIUS;
	public int LINK_VISUAL_INTERVAL_TICKS;
	public double LINK_PARTICLE_SPACING;

	public void load() {
		final EchoLoomPlugin instance = EchoLoomPlugin.getInstance();

		instance.saveDefaultConfig();
		SPATIAL_GRID_CELL_SIZE = instance.getConfig().getInt("network.spatial-grid-cell-size", 16);
		MAX_LINK_RADIUS = instance.getConfig().getInt("network.max-link-radius", 24);

		MAX_ATTENUATION_COST = instance.getConfig().getDouble("acoustics.max-attenuation-cost", 32.0);
		GLASS_ATTENUATION_PER_BLOCK = instance.getConfig().getDouble("acoustics.glass-attenuation-per-block", 1.5);
		SOLID_ATTENUATION_PER_BLOCK = instance.getConfig().getDouble("acoustics.solid-attenuation-per-block", 12.0);
		AMETHYST_AMPLIFICATION_PER_BLOCK = instance.getConfig().getDouble("acoustics.amethyst-amplification-per-block", -1.5);
		MIN_EDGE_WEIGHT = instance.getConfig().getDouble("acoustics.min-edge-weight", 0.5);
		PULSE_TRAVEL_SPEED = instance.getConfig().getDouble("acoustics.pulse-travel-speed", 4.0);
		MIN_HOP_DELAY_TICKS = instance.getConfig().getInt("acoustics.min-hop-delay-ticks", 2);

		BASE_AMPLIFICATIONS.clear();
		BASE_AMPLIFICATIONS.put(AnchorRole.CHIME_EMITTER, instance.getConfig().getDouble("pulses.chime-base-amplitude", 40.0));
		BASE_AMPLIFICATIONS.put(AnchorRole.TOLL_EMITTER, instance.getConfig().getDouble("pulses.bell-base-amplitude", 60.0));
		BASE_AMPLIFICATIONS.put(AnchorRole.BULLSEYE_EMITTER, instance.getConfig().getDouble("pulses.target-amplitude-per-signal", 4.0));
		AMPLITUDE_DECAY_PER_WEIGHT = instance.getConfig().getDouble("pulses.amplitude-decay-per-weight", 0.8);
		EMITTER_COOLDOWN_TICKS = instance.getConfig().getInt("pulses.emitter-cooldown-ticks", 10);
		MAX_HOPS = instance.getConfig().getInt("pulses.max-hops", 16);

		MAX_PULSES_PER_TICK = instance.getConfig().getInt("stability.max-pulses-per-tick", 64);
		MAX_QUEUED_PULSES = instance.getConfig().getInt("stability.max-queued-pulses", 1024);
		CLUSTER_MAX_STABILITY = instance.getConfig().getDouble("stability.cluster-max-stability", 100.0);
		CLUSTER_THROTTLE_THRESHOLD = instance.getConfig().getDouble("stability.cluster-throttle-threshold", 15.0);
		COST_PER_PULSE = instance.getConfig().getDouble("stability.cost-per-pulse", 5.0);
		REGEN_PER_SECOND = instance.getConfig().getDouble("stability.regen-per-second", 10.0);
		MAX_ACTIVE_PULSES_PER_CLUSTER = instance.getConfig().getInt("stability.max-active-pulses-per-cluster", 32);

		LINK_VISUAL_RADIUS = instance.getConfig().getInt("visuals.link-visual-radius", 32);
		LINK_VISUAL_INTERVAL_TICKS = instance.getConfig().getInt("visuals.link-visual-interval-ticks", 8);
		LINK_PARTICLE_SPACING = instance.getConfig().getDouble("visuals.link-particle-spacing", 0.6);
	}
}
