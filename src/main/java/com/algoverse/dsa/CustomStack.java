package com.algoverse.dsa;

import java.util.EmptyStackException;

/**
 * LIFO stack backed by {@link CustomArrayList}.
 * <p>
 * Used in Hierholzer's Eulerian circuit/path solver (#28 Figure Tracing)
 * and backtracking DFS solvers (#27 The Icosian Game, #29 Magic Square Revisited).
 */
public class CustomStack<T> {
    private final CustomArrayList<T> list;

    /** Constructs an empty stack. O(1) time. */
    public CustomStack() {
        this.list = new CustomArrayList<>();
    }

    /** Pushes an item onto the top of the stack. Amortized O(1) time. */
    public void push(T value) {
        list.add(value);
    }

    /** Pops and returns the top item. O(1) time. */
    public T pop() {
        if (list.isEmpty()) {
            throw new EmptyStackException();
        }
        return list.remove(list.size() - 1);
    }

    /** Returns the top item without removing it. O(1) time. */
    public T peek() {
        if (list.isEmpty()) {
            throw new EmptyStackException();
        }
        return list.get(list.size() - 1);
    }

    /** Returns the number of elements on the stack. O(1) time. */
    public int size() {
        return list.size();
    }

    /** Returns true if the stack is empty. O(1) time. */
    public boolean isEmpty() {
        return list.isEmpty();
    }

    /** Clears all elements from the stack. O(n) time. */
    public void clear() {
        list.clear();
    }
}
