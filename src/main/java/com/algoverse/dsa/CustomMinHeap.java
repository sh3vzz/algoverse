package com.algoverse.dsa;

import java.util.Comparator;
import java.util.NoSuchElementException;

/**
 * Binary min-heap priority queue ordered by a supplied {@link Comparator}.
 * <p>
 * Used in AlgoVerse for Dijkstra's shortest-path solver (#7 Bridge Crossing at Night).
 * O(log n) insert and extractMin; O(1) peek.
 */
public class CustomMinHeap<T> {
    private final CustomArrayList<T> heap;
    private final Comparator<T> comparator;

    /** Constructs an empty min-heap with the given comparator (smaller values come first). O(1) time. */
    public CustomMinHeap(Comparator<T> comparator) {
        this.heap = new CustomArrayList<>();
        this.comparator = comparator;
    }

    /** Inserts an element into the min-heap. O(log n) time. */
    public void insert(T value) {
        heap.add(value);
        siftUp(heap.size() - 1);
    }

    /** Removes and returns the minimum element. O(log n) time. */
    public T extractMin() {
        if (heap.isEmpty()) {
            throw new NoSuchElementException("MinHeap is empty");
        }
        T min = heap.get(0);
        int lastIdx = heap.size() - 1;
        T last = heap.remove(lastIdx);
        if (!heap.isEmpty()) {
            heap.set(0, last);
            siftDown(0);
        }
        return min;
    }

    /** Returns the minimum element without removing it. O(1) time. */
    public T peek() {
        if (heap.isEmpty()) {
            throw new NoSuchElementException("MinHeap is empty");
        }
        return heap.get(0);
    }

    /** Returns the number of elements in the heap. O(1) time. */
    public int size() {
        return heap.size();
    }

    /** Returns true if empty. O(1) time. */
    public boolean isEmpty() {
        return heap.isEmpty();
    }

    private void siftUp(int idx) {
        while (idx > 0) {
            int parent = (idx - 1) >>> 1;
            if (comparator.compare(heap.get(idx), heap.get(parent)) < 0) {
                swap(idx, parent);
                idx = parent;
            } else {
                break;
            }
        }
    }

    private void siftDown(int idx) {
        int n = heap.size();
        while (true) {
            int left = (idx << 1) + 1;
            int right = left + 1;
            int smallest = idx;
            if (left < n && comparator.compare(heap.get(left), heap.get(smallest)) < 0) {
                smallest = left;
            }
            if (right < n && comparator.compare(heap.get(right), heap.get(smallest)) < 0) {
                smallest = right;
            }
            if (smallest == idx) {
                break;
            }
            swap(idx, smallest);
            idx = smallest;
        }
    }

    private void swap(int i, int j) {
        T tmp = heap.get(i);
        heap.set(i, heap.get(j));
        heap.set(j, tmp);
    }
}
