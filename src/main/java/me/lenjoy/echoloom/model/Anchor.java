package me.lenjoy.echoloom.model;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.structure.BlockKey;
import me.lenjoy.echoloom.structure.RingBuffer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.joml.Vector3d;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@RequiredArgsConstructor
@Getter
public final class Anchor {
	private final int id;
	private final BlockKey position;
	private final AnchorRole role;

	private final FrequencyBand band = new FrequencyBand(0, 24);
	private int emitFrequency;
	private HarmonicAspect aspect;
	private Vector3d launchDirection;

	@Setter
	private long lastEmitTick;
	private final RingBuffer<PulseRecord> pulseHistory = new RingBuffer<>(EchoLoomPlugin.getConfiguration().MAX_QUEUED_PULSES);

	public Location getBukkitLocation() {
		return new Location(Bukkit.getWorld(position.worldId()), position.x(), position.y(), position.z());
	}

	@Override
	public boolean equals(final Object obj) {
		return obj instanceof final Anchor anchor && anchor.getId() == id;
	}
}
