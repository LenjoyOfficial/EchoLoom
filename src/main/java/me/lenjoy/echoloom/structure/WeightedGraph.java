package me.lenjoy.echoloom.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public final class WeightedGraph<T> {
	private final double minEdgeWeight;
	private final int minDelayTicks;

	private final Map<T, List<Edge<T>>> adjacencyList = new HashMap<>();
	private int size = 0;

	public boolean addVertex(final T vertex) {
		if (adjacencyList.containsKey(vertex))
			return false;

		adjacencyList.put(vertex, new ArrayList<>());
		size++;
		return true;
	}

	public boolean removeVertex(final T vertex) {
		if (!adjacencyList.containsKey(vertex))
			return false;

		adjacencyList.remove(vertex);
		size--;

		for (final List<Edge<T>> edges : adjacencyList.values()) {
			for (int i = 0; i < edges.size(); i++) {
				if (edges.get(i).target.equals(vertex)) {
					edges.remove(i);
					break;
				}
			}
		}

		return true;
	}

	public boolean putEdge(final T from, final T to, double weight, int delayTicks) {
		if (!adjacencyList.containsKey(from) || !adjacencyList.containsKey(to))
			return false;

		weight = Math.max(weight, minEdgeWeight);
		delayTicks = Math.max(delayTicks, minDelayTicks);

		removeEdge(from, to);
		adjacencyList.get(from).add(new Edge<>(to, weight, delayTicks));
		adjacencyList.get(to).add(new Edge<>(from, weight, delayTicks));
		return true;
	}

	public boolean removeEdge(final T from, final T to) {
		if (!adjacencyList.containsKey(from) || !adjacencyList.containsKey(to))
			return false;

		final Iterator<Edge<T>> iter = adjacencyList.get(from).iterator();
		while (iter.hasNext()) {
			if (iter.next().target.equals(to)) {
				iter.remove();

				final Iterator<Edge<T>> toIter = adjacencyList.get(to).iterator();
				while (toIter.hasNext()) {
					if (toIter.next().target.equals(from)) {
						toIter.remove();
						break;
					}
				}

				return true;
			}
		}

		return false;
	}

	public boolean hasVertex(final T vertex) {
		return adjacencyList.containsKey(vertex);
	}

	public @Nullable Edge<T> getEdge(final T from, final T to) {
		if (adjacencyList.containsKey(from))
			for (final Edge<T> edge : adjacencyList.get(from)) {
				if (edge.target.equals(to))
					return edge;
			}

		return null;
	}

	public boolean hasEdge(final T from, final T to) {
		return getEdge(from, to) != null;
	}

	public List<T> getVertices() {
		return List.copyOf(adjacencyList.keySet());
	}

	public List<T> getNeighbors(final T vertex) {
		final List<T> neighbors = new ArrayList<>();
		if (adjacencyList.containsKey(vertex))
			for (final Edge<T> edge : adjacencyList.get(vertex)) {
				neighbors.add(edge.target);
			}

		return neighbors;
	}

	public PathResult<T> findShortestPath(final T from, final @NonNull Predicate<T> condition) {
		// Dijkstra's algorithm using BinaryMinHeap
		if (!adjacencyList.containsKey(from))
			throw new IllegalArgumentException("Vertex not found in graph: " + from);

		T dest = null;
		final Map<T, Double> best = new HashMap<>();
		final Map<T, T> previousVertex = new HashMap<>();
		final Map<T, Edge<T>> previousEdge = new HashMap<>();
		final BinaryMinHeap<FrontierNode<T>> heap = new BinaryMinHeap<>(Comparator.comparingDouble(n -> n.cost));

		best.put(from, 0.0);
		heap.push(new FrontierNode<>(from, 0.0));
		while (heap.size() > 0) {
			final var curr = heap.pop();
			if (best.get(curr.vertex) < curr.cost)
				continue;

			if (!curr.vertex.equals(from) && condition.test(curr.vertex)) {
				dest = curr.vertex;
				break;
			}

			for (final Edge<T> edge : adjacencyList.get(curr.vertex)) {
				final double cost = curr.cost + edge.weight;

				if (!best.containsKey(edge.target) || cost < best.get(edge.target)) {
					best.put(edge.target, cost);
					previousVertex.put(edge.target, curr.vertex);
					previousEdge.put(edge.target, edge);
					heap.push(new FrontierNode<>(edge.target, cost));
				}
			}
		}

		if (dest == null)
			return null;

		final PathResult<T> result = new PathResult<>(best.get(dest));
		T curr = dest;
		while (true) {
			result.path.add(curr);
			if (curr == from)
				break;

			curr = previousVertex.get(curr);
		}

		Collections.reverse(result.path);
		return result;
	}

	public int size() {
		return size;
	}

	private record FrontierNode<T>(T vertex, double cost) {
	}

	public record Edge<T>(T target, double weight, int delayTicks) {
	}

	@RequiredArgsConstructor
	public static class PathResult<T> {
		public final List<T> path = new ArrayList<>();
		public final double totalCost;
	}
}
