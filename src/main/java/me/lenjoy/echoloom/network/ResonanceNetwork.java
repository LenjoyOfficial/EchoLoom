package me.lenjoy.echoloom.network;

import java.util.List;
import java.util.Map;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.AnchorRole;
import me.lenjoy.echoloom.structure.BlockKey;
import me.lenjoy.echoloom.structure.DisjointSet;
import me.lenjoy.echoloom.structure.SpatialHashGrid;
import me.lenjoy.echoloom.structure.WeightedGraph;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;

public final class ResonanceNetwork {

	private int idCounter = 0;
	private final SpatialHashGrid<Anchor> grid = new SpatialHashGrid<>(EchoLoomPlugin.getConfiguration().SPATIAL_GRID_CELL_SIZE);
	private final WeightedGraph<Anchor> graph = new WeightedGraph<>(EchoLoomPlugin.getConfiguration().MIN_EDGE_WEIGHT, EchoLoomPlugin.getConfiguration().MIN_HOP_DELAY_TICKS);
	private final DisjointSet<Anchor> disjointSet = new DisjointSet<>();

	public boolean attuneAnchor(final Block block) {
		final BlockKey location = new BlockKey(block.getLocation());
		if (grid.contains(location))
			return false;

		final AnchorRole role = AnchorRole.fromMaterial(block.getBlockData().getMaterial());
		final Anchor anchor = new Anchor(idCounter++, location, role);

		grid.put(location, anchor);
		graph.addVertex(anchor);
		disjointSet.makeSet(anchor);
		return true;
	}

	public boolean unattuneAnchor(final BlockKey location) {
		final Anchor removed = grid.remove(location);
		if (removed == null)
			return false;

		graph.removeVertex(removed);
		disjointSet.removeElement(removed);
		return true;
	}

	public void connectNearbyAnchors(final Anchor anchor) {
		final World world = Bukkit.getWorld(anchor.getPosition().worldId());

		for (final Map.Entry<BlockKey, Anchor> entry : grid.queryRadius(anchor.getPosition(), EchoLoomPlugin.getConfiguration().MAX_LINK_RADIUS).entrySet()) {
			if (!world.isChunkLoaded(entry.getKey().x(), entry.getKey().z()))
				continue;

			final AcousticLinkResult result = tryLink(anchor, entry.getValue());
			if (result.connected()) {
				graph.putEdge(anchor, entry.getValue(), result.weight(), result.delayTicks());
				disjointSet.unionByRank()
			}
		}
	}

	public AcousticLinkResult tryLink(final Anchor source, final Anchor target) {

	}

	public boolean severLink(final int sourceId, final int targetId) {

	}

	public Anchor getAnchorAt(final BlockKey location) {
		return grid.get(location);
	}

	public Anchor getAnchorById(final int id) {
		for (final Anchor anchor : getAllAnchors()) {
			if (anchor.getId() == id)
				return anchor;
		}

		return null;
	}

	public List<Anchor> getAllAnchors() {
		return graph.getVertices();
	}
}
