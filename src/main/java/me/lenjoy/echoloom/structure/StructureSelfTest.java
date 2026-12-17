package me.lenjoy.echoloom.structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class StructureSelfTest {

	private StructureSelfTest() {
	}

	public static void main(final String[] args) {
		runAll();
		System.out.println("All EchoLoom data structure self-tests passed.");
	}

	public static void runAll() {
		final List<String> failures = new ArrayList<>();

		runSuite("BlockKey", StructureSelfTest::testBlockKey, failures);
		runSuite("SpatialHashGrid", StructureSelfTest::testSpatialHashGrid, failures);
		runSuite("RingBuffer", StructureSelfTest::testRingBuffer, failures);
		runSuite("DisjointSet", StructureSelfTest::testDisjointSet, failures);
		runSuite("DisjointSet.rebuildComponents", StructureSelfTest::testDisjointSetRebuildComponents, failures);
		runSuite("BinaryMinHeap", StructureSelfTest::testBinaryMinHeap, failures);
		runSuite("WeightedGraph", StructureSelfTest::testWeightedGraph, failures);

		if (!failures.isEmpty()) {
			final StringBuilder report = new StringBuilder("StructureSelfTest failed (" + failures.size() + " issue(s)):\n");
			for (final String failure : failures) {
				report.append(" - ").append(failure).append('\n');
			}
			throw new AssertionError(report.toString());
		}
	}

	private static void runSuite(final String name, final Runnable suite, final List<String> failures) {
		try {
			suite.run();
		} catch (final Throwable t) {
			failures.add("[" + name + "] " + t.getClass().getSimpleName() + ": " + t.getMessage());
		}
	}

	public static void testBlockKey() {
		final UUID worldA = UUID.randomUUID();
		final UUID worldB = UUID.randomUUID();

		final BlockKey origin = new BlockKey(worldA, 0, 0, 0);
		final BlockKey p = new BlockKey(worldA, -3, 4, 0);
		final BlockKey otherWorld = new BlockKey(worldB, 0, 0, 0);

		checkClose(25.0, origin.distanceSquared(p), 1e-9, "distanceSquared with negative coords");
		checkClose(5.0, origin.distance(p), 1e-9, "distance 3-4-5 triangle");
		check(Double.isInfinite(origin.distanceSquared(otherWorld)), "different worlds should have infinite distanceSquared");

		final BlockKey far = new BlockKey(worldA, 50_000, 0, 0);
		checkClose(2_500_000_000.0, origin.distanceSquared(far), 1e-3, "large coordinate distanceSquared should not overflow int");
	}

	public static void testSpatialHashGrid() {
		final UUID worldA = UUID.randomUUID();
		final UUID worldB = UUID.randomUUID();
		final SpatialHashGrid<Integer> grid = new SpatialHashGrid<>(16);

		final BlockKey negNear = new BlockKey(worldA, -2, -1, -3);
		final BlockKey posNear = new BlockKey(worldA, 2, 1, 3);
		final BlockKey farSameCellAsPos = new BlockKey(worldA, 15, 15, 15);
		final BlockKey multiCellAway = new BlockKey(worldA, 20, 0, 0);
		final BlockKey otherWorldSamePos = new BlockKey(worldB, -2, -1, -3);

		grid.put(negNear, 1);
		grid.put(posNear, 2);
		grid.put(farSameCellAsPos, 3);
		grid.put(multiCellAway, 4);
		grid.put(otherWorldSamePos, 5);

		// Radius query across negative/positive cell boundary
		final Map<BlockKey, Integer> nearZero = grid.queryRadius(new BlockKey(worldA, 0, 0, 0), 5.0);
		checkEquals(Set.of(1, 2), new HashSet<>(nearZero.values()), "queryRadius across origin cell boundary");

		// Radius query spanning multiple cells
		final Map<BlockKey, Integer> wide = grid.queryRadius(new BlockKey(worldA, 0, 0, 0), 21.0);
		checkEquals(Set.of(1, 2, 4), new HashSet<>(wide.values()), "queryRadius across multiple cells (radius 21)");

		// Radius query in empty space should not throw
		final Map<BlockKey, Integer> empty = grid.queryRadius(new BlockKey(worldA, -500, 64, -500), 10.0);
		check(empty.isEmpty(), "queryRadius in empty area should return empty map");

		// Box query should only include anchors strictly within [min, max], even if other anchors share a cell
		final Map<BlockKey, Integer> box = grid.queryBox(new BlockKey(worldA, -5, -5, -5), new BlockKey(worldA, 5, 5, 5));
		checkEquals(Set.of(1, 2), new HashSet<>(box.values()), "queryBox should exclude anchors outside [min, max] in the same cell");

		expectThrows(IllegalArgumentException.class,
				() -> grid.queryBox(new BlockKey(worldA, 0, 0, 0), new BlockKey(worldB, 5, 5, 5)),
				"queryBox across different worlds");

		// Remove and re-query
		grid.remove(negNear);
		final Map<BlockKey, Integer> afterRemove = grid.queryRadius(new BlockKey(worldA, 0, 0, 0), 5.0);
		checkEquals(Set.of(2), new HashSet<>(afterRemove.values()), "removed anchor should not be returned");

		// Clear
		grid.clear();
		check(grid.queryRadius(new BlockKey(worldA, 0, 0, 0), 50.0).isEmpty(), "grid should be empty after clear()");
	}

	public static void testRingBuffer() {
		expectThrows(IllegalArgumentException.class, () -> new RingBuffer<>(0), "capacity 0 should throw");
		expectThrows(IllegalArgumentException.class, () -> new RingBuffer<>(-3), "negative capacity should throw");

		final RingBuffer<Integer> ring = new RingBuffer<>(4);
		checkEquals(0, ring.size(), "initial size");
		checkEquals(4, ring.capacity(), "capacity");
		expectThrows(IllegalStateException.class, ring::getNewestFirst, "getNewestFirst on empty buffer");
		expectThrows(IndexOutOfBoundsException.class, () -> ring.get(0), "get(0) on empty buffer");

		ring.add(10);
		ring.add(20);
		ring.add(30);
		checkEquals(3, ring.size(), "size before wrap");
		checkEquals(10, ring.get(0), "oldest element before wrap");
		checkEquals(30, ring.getNewestFirst(), "newest element before wrap");

		// Fill and wrap around
		ring.add(40);
		ring.add(50);
		ring.add(60);
		checkEquals(4, ring.size(), "size capped at capacity after wrap");
		checkEquals(30, ring.get(0), "oldest element after wrap");
		checkEquals(40, ring.get(1), "second element after wrap");
		checkEquals(50, ring.get(2), "third element after wrap");
		checkEquals(60, ring.get(3), "fourth element after wrap");
		checkEquals(60, ring.getNewestFirst(), "newest element after wrap");
		check(ring.toString().contains("[30, 40, 50, 60]"), "toString should print logical order after wrap: " + ring);

		ring.clear();
		checkEquals(0, ring.size(), "size after clear");
		ring.add(99);
		checkEquals(1, ring.size(), "size after reuse");
		checkEquals(99, ring.get(0), "element after reuse");
		checkEquals(99, ring.getNewestFirst(), "newest after reuse");
	}

	public static void testDisjointSet() {
		final DisjointSet<Integer> ds = new DisjointSet<>();

		for (int i = 1; i <= 6; i++) {
			check(ds.makeSet(i), "makeSet(" + i + ") should return true");
		}
		check(!ds.makeSet(1), "duplicate makeSet should return false");
		check(ds.contains(1), "contains existing element");
		check(!ds.contains(99), "contains missing element");
		checkEquals(null, ds.findRoot(99), "findRoot on missing element");
		check(!ds.areConnected(1, 2), "distinct sets initially disconnected");
		check(!ds.areConnected(1, 99), "missing element disconnected");
		checkEquals(1, ds.getSetSize(1), "singleton set size");
		checkEquals(Set.of(1), new HashSet<>(ds.getSetElements(1)), "singleton set elements");

		// Merge using unionBySize across multi-element sets
		check(ds.unionBySize(1, 2), "unionBySize(1, 2)");
		check(ds.unionBySize(3, 4), "unionBySize(3, 4)");
		check(ds.unionBySize(2, 3), "unionBySize(2, 3)");
		check(!ds.unionBySize(1, 4), "redundant unionBySize should return false");
		check(ds.areConnected(1, 4), "1 and 4 should be connected");
		checkEquals(4, ds.getSetSize(1), "merged set size");
		checkEquals(Set.of(1, 2, 3, 4), new HashSet<>(ds.getSetElements(4)), "merged set elements via circular ring");

		// Merge using unionByRank
		check(ds.unionByRank(5, 6), "unionByRank(5, 6)");
		check(!ds.areConnected(1, 5), "separate clusters should not be connected");
		checkEquals(Set.of(5, 6), new HashSet<>(ds.getSetElements(6)), "rank-merged set elements");

		check(ds.unionByRank(1, 6), "unionByRank(1, 6)");
		checkEquals(6, ds.getSetSize(5), "all 6 merged");
		checkEquals(Set.of(1, 2, 3, 4, 5, 6), new HashSet<>(ds.getSetElements(3)), "all 6 elements reachable in ring");

		// Missing element guards
		check(!ds.unionBySize(1, 99), "unionBySize with missing element should return false");
		check(!ds.unionByRank(99, 1), "unionByRank with missing element should return false");
		expectThrows(IllegalArgumentException.class, () -> ds.getSetSize(99), "getSetSize on missing element");
		expectThrows(IllegalArgumentException.class, () -> ds.getSetElements(99), "getSetElements on missing element");
	}

	public static void testDisjointSetRebuildComponents() {
		// 1. Severing a bridge edge splits one cluster into two without affecting unrelated clusters
		final DisjointSet<Integer> ds = new DisjointSet<>();
		final WeightedGraph<Integer> graph = new WeightedGraph<>(1, 2);
		for (int i = 1; i <= 6; i++) {
			ds.makeSet(i);
			graph.addVertex(i);
		}

		// Cluster A: 1 - 2 - 3 - 4, Cluster B: 5 - 6
		graph.putEdge(1, 2, 1.0, 2);
		graph.putEdge(2, 3, 1.0, 2);
		graph.putEdge(3, 4, 1.0, 2);
		graph.putEdge(5, 6, 1.0, 2);
		ds.unionBySize(1, 2);
		ds.unionBySize(2, 3);
		ds.unionBySize(3, 4);
		ds.unionBySize(5, 6);

		graph.removeEdge(2, 3);
		ds.rebuildComponents(List.of(2, 3), graph::getNeighbors);

		check(ds.areConnected(1, 2), "1 and 2 should stay connected after severing 2-3");
		check(ds.areConnected(3, 4), "3 and 4 should stay connected after severing 2-3");
		check(!ds.areConnected(2, 3), "2 and 3 should be disconnected after severing bridge 2-3");
		checkEquals(2, ds.getSetSize(1), "split cluster {1,2} size");
		checkEquals(2, ds.getSetSize(3), "split cluster {3,4} size");
		checkEquals(Set.of(1, 2), new HashSet<>(ds.getSetElements(1)), "split cluster {1,2} elements");
		checkEquals(Set.of(3, 4), new HashSet<>(ds.getSetElements(4)), "split cluster {3,4} elements");
		check(ds.areConnected(5, 6), "unrelated cluster {5,6} should remain connected");
		checkEquals(2, ds.getSetSize(5), "unrelated cluster {5,6} size unchanged");
		checkEquals(Set.of(5, 6), new HashSet<>(ds.getSetElements(6)), "unrelated cluster {5,6} elements unchanged");

		// 2. Severing a non-bridge edge in a cycle keeps the cluster intact
		final DisjointSet<Integer> cycleDs = new DisjointSet<>();
		final WeightedGraph<Integer> cycleGraph = new WeightedGraph<>(1, 2);
		for (int i = 1; i <= 4; i++) {
			cycleDs.makeSet(i);
			cycleGraph.addVertex(i);
		}
		cycleGraph.putEdge(1, 2, 1.0, 2);
		cycleGraph.putEdge(2, 3, 1.0, 2);
		cycleGraph.putEdge(3, 4, 1.0, 2);
		cycleGraph.putEdge(4, 1, 1.0, 2);
		cycleDs.unionByRank(1, 2);
		cycleDs.unionByRank(2, 3);
		cycleDs.unionByRank(3, 4);

		cycleGraph.removeEdge(2, 3);
		cycleDs.rebuildComponents(List.of(2), cycleGraph::getNeighbors);

		check(cycleDs.areConnected(2, 3), "cycle remains connected via alternate path 2-1-4-3");
		checkEquals(4, cycleDs.getSetSize(1), "cycle cluster size remains 4");
		checkEquals(Set.of(1, 2, 3, 4), new HashSet<>(cycleDs.getSetElements(3)), "all 4 elements remain in ring");

		// 3. Removing a bridge vertex (removeElement + rebuildComponents) splits neighbors into singletons
		final DisjointSet<Integer> bridgeDs = new DisjointSet<>();
		final WeightedGraph<Integer> bridgeGraph = new WeightedGraph<>(1, 2);
		for (int i = 1; i <= 3; i++) {
			bridgeDs.makeSet(i);
			bridgeGraph.addVertex(i);
		}
		bridgeGraph.putEdge(1, 2, 1.0, 2);
		bridgeGraph.putEdge(2, 3, 1.0, 2);
		bridgeDs.unionBySize(1, 2);
		bridgeDs.unionBySize(2, 3);

		bridgeGraph.removeVertex(2);
		check(bridgeDs.removeElement(2), "removeElement on bridge node 2");
		bridgeDs.rebuildComponents(List.of(1, 3), bridgeGraph::getNeighbors);

		check(!bridgeDs.contains(2), "removed bridge node 2 should not exist");
		check(!bridgeDs.areConnected(1, 3), "1 and 3 should be disconnected after bridge removal");
		checkEquals(1, bridgeDs.getSetSize(1), "isolated node 1 size");
		checkEquals(1, bridgeDs.getSetSize(3), "isolated node 3 size");
		checkEquals(Set.of(1), new HashSet<>(bridgeDs.getSetElements(1)), "isolated node 1 elements");
		checkEquals(Set.of(3), new HashSet<>(bridgeDs.getSetElements(3)), "isolated node 3 elements");

		// 4. Empty collection and null-returning neighborProvider are handled safely
		ds.rebuildComponents(List.of(), graph::getNeighbors);
		checkEquals(Set.of(1, 2), new HashSet<>(ds.getSetElements(1)), "empty rebuild leaves sets unchanged");

		ds.rebuildComponents(List.of(1), node -> null);
		check(!ds.areConnected(1, 2), "null neighborProvider isolates all members of rebuilt component");
		checkEquals(1, ds.getSetSize(1), "isolated node 1 size after null neighbors");
		checkEquals(1, ds.getSetSize(2), "isolated node 2 size after null neighbors");
	}

	public static void testBinaryMinHeap() {
		final BinaryMinHeap<Integer> heap = new BinaryMinHeap<>(Comparator.comparingInt(Integer::intValue));
		checkEquals(0, heap.size(), "initial heap size");
		expectThrows(IllegalStateException.class, heap::pop, "pop on empty heap");
		expectThrows(IllegalStateException.class, heap::peekMinimum, "peekMinimum on empty heap");

		final List<Integer> input = List.of(15, 3, -2, 8, 3, 1, 20, 0, -2, 7);
		for (final int value : input) {
			heap.push(value);
		}
		checkEquals(input.size(), heap.size(), "heap size after pushes");
		checkEquals(-2, heap.peekMinimum(), "peekMinimum returns smallest element");

		final List<Integer> popped = new ArrayList<>();
		while (heap.size() > 0) {
			popped.add(heap.pop());
		}
		checkEquals(List.of(-2, -2, 0, 1, 3, 3, 7, 8, 15, 20), popped, "heap pops in ascending sorted order");

		heap.push(42);
		heap.push(12);
		heap.clear();
		checkEquals(0, heap.size(), "heap size after clear");
	}

	public static void testWeightedGraph() {
		final WeightedGraph<String> graph = new WeightedGraph<>(1, 2);

		check(graph.addVertex("A"), "addVertex A");
		check(!graph.addVertex("A"), "duplicate addVertex A returns false");
		graph.addVertex("B");
		graph.addVertex("C");
		graph.addVertex("D");
		graph.addVertex("E");
		checkEquals(5, graph.size(), "graph vertex count");
		check(graph.hasVertex("A"), "hasVertex A");
		check(!graph.hasVertex("Z"), "hasVertex Z");

		// Build diamond + direct expensive edge: A-D (10) vs A-B (2) -> B-C (2) -> C-D (2) = 6
		check(graph.putEdge("A", "D", 10.0, 4), "putEdge A-D");
		check(graph.putEdge("A", "B", 2.0, 2), "putEdge A-B");
		check(graph.putEdge("B", "C", 2.0, 2), "putEdge B-C");
		check(graph.putEdge("C", "D", 2.0, 2), "putEdge C-D");
		// Negative/zero weight should be clamped to minEdgeWeight (1)
		check(graph.putEdge("A", "B", -5.0, 0), "putEdge updates and clamps A-B");

		check(graph.hasEdge("A", "B") && graph.hasEdge("B", "A"), "undirected edge A-B");
		checkEquals(Set.of("B", "D"), new HashSet<>(graph.getNeighbors("A")), "neighbors of A");

		// Shortest path from A to D should be A -> B -> C -> D with cost 1 + 2 + 2 = 5
		final WeightedGraph.PathResult<String> result = graph.findShortestPath("A", v -> v.equals("D"));
		check(result != null, "path from A to D should exist");
		checkClose(5.0, result.totalCost, 1e-9, "shortest path cost A -> B -> C -> D");
		checkEquals(List.of("A", "B", "C", "D"), result.path, "shortest path vertices in forward order");

		// Unreachable vertex E
		final WeightedGraph.PathResult<String> unreachable = graph.findShortestPath("A", v -> v.equals("E"));
		checkEquals(null, unreachable, "unreachable target should return null");

		// Unknown start vertex
		expectThrows(IllegalArgumentException.class, () -> graph.findShortestPath("Z", v -> true), "unknown start vertex");

		// Remove edge & reroute onto direct edge A -> D (cost 10)
		check(graph.removeEdge("B", "C"), "removeEdge B-C");
		check(!graph.hasEdge("B", "C") && !graph.hasEdge("C", "B"), "removed edge should not exist");
		final WeightedGraph.PathResult<String> rerouted = graph.findShortestPath("A", v -> v.equals("D"));
		check(rerouted != null, "rerouted path A -> D should exist");
		checkClose(10.0, rerouted.totalCost, 1e-9, "rerouted path cost");
		checkEquals(List.of("A", "D"), rerouted.path, "rerouted path vertices");

		// Remove vertex D
		check(graph.removeVertex("D"), "removeVertex D");
		checkEquals(4, graph.size(), "graph size after removeVertex");
		check(!graph.hasVertex("D"), "removed vertex should not exist");
		checkEquals(Set.of("B"), new HashSet<>(graph.getNeighbors("A")), "incident edge to removed vertex should be cleaned up");
	}

	private static void check(final boolean condition, final String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static void checkEquals(final Object expected, final Object actual, final String message) {
		if (expected == null ? actual != null : !expected.equals(actual)) {
			throw new AssertionError(message + " (expected: " + expected + ", actual: " + actual + ")");
		}
	}

	private static void checkClose(final double expected, final double actual, final double epsilon, final String message) {
		if (Math.abs(expected - actual) > epsilon) {
			throw new AssertionError(message + " (expected: " + expected + ", actual: " + actual + ")");
		}
	}

	private static void expectThrows(final Class<? extends Throwable> expectedType, final Runnable action, final String message) {
		try {
			action.run();
		} catch (final Throwable t) {
			if (expectedType.isInstance(t)) {
				return;
			}
			throw new AssertionError(message + " (expected " + expectedType.getSimpleName() + ", got " + t.getClass().getSimpleName() + ")");
		}
		throw new AssertionError(message + " (expected " + expectedType.getSimpleName() + " to be thrown)");
	}
}
