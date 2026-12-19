package com.algoverse.dsa;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Dynamic array implementation replacing {@link java.util.ArrayList} for core AlgoVerse collections.
 * <p>
 * Used across graph adjacency lists, leaderboard buffers, user history, puzzle lists, and room player rosters.
 * Amortized O(1) append, O(1) random access, O(n) insertion/deletion at arbitrary index.
 */
public class CustomArrayList<T> implements Iterable<T> {
    private static final int DEFAULT_CAPACITY = 10;
    private Object[] data;
    private int size;

    /** Constructs an empty list with default capacity 10. O(1) time and space. */
    public CustomArrayList() {
        this.data = new Object[DEFAULT_CAPACITY];
        this.size = 0;
    }

    /** Constructs an empty list with the specified initial capacity. O(n) space. */
    public CustomArrayList(int initialCapacity) {
        if (initialCapacity < 1) {
            initialCapacity = DEFAULT_CAPACITY;
        }
        this.data = new Object[initialCapacity];
        this.size = 0;
    }

    /** Appends an element to the end, doubling capacity when full. Amortized O(1) time. */
    public void add(T value) {
        ensureCapacity(size + 1);
        data[size++] = value;
    }

    /** Inserts an element at the given index, shifting subsequent elements right. O(n) time. */
    public void add(int index, T value) {
        if (index < 0 || index > size) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for size " + size);
        }
        ensureCapacity(size + 1);
        System.arraycopy(data, index, data, index + 1, size - index);
        data[index] = value;
        size++;
    }

    /** Returns the element at the specified index. O(1) time. */
    @SuppressWarnings("unchecked")
    public T get(int index) {
        checkIndex(index);
        return (T) data[index];
    }

    /** Replaces the element at the specified index and returns the old value. O(1) time. */
    @SuppressWarnings("unchecked")
    public T set(int index, T value) {
        checkIndex(index);
        T prev = (T) data[index];
        data[index] = value;
        return prev;
    }

    /** Removes and returns the element at the specified index. O(n) time. */
    @SuppressWarnings("unchecked")
    public T remove(int index) {
        checkIndex(index);
        T prev = (T) data[index];
        int moved = size - index - 1;
        if (moved > 0) {
            System.arraycopy(data, index + 1, data, index, moved);
        }
        data[--size] = null;
        return prev;
    }

    /** Removes the first occurrence of the specified value if present. O(n) time. */
    public boolean removeValue(T value) {
        int idx = indexOf(value);
        if (idx >= 0) {
            remove(idx);
            return true;
        }
        return false;
    }

    /** Returns true if the list contains the specified value. O(n) time. */
    public boolean contains(T value) {
        return indexOf(value) >= 0;
    }

    /** Returns the first index of the specified value, or -1 if absent. O(n) time. */
    public int indexOf(T value) {
        for (int i = 0; i < size; i++) {
            if (Objects.equals(data[i], value)) {
                return i;
            }
        }
        return -1;
    }

    /** Returns the current number of elements. O(1) time. */
    public int size() {
        return size;
    }

    /** Returns true if the list has zero elements. O(1) time. */
    public boolean isEmpty() {
        return size == 0;
    }

    /** Clears all references from the backing array. O(n) time. */
    public void clear() {
        Arrays.fill(data, 0, size, null);
        size = 0;
    }

    /** Returns a shallow copy of this CustomArrayList. O(n) time and space. */
    public CustomArrayList<T> copy() {
        CustomArrayList<T> clone = new CustomArrayList<>(Math.max(DEFAULT_CAPACITY, size));
        for (int i = 0; i < size; i++) {
            clone.add(get(i));
        }
        return clone;
    }

    /** Converts to a standard {@link List} for JSON serialization boundaries. O(n) time and space. */
    public List<T> toList() {
        List<T> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(get(i));
        }
        return list;
    }

    private void ensureCapacity(int minCapacity) {
        if (minCapacity > data.length) {
            int nextCap = Math.max(minCapacity, data.length * 2);
            data = Arrays.copyOf(data, nextCap);
        }
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for size " + size);
        }
    }

    @Override
    public Iterator<T> iterator() {
        return new Iterator<T>() {
            private int cursor = 0;

            @Override
            public boolean hasNext() {
                return cursor < size;
            }

            @Override
            public T next() {
                if (cursor >= size) {
                    throw new NoSuchElementException();
                }
                return get(cursor++);
            }
        };
    }
}
