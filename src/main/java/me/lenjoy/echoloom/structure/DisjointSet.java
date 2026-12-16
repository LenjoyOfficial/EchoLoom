package me.lenjoy.echoloom.structure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class DisjointSet<T> {
	private final Map<T, T> parent = new HashMap<>();
	private final Map<T, Integer> rank = new HashMap<>();
	private final Map<T, Integer> size = new HashMap<>();
	private final Map<T, T> next = new HashMap<>();
	private int setCount = 0;

	public boolean makeSet(final T element) {
		if (parent.containsKey(element))
			return false;

		parent.put(element, element);
		rank.put(element, 0);
		size.put(element, 1);
		next.put(element, element);
		setCount++;
		return true;
	}

	public T findRoot(final T element) {
		if (!parent.containsKey(element))
			return null;

		T root = element;
		while (!root.equals(parent.get(root)))
			root = parent.get(root);

		T current = element;
		while (!current.equals(root)) {
			final T next = parent.get(current);
			parent.put(current, root);
			current = next;
		}

		return root;
	}

	public boolean unionBySize(final T x, final T y) {
		if (!parent.containsKey(x) || !parent.containsKey(y))
			return false;

		T rootX = findRoot(x);
		T rootY = findRoot(y);

		if (Objects.equals(rootX, rootY))
			return false;

		if (size.get(rootX) < size.get(rootY)) {
			final T temp = rootX;
			rootX = rootY;
			rootY = temp;
		}

		parent.put(rootY, rootX);
		size.put(rootX, size.get(rootX) + size.get(rootY));

		if (Objects.equals(rank.get(rootX), rank.get(rootY)))
			rank.put(rootX, Math.max(rank.get(rootX), rank.get(rootY) + 1));

		spliceRings(rootX, rootY);
		setCount--;
		return true;
	}

	public boolean unionByRank(final T x, final T y) {
		if (!parent.containsKey(x) || !parent.containsKey(y))
			return false;

		T rootX = findRoot(x);
		T rootY = findRoot(y);

		if (Objects.equals(rootX, rootY))
			return false;

		if (rank.get(rootX) < rank.get(rootY)) {
			final T temp = rootX;
			rootX = rootY;
			rootY = temp;
		}

		parent.put(rootY, rootX);
		size.put(rootX, size.get(rootX) + size.get(rootY));

		if (Objects.equals(rank.get(rootX), rank.get(rootY)))
			rank.put(rootX, rank.get(rootX) + 1);

		spliceRings(rootX, rootY);
		setCount--;
		return true;
	}

	private void spliceRings(final T a, final T b) {
		final T temp = next.get(a);
		next.put(a, next.get(b));
		next.put(b, temp);
	}

	public boolean contains(final T element) {
		return parent.containsKey(element);
	}

	public boolean areConnected(final T a, final T b) {
		if (!parent.containsKey(a) || !parent.containsKey(b))
			return false;

		return findRoot(a).equals(findRoot(b));
	}

	public int getSetSize(final T element) {
		if (!parent.containsKey(element))
			throw new IllegalArgumentException("This DisjointSet does not contain element " + element);

		return size.get(findRoot(element));
	}

	public List<T> getSetElements(final T element) {
		if (!parent.containsKey(element))
			throw new IllegalArgumentException("This DisjointSet does not contain element " + element);

		final var list = new ArrayList<T>();
		T curr = element;
		do {
			list.add(curr);
			curr = next.get(curr);
		} while (!curr.equals(element));

		return list;
	}

	public boolean removeElement(final T element) {
		if (!parent.containsKey(element))
			return false;

		final T root = findRoot(element);
		final int newSize = size.get(root) - 1;
		size.put(root, newSize);

		if (newSize == 0) {
			parent.remove(root);
			rank.remove(root);
			size.remove(root);
			next.remove(root);
			setCount--;
		} else {
			T prev = element;
			while (!next.get(prev).equals(element)) {
				prev = next.get(prev);
			}
			next.put(prev, next.get(element));
			next.remove(element);
		}

		parent.remove(element);
		rank.remove(element);
		size.remove(element);

		return true;
	}
}
