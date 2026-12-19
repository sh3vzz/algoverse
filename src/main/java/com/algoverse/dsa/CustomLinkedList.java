package com.algoverse.dsa;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Doubly-linked list implementation supporting O(1) insertion and removal at both ends.
 * <p>
 * Used in AlgoVerse for each user's bounded recent-activity feed and ordered solve logs.
 */
public class CustomLinkedList<T> implements Iterable<T> {
    private static final class Node<T> {
        T value;
        Node<T> prev;
        Node<T> next;

        Node(T value) {
            this.value = value;
        }
    }

    private Node<T> head;
    private Node<T> tail;
    private int size;

    /** Constructs an empty doubly-linked list. O(1) time. */
    public CustomLinkedList() {
        this.head = null;
        this.tail = null;
        this.size = 0;
    }

    /** Inserts an element at the front of the list. O(1) time. */
    public void addFirst(T value) {
        Node<T> node = new Node<>(value);
        if (head == null) {
            head = tail = node;
        } else {
            node.next = head;
            head.prev = node;
            head = node;
        }
        size++;
    }

    /** Inserts an element at the back of the list. O(1) time. */
    public void addLast(T value) {
        Node<T> node = new Node<>(value);
        if (tail == null) {
            head = tail = node;
        } else {
            tail.next = node;
            node.prev = tail;
            tail = node;
        }
        size++;
    }

    /** Removes and returns the front element. O(1) time. */
    public T removeFirst() {
        if (head == null) {
            throw new NoSuchElementException("List is empty");
        }
        T val = head.value;
        head = head.next;
        if (head == null) {
            tail = null;
        } else {
            head.prev = null;
        }
        size--;
        return val;
    }

    /** Removes and returns the back element. O(1) time. */
    public T removeLast() {
        if (tail == null) {
            throw new NoSuchElementException("List is empty");
        }
        T val = tail.value;
        tail = tail.prev;
        if (tail == null) {
            head = null;
        } else {
            tail.next = null;
        }
        size--;
        return val;
    }

    /** Returns the front element without removing it. O(1) time. */
    public T peekFirst() {
        if (head == null) {
            throw new NoSuchElementException("List is empty");
        }
        return head.value;
    }

    /** Returns the back element without removing it. O(1) time. */
    public T peekLast() {
        if (tail == null) {
            throw new NoSuchElementException("List is empty");
        }
        return tail.value;
    }

    /** Returns the number of stored elements. O(1) time. */
    public int size() {
        return size;
    }

    /** Returns true if empty. O(1) time. */
    public boolean isEmpty() {
        return size == 0;
    }

    /** Clears all nodes. O(1) time. */
    public void clear() {
        head = tail = null;
        size = 0;
    }

    /** Exports elements in order to a standard list. O(n) time and space. */
    public List<T> toList() {
        List<T> result = new ArrayList<>(size);
        Node<T> cur = head;
        while (cur != null) {
            result.add(cur.value);
            cur = cur.next;
        }
        return result;
    }

    @Override
    public Iterator<T> iterator() {
        return new Iterator<T>() {
            private Node<T> cur = head;

            @Override
            public boolean hasNext() {
                return cur != null;
            }

            @Override
            public T next() {
                if (cur == null) {
                    throw new NoSuchElementException();
                }
                T val = cur.value;
                cur = cur.next;
                return val;
            }
        };
    }
}
