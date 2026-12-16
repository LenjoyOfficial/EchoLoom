package me.lenjoy.echoloom.structure;

import java.util.UUID;

import org.bukkit.Location;

public record BlockKey(UUID worldId, int x, int y, int z) {

	public BlockKey(Location location) {
		this(location.getWorld().getUID(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
	}

	public double distanceSquared(final BlockKey other) {
		if (!worldId.equals(other.worldId))
			return Double.POSITIVE_INFINITY;

		final var dx = x - other.x;
		final var dy = y - other.y;
		final var dz = z - other.z;

		return (long) dx * dx + (long) dy * dy + (long) dz * dz;
	}

	public double distance(final BlockKey other) {
		return Math.sqrt(distanceSquared(other));
	}

	public static BlockKey fromLocation(final Location location) {
		return new BlockKey(location.getWorld().getUID(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
	}
}
