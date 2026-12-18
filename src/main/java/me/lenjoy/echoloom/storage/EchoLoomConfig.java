package me.lenjoy.echoloom.storage;

import java.util.HashMap;
import java.util.Map;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.AnchorRole;

public class EchoLoomConfig {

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
		BASE_AMPLIFICATIONS.put(AnchorRole.BULLSEYE_EMITTER, instance.getConfig().getDouble("pulses.target-base-amplitude", 4.0));
		AMPLITUDE_DECAY_PER_WEIGHT = instance.getConfig().getDouble("pulses.amplitude-decay-per-weight", 0.8);
		EMITTER_COOLDOWN_TICKS = instance.getConfig().getInt("pulses.emitter-cooldown-ticks", 10);
		MAX_HOPS = instance.getConfig().getInt("pulses.max-hops", 16);

		LINK_VISUAL_RADIUS = instance.getConfig().getInt("visuals.link-visual-radius", 32);
		LINK_VISUAL_INTERVAL_TICKS = instance.getConfig().getInt("visuals.link-visual-interval-ticks", 8);
		LINK_PARTICLE_SPACING = instance.getConfig().getDouble("visuals.link-particle-spacing", 0.6);
	}
}
