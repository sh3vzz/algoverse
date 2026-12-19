package com.algoverse.dsa;

import java.util.Comparator;
import java.util.NoSuchElementException;

/**
 * Binary max-heap priority queue ordered by a supplied {@link Comparator}.
 * <p>
 * Used in AlgoVerse for global Top-K leaderboards, per-puzzle leaderboards,
 * and live #1 leading player extraction in multiplayer rooms.
 * O(log n) insert and extractMax; O(1) peek; O(k log n) topK.
 */
public class CustomMaxHeap<T> {
    private final CustomArrayList<T> heap;
    private final Comparator<T> comparator;

    /** Constructs an empty max-heap with the given comparator (higher values come first). O(1) time. */
    public CustomMaxHeap(Comparator<T> comparator) {
        this.heap = new CustomArrayList<>();
        this.comparator = comparator;
    }

    /** Inserts an element into the heap. O(log n) time. */
    public void insert(T value) {
        heap.add(value);
        siftUp(heap.size() - 1);
    }

    /** Removes and returns the maximum element according to comparator. O(log n) time. */
    public T extractMax() {
        if (heap.isEmpty()) {
            throw new NoSuchElementException("MaxHeap is empty");
        }
        T max = heap.get(0);
        int lastIdx = heap.size() - 1;
        T last = heap.remove(lastIdx);
        if (!heap.isEmpty()) {
            heap.set(0, last);
            siftDown(0);
        }
        return max;
    }

    /** Returns the maximum element without removing it. O(1) time. */
    public T peek() {
        if (heap.isEmpty()) {
            throw new NoSuchElementException("MaxHeap is empty");
        }
        return heap.get(0);
    }

    /**
     * Extracts up to k highest-priority elements in descending order without mutating this heap.
     * O(n + k log n) time, O(n) space.
     */
    public CustomArrayList<T> topK(int k) {
        CustomMaxHeap<T> copy = new CustomMaxHeap<>(comparator);
        for (int i = 0; i < heap.size(); i++) {
            copy.heap.add(heap.get(i));
        }
        CustomArrayList<T> result = new CustomArrayList<>(Math.max(1, Math.min(k, heap.size())));
        int limit = Math.min(k, copy.size());
        for (int i = 0; i < limit; i++) {
            result.add(copy.extractMax());
        }
        return result;
    }

    /** Returns the number of items in the heap. O(1) time. */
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
            if (comparator.compare(heap.get(idx), heap.get(parent)) > 0) {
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
            int largest = idx;
            if (left < n && comparator.compare(heap.get(left), heap.get(largest)) > 0) {
                largest = left;
            }
            if (right < n && comparator.compare(heap.get(right), heap.get(largest)) > 0) {
                largest = right;
            }
            if (largest == idx) {
                break;
            }
            swap(idx, largest);
            idx = largest;
        }
    }

    private void swap(int i, int j) {
        T tmp = heap.get(i);
        heap.set(i, heap.get(j));
        heap.set(j, tmp);
    }
}
