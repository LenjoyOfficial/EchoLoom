package me.lenjoy.echoloom.network;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.AnchorRole;
import me.lenjoy.echoloom.structure.BlockKey;
import me.lenjoy.echoloom.structure.DisjointSet;
import me.lenjoy.echoloom.structure.SpatialHashGrid;
import me.lenjoy.echoloom.structure.WeightedGraph;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.NoteBlock;
import org.jetbrains.annotations.Nullable;

public final class ResonanceNetwork {

	private final Logger LOGGER = EchoLoomPlugin.getInstance().getLogger();

	private final SpatialHashGrid<Anchor> grid = new SpatialHashGrid<>(EchoLoomPlugin.getConfiguration().SPATIAL_GRID_CELL_SIZE);
	private final WeightedGraph<Anchor> graph = new WeightedGraph<>(EchoLoomPlugin.getConfiguration().MIN_EDGE_WEIGHT, EchoLoomPlugin.getConfiguration().MIN_HOP_DELAY_TICKS);
	private final DisjointSet<Anchor> disjointSet = new DisjointSet<>();

	// -----------------------------------------------------------------------------------
	// Stage 2.1
	// -----------------------------------------------------------------------------------

	public boolean attuneAnchor(final Block block) {
		final BlockKey location = new BlockKey(block.getLocation());
		if (grid.contains(location))
			return false;

		int id = 0;
		while (getAnchorById(id) != null)
			id++;

		final AnchorRole role = AnchorRole.fromMaterial(block.getBlockData().getMaterial());
		final Anchor anchor = new Anchor(id, location, role);

		grid.put(location, anchor);
		graph.addVertex(anchor);
		disjointSet.makeSet(anchor);

		connectNearbyAnchors(anchor);
		if (role == AnchorRole.CHIME_EMITTER && block.getBlockData() instanceof final NoteBlock noteBlock)
			anchor.setEmitFrequency(noteBlock.getNote().getId());

		LOGGER.info("Anchor attuned at " + location + " with ID: " + id + " and role: " + role);
		return true;
	}

	public boolean unattuneAnchor(final BlockKey location) {
		final Anchor removed = grid.remove(location);
		if (removed == null)
			return false;

		LOGGER.info("");
		final Set<Anchor> toRebuild = new HashSet<>();
		for (final Anchor neighbor : graph.getNeighbors(removed)) {
			severLink(removed.getId(), neighbor.getId());

			if (toRebuild.stream().noneMatch(a -> a.getId() == removed.getId()))
				toRebuild.add(removed);
			if (toRebuild.stream().noneMatch(a -> a.getId() == neighbor.getId()))
				toRebuild.add(neighbor);
		}

		disjointSet.rebuildComponents(toRebuild, graph::getNeighbors);

		graph.removeVertex(removed);
		disjointSet.removeElement(removed);
		return true;
	}

	public boolean isLinked(final Anchor a1, final Anchor a2) {
		return graph.hasEdge(a1, a2);
	}

	public @Nullable WeightedGraph.Edge<Anchor> getLink(final Anchor a1, final Anchor a2) {
		return graph.getEdge(a1, a2);
	}

	public @Nullable Anchor getAnchorAt(final BlockKey location) {
		return grid.get(location);
	}

	public @Nullable Anchor getAnchorById(final int id) {
		for (final Anchor anchor : getAllAnchors()) {
			if (anchor.getId() == id)
				return anchor;
		}

		return null;
	}

	public List<Anchor> getLinkedAnchors(final Anchor anchor) {
		return graph.getNeighbors(anchor);
	}

	public List<Anchor> getAllAnchors() {
		return graph.getVertices();
	}

	public Map<BlockKey, Anchor> queryRadius(final Location location, final double radius) {
		return grid.queryRadius(new BlockKey(location), radius);
	}

	// -----------------------------------------------------------------------------------
	// Stage 2.2
	// -----------------------------------------------------------------------------------

	public void connectNearbyAnchors(final Anchor anchor) {
		final World world = Bukkit.getWorld(anchor.getPosition().worldId());

		for (final Map.Entry<BlockKey, Anchor> entry : grid.queryRadius(anchor.getPosition(), EchoLoomPlugin.getConfiguration().MAX_LINK_RADIUS).entrySet()) {
			if (anchor.getId() == entry.getValue().getId() || !world.isChunkLoaded(entry.getKey().x() >> 4, entry.getKey().z() >> 4))
				continue;

			final AcousticLinkResult result = tryLink(anchor, entry.getValue());
			if (result.connected()) {
				graph.putEdge(anchor, entry.getValue(), result.weight(), result.delayTicks());
				disjointSet.unionBySize(anchor, entry.getValue());

				LOGGER.info("Connected anchors: " + anchor.getId() + " <-> " + entry.getValue().getId() + " | Weight: " + result.weight() + ", Delay: " + result.delayTicks());
			}
		}
	}

