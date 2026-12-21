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

	public int RING_BUFFER_CAPACITY;
	public int INTERFERENCE_WINDOW_TICKS;
	public double CONSTRUCTIVE_INTERFERENCE_MULTIPLIER;
	public double MAX_OVERDRIVE_AMPLITUDE;
	public int DISSONANCE_MAX_SEMITONES;

	public double RECEIVER_RADIUS_STANDARD;
	public double RECEIVER_RADIUS_OVERDRIVE;
	public double KINETIC_BASE_VELOCITY;
	public double KINETIC_MAX_VELOCITY;
	public int MENDING_CROP_STAGES_STANDARD;
	public int MENDING_CROP_STAGES_OVERDRIVE;
	public int MENDING_REGEN_STANDARD_TICKS;
	public int MENDING_REGEN_OVERDRIVE_TICKS;
	public double WARDING_DAMAGE_STANDARD;
	public double WARDING_DAMAGE_OVERDRIVE;
	public int WARDING_DEBUFF_TICKS;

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

		RING_BUFFER_CAPACITY = instance.getConfig().getInt("interference.ring-buffer-capacity", 16);
		INTERFERENCE_WINDOW_TICKS = instance.getConfig().getInt("interference.window-ticks", 6);
		CONSTRUCTIVE_INTERFERENCE_MULTIPLIER = instance.getConfig().getDouble("interference.constructive-multiplier", 1.5);
		MAX_OVERDRIVE_AMPLITUDE = instance.getConfig().getDouble("interference.max-overdrive-amplitude", 120);
		DISSONANCE_MAX_SEMITONES = instance.getConfig().getInt("interference.dissonance-max-semitones", 2);

		RECEIVER_RADIUS_STANDARD = instance.getConfig().getDouble("receivers.radius-standard", 5.0);
		RECEIVER_RADIUS_OVERDRIVE = instance.getConfig().getDouble("receivers.radius-overdrive", 8.0);
		KINETIC_BASE_VELOCITY = instance.getConfig().getDouble("receivers.kinetic.base-velocity", 0.9);
		KINETIC_MAX_VELOCITY = instance.getConfig().getDouble("receivers.kinetic.max-velocity", 1.8);
		MENDING_CROP_STAGES_STANDARD = instance.getConfig().getInt("receivers.mending.crop-stages-standard", 1);
		MENDING_CROP_STAGES_OVERDRIVE = instance.getConfig().getInt("receivers.mending.crop-stages-overdrive", 3);
		MENDING_REGEN_STANDARD_TICKS = instance.getConfig().getInt("receivers.mending.regen-duration-standard-ticks", 60);
		MENDING_REGEN_OVERDRIVE_TICKS = instance.getConfig().getInt("receivers.mending.regen-duration-overdrive-ticks", 100);
		WARDING_DAMAGE_STANDARD = instance.getConfig().getDouble("receivers.warding.damage-standard", 4.0);
		WARDING_DAMAGE_OVERDRIVE = instance.getConfig().getDouble("receivers.warding.damage-overdrive", 8.0);
		WARDING_DEBUFF_TICKS = instance.getConfig().getInt("receivers.warding.debuff-duration-ticks", 60);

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
