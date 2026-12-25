package me.lenjoy.echoloom.model;

import java.util.Objects;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.structure.BlockKey;
import me.lenjoy.echoloom.structure.RingBuffer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.util.Vector;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@RequiredArgsConstructor
@Getter
public final class Anchor {
	private final int id;
	private final BlockKey position;
	private final AnchorRole role;
	@Setter
	private int emitFrequency;

	private final FrequencyBand band = new FrequencyBand(0, 24);
	@Setter
	private HarmonicAspect aspect = HarmonicAspect.KINETIC;
	private Vector launchDirection = new Vector(1, 1, 1).normalize();

	@Setter
	private long lastEmitTick;
	private final RingBuffer<PulseRecord> pulseHistory = new RingBuffer<>(EchoLoomPlugin.getConfiguration().RING_BUFFER_CAPACITY);

	public Location getBukkitLocation() {
		return new Location(Bukkit.getWorld(position.worldId()), position.x(), position.y(), position.z());
	}

	@Override
	public boolean equals(final Object obj) {
		return obj instanceof final Anchor anchor && anchor.getId() == id;
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}
}
