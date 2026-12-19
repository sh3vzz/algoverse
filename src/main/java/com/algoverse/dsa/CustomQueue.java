package com.algoverse.dsa;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Circular-array FIFO queue with automatic resizing and front-to-back rotation.
 * <p>
 * Used in:
 * <ul>
 *   <li>BFS shortest-path solvers (#1 Wolf-Goat-Cabbage, #4 Ferrying Soldiers, #17 King's Reach, graph BFS)</li>
 *   <li>Multiplayer skip-and-return-at-end puzzle queue for each room player</li>
 *   <li>Bounded room chat message buffer</li>
 * </ul>
 */
public class CustomQueue<T> {
    private static final int DEFAULT_CAPACITY = 16;
    private Object[] data;
    private int head;
    private int tail;
    private int size;

    /** Constructs an empty queue. O(1) time. */
    public CustomQueue() {
        this.data = new Object[DEFAULT_CAPACITY];
        this.head = 0;
        this.tail = 0;
        this.size = 0;
    }

    /** Appends an element to the back of the queue. Amortized O(1) time. */
    public void enqueue(T value) {
        if (size == data.length) {
            grow();
        }
        data[tail] = value;
        tail = (tail + 1) % data.length;
        size++;
    }

    /** Removes and returns the front element. O(1) time. */
    @SuppressWarnings("unchecked")
    public T dequeue() {
        if (size == 0) {
            throw new NoSuchElementException("Queue is empty");
        }
        T val = (T) data[head];
        data[head] = null;
        head = (head + 1) % data.length;
        size--;
        return val;
    }

    /** Returns the front element without removing it. O(1) time. */
    @SuppressWarnings("unchecked")
    public T peek() {
        if (size == 0) {
            throw new NoSuchElementException("Queue is empty");
        }
        return (T) data[head];
    }

    /**
     * Rotates the front element to the back of the queue in O(1) time.
     * Powers the multiplayer "skip puzzle and complete it at the end" mechanic.
     */
    public T moveFrontToBack() {
        if (size == 0) {
            throw new NoSuchElementException("Queue is empty");
        }
        if (size == 1) {
            return peek();
        }
        T front = dequeue();
        enqueue(front);
        return front;
    }

    /** Removes the first matching element while preserving FIFO order of remaining items. O(n) time. */
    @SuppressWarnings("unchecked")
    public boolean remove(T target) {
        if (size == 0) {
            return false;
        }
        boolean removed = false;
        int n = size;
        for (int i = 0; i < n; i++) {
            T cur = dequeue();
            if (!removed && Objects.equals(cur, target)) {
                removed = true;
            } else {
                enqueue(cur);
            }
        }
        return removed;
    }

    /** Returns the number of elements in the queue. O(1) time. */
    public int size() {
        return size;
    }

    /** Returns true if the queue has no elements. O(1) time. */
    public boolean isEmpty() {
        return size == 0;
    }

    /** Clears all elements. O(n) time. */
    public void clear() {
        for (int i = 0; i < size; i++) {
            data[(head + i) % data.length] = null;
        }
        head = 0;
        tail = 0;
        size = 0;
    }

    /** Exports queue elements from front to back as a standard list. O(n) time and space. */
    @SuppressWarnings("unchecked")
    public List<T> toList() {
        List<T> result = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            result.add((T) data[(head + i) % data.length]);
        }
        return result;
    }

    private void grow() {
        int nextCap = data.length * 2;
        Object[] next = new Object[nextCap];
        for (int i = 0; i < size; i++) {
            next[i] = data[(head + i) % data.length];
        }
        data = next;
        head = 0;
        tail = size;
    }
}
