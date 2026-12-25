package me.lenjoy.echoloom.structure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public final class SpatialHashGrid<T> {

	private final int cellSize;

	private final Map<BlockKey, Map<BlockKey, T>> grid = new HashMap<>();

	public void put(final BlockKey location, final T item) {
		final var key = getCellKey(location);
		if (!grid.containsKey(key))
			grid.put(key, new HashMap<>());

		grid.get(key).put(location, item);
	}

	public @Nullable T remove(final BlockKey location) {
		final var key = getCellKey(location);

		if (grid.containsKey(key)) {
			final T removed = grid.get(key).remove(location);
			if (grid.get(key).isEmpty())
				grid.remove(key);

			return removed;
		}

		return null;
	}

	public boolean contains(final BlockKey location) {
		final var key = getCellKey(location);

		return grid.containsKey(key) && grid.get(key).containsKey(location);
	}

	public @Nullable T get(final BlockKey location) {
		final var key = getCellKey(location);

		if (grid.containsKey(key))
			return grid.get(key).get(location);

		return null;
	}

	public Map<BlockKey, T> queryRadius(final BlockKey location, final double radius) {
		final Map<BlockKey, T> result = new HashMap<>();

		final BlockKey minCell = getCellKey(location.worldId(),
				(int) Math.floor(location.x() - radius),
				(int) Math.floor(location.y() - radius),
				(int) Math.floor(location.z() - radius)
		);
		final BlockKey maxCell = getCellKey(location.worldId(),
				(int) Math.floor(location.x() + radius),
				(int) Math.floor(location.y() + radius),
				(int) Math.floor(location.z() + radius)
		);
		final List<Map.Entry<BlockKey, T>> items = queryItems(minCell, maxCell);

		for (final Map.Entry<BlockKey, T> entry : items) {
			if (location.distanceSquared(entry.getKey()) <= radius * radius)
				result.put(entry.getKey(), entry.getValue());
		}

		/*for (int x = location.x() - (int) radius; x <= location.x() + radius; x++) {
			for (int y = location.y() - (int) radius; y <= location.y() + radius; y++) {
				for (int z = location.z() - (int) radius; z <= location.z() + radius; z++) {
					final var key = getCellKey(location.worldId(), x, y, z);

					if (grid.containsKey(key))
						for (final Map.Entry<BlockKey, T> entry : grid.get(key).entrySet()) {
							if (location.distanceSquared(entry.getKey()) <= radius * radius)
								result.put(entry.getKey(), entry.getValue());
						}
				}
			}
		}*/

		return result;
	}

	public Map<BlockKey, T> queryBox(final BlockKey min, final BlockKey max) {
		if (!min.worldId().equals(max.worldId()))
			throw new IllegalArgumentException("Min and max locations must be in the same world.");

		final Map<BlockKey, T> result = new HashMap<>();
		final List<Map.Entry<BlockKey, T>> items = queryItems(getCellKey(min), getCellKey(max));

		for (final Map.Entry<BlockKey, T> entry : items) {
			final BlockKey loc = entry.getKey();
			if (loc.x() >= min.x() && loc.y() >= min.y() && loc.z() >= min.z() && loc.x() <= max.x() && loc.y() <= max.y() && loc.z() <= max.z())
				result.put(loc, entry.getValue());
		}

		/*for (int x = min.x(); x <= max.x(); x++) {
			for (int y = min.y(); y <= max.y(); y++) {
				for (int z = min.z(); z <= max.z(); z++) {
					final var key = getCellKey(min.worldId(), x, y, z);

					if (grid.containsKey(key))
						for (final Map.Entry<BlockKey, T> entry : grid.get(key).entrySet()) {
							final BlockKey loc = entry.getKey();

							if (loc.x() >= min.x() && loc.x() <= max.x() && loc.y() >= min.y() && loc.y() <= max.y() && loc.z() >= min.z() && loc.z() <= max.z())
								result.put(loc, entry.getValue());
						}
				}
			}
		}*/

		return result;
	}

	private List<Map.Entry<BlockKey, T>> queryItems(final BlockKey minCell, final BlockKey maxCell) {
		final List<Map.Entry<BlockKey, T>> items = new ArrayList<>();

		for (int x = minCell.x(); x <= maxCell.x(); x++) {
			for (int y = minCell.y(); y <= maxCell.y(); y++) {
				for (int z = minCell.z(); z <= maxCell.z(); z++) {
					final BlockKey cell = new BlockKey(minCell.worldId(), x, y, z);

					if (grid.containsKey(cell))
						items.addAll(grid.get(cell).entrySet());
				}
			}
		}

		return items;
	}

	public void clear() {
		grid.clear();
	}

	private BlockKey getCellKey(final BlockKey location) {
		return new BlockKey(location.worldId(),
				Math.floorDiv(location.x(), cellSize),
				Math.floorDiv(location.y(), cellSize),
				Math.floorDiv(location.z(), cellSize)
		);
	}

	private BlockKey getCellKey(final UUID worldId, final int x, final int y, final int z) {
		return new BlockKey(worldId,
				Math.floorDiv(x, cellSize),
				Math.floorDiv(y, cellSize),
				Math.floorDiv(z, cellSize)
		);
	}
}
