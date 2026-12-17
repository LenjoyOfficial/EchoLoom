package me.lenjoy.echoloom.structure;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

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

	public void rebuildComponents(final Collection<T> collection, final Function<T, Collection<T>> neigborProvider) {
		int oldSetCount = 0;
		final Set<T> members = new HashSet<>();

		for (final T item : collection) {
			if (members.addAll(getSetElements(item)))
				oldSetCount++;
		}

		if (members.isEmpty())
			return;

		for (final T item : members) {
			parent.put(item, item);
			rank.put(item, 0);
			size.put(item, 1);
			next.put(item, item);
		}

		setCount = setCount - oldSetCount + members.size();

		for (final T u : members) {
			final Collection<T> neighbors = neigborProvider.apply(u);

			if (neighbors != null)
				for (final T v : neighbors) {
					if (members.contains(v))
						unionByRank(u, v);
				}
		}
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
			// New root is the
			final T newRoot = next.get(element);
			T curr = newRoot;

			while (true) {
				parent.put(curr, newRoot);

				final T next = this.next.get(curr);
				if (next.equals(element)) {
					this.next.put(curr, newRoot);
					break;
				}

				curr = next;
			}

			next.remove(element);
			size.put(newRoot, newSize);
			rank.put(newRoot, newSize == 1 ? 0 : 1);
		}

		parent.remove(element);
		rank.remove(element);
		size.remove(element);

		return true;
	}
}
