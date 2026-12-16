package me.lenjoy.echoloom.structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public final class BinaryMinHeap<T> {
	private final Comparator<T> comparator;

	private final List<T> heap = new ArrayList<>();

	public void push(@NonNull final T item) {
		heap.add(item);
		int i = heap.size() - 1;

		while (i > 0 && comparator.compare(heap.get(Math.floorDiv(i - 1, 2)), item) > 0) {
			final int parent = Math.floorDiv(i - 1, 2);

			heap.set(i, heap.get(parent));
			heap.set(parent, item);
			i = parent;
		}
	}

	public T pop() {
		if (heap.isEmpty())
			throw new IllegalStateException("Heap is empty");

		final T min = heap.getFirst();
		if (heap.size() == 1) {
			heap.removeLast();
			return min;
		}

		final T last = heap.removeLast();
		heap.set(0, last);

		int i = 0;
		while (true) {
			final int left = 2 * i + 1;
			final int right = 2 * i + 2;
			int smallest = i;

			if (left < heap.size() && comparator.compare(heap.get(left), heap.get(smallest)) < 0) {
				smallest = left;
			}
			if (right < heap.size() && comparator.compare(heap.get(right), heap.get(smallest)) < 0) {
				smallest = right;
			}

			if (smallest == i) {
				break;
			}

			final T temp = heap.get(i);
			heap.set(i, heap.get(smallest));
			heap.set(smallest, temp);
			i = smallest;
		}

		return min;
	}

	public T peekMinimum() {
		if (heap.isEmpty())
			throw new IllegalStateException("Heap is empty");

		return heap.getFirst();
	}

	public int size() {
		return heap.size();
	}

	public void clear() {
		heap.clear();
	}

	@Override
	public String toString() {
		final StringBuilder builder = new StringBuilder("BinaryMinHeap{[");
		for (int i = 0; i < heap.size(); i++) {
			if (i > 0)
				builder.append(", ");

			builder.append(heap.get(i));
		}
		builder.append("]}");
		return builder.toString();
	}
}
