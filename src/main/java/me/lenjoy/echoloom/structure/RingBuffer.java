package me.lenjoy.echoloom.structure;

public final class RingBuffer<T> {
	private final int capacity;
	private int size = 0;
	private int head = 0;
	private int tail = 0;

	private final T[] buffer;

	public RingBuffer(final int capacity) {
		if (capacity <= 0)
			throw new IllegalArgumentException("Capacity must be greater than 0");

		this.capacity = capacity;
		this.buffer = (T[]) new Object[capacity];
	}

	public void add(final T element) {
		buffer[tail] = element;
		tail = (tail + 1) % capacity;
		if (size < capacity) {
			size++;
		} else {
			head = (head + 1) % capacity; // Overwrite the oldest element
		}
	}

	public T get(final int index) {
		if (index < 0 || index >= size) {
			throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
		}
		return buffer[(head + index) % capacity];
	}

	public int size() {
		return size;
	}

	public int capacity() {
		return capacity;
	}

	public T getNewestFirst() {
		if (size == 0)
			throw new IllegalStateException("RingBuffer is empty");

		return buffer[(tail - 1 + capacity) % capacity];
	}

	public void clear() {
		size = 0;
		head = 0;
		tail = 0;

		for (int i = 0; i < capacity; i++) {
			buffer[i] = null;
		}
	}

	@Override
	public String toString() {
		final StringBuilder sb = new StringBuilder("RingBuffer{capacity=" + capacity + ",[");
		for (int i = 0; i < size; i++) {
			if (i > 0) {
				sb.append(", ");
			}
			sb.append(get(i));
		}
		sb.append("]}");
		return sb.toString();
	}
}