	public AcousticLinkResult tryLink(final Anchor source, final Anchor target) {
		final AcousticLinkResult result = AcousticRaycaster.evaluateLink(Bukkit.getWorld(source.getPosition().worldId()), source.getPosition(), target.getPosition());

		LOGGER.info("");
		LOGGER.info("Evaluated link between anchors: " + source.getId() + " <-> " + target.getId() + " | Connected: " + result.connected() + ", Weight: " + result.weight() + ", Delay: " + result.delayTicks());
		return result;
	}

	public boolean severLink(final int sourceId, final int targetId) {
		final Anchor source = getAnchorById(sourceId);
		final Anchor target = getAnchorById(targetId);

		if (source == null || target == null)
			return false;

		graph.removeEdge(source, target);

		LOGGER.info("Severed link between anchors: " + sourceId + " <-> " + targetId);
		return true;
	}

	// -----------------------------------------------------------------------------------
	// Stage 2.3
	// -----------------------------------------------------------------------------------

	public void handleBlockChanged(final World world, final BlockKey location) {
		final Anchor anchor = getAnchorAt(location);
		if (anchor != null)
			handleAnchorDestroyed(anchor);

		revalidateLinksNear(world, location);
	}

	public void handleAnchorDestroyed(final Anchor anchor) {
		unattuneAnchor(anchor.getPosition());
	}

	public void revalidateLinksNear(final World world, final BlockKey location) {
		final int maxLinkRadius = EchoLoomPlugin.getConfiguration().MAX_LINK_RADIUS;
		final List<Anchor> nearbyAnchors = new ArrayList<>(grid.queryRadius(location, maxLinkRadius).values());
		final List<Anchor> rebuildAnchors = new ArrayList<>();

		for (int i = 0; i < nearbyAnchors.size(); i++) {
			final Anchor anchor = nearbyAnchors.get(i);

			for (final Anchor other : nearbyAnchors.subList(i + 1, nearbyAnchors.size())) {
				final BlockKey position = other.getPosition();
				if (anchor.getId() == other.getId() || anchor.getPosition().distanceSquared(position) > maxLinkRadius * maxLinkRadius)
					continue;
				if (!world.isChunkLoaded(position.x() >> 4, position.z() >> 4))
					continue;

				final AcousticLinkResult result = tryLink(anchor, other);

				if (!result.connected() && graph.hasEdge(anchor, other)) {
					graph.removeEdge(anchor, other);
					rebuildAnchors.add(anchor);
					rebuildAnchors.add(other);

				} else if (result.connected()) {
					graph.putEdge(anchor, other, result.weight(), result.delayTicks());
					disjointSet.unionBySize(anchor, other);
				}
			}
		}

		rebuildClustersFor(rebuildAnchors);
	}

	public void rebuildClustersFor(final Collection<Anchor> anchors) {
		LOGGER.info("Rebuilding clusters for " + anchors.size() + " anchors.");
		disjointSet.rebuildComponents(anchors, graph::getNeighbors);
	}

	// -----------------------------------------------------------------------------------
	// Stage 3.2
	// -----------------------------------------------------------------------------------

	public int getClusterId(final Anchor anchor) {
		final Anchor root = disjointSet.findRoot(anchor);
		if (root == null)
			throw new IllegalArgumentException("Anchor " + anchor.getId() + " does not have cluster root");

		return root.getId();
	}

	public List<Anchor> getClusterAnchors(final int clusterId) {
		final List<Anchor> anchors = new ArrayList<>();

		for (final Anchor other : graph.getVertices()) {
			if (clusterId == getClusterId(other))
				anchors.add(other);
		}

		return anchors;
	}

	public List<Anchor> getClusterAnchors(final Anchor anchor) {
		final List<Anchor> anchors = new ArrayList<>();
		final int cluster = getClusterId(anchor);

		for (final Anchor other : graph.getVertices()) {
			if (cluster == getClusterId(other))
				anchors.add(other);
		}

		return anchors;
	}

	public @Nullable WeightedGraph.PathResult<Anchor> computePulsePath(final Anchor source, final int frequency) {
		return graph.findShortestPath(source, a -> a.getRole() == AnchorRole.RECEIVER && a.getBand().accepts(frequency));
	}
}
