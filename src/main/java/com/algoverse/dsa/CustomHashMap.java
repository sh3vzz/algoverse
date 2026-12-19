package com.algoverse.dsa;

import java.util.Objects;

/**
 * Separate-chaining hash map with power-of-two bucket table and 0.75 load-factor rehashing.
 * <p>
 * Used across AlgoVerse for user lookups (by ID &amp; username), active session tokens,
 * room codes, puzzle registry, frequency maps (#5, #11, #30), and per-user records/saves.
 * Average O(1) put/get/remove; worst-case O(n) under adversarial hashing; O(n) space.
 */
public class CustomHashMap<K, V> {
    public static final class Entry<K, V> {
        public final K key;
        public V value;
        Entry<K, V> next;

        Entry(K key, V value, Entry<K, V> next) {
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    private static final int DEFAULT_CAPACITY = 16;
    private static final double MAX_LOAD_FACTOR = 0.75;

    private Entry<K, V>[] buckets;
    private int size;

    /** Constructs an empty hash map with 16 buckets. O(1) time. */
    @SuppressWarnings("unchecked")
    public CustomHashMap() {
        this.buckets = new Entry[DEFAULT_CAPACITY];
        this.size = 0;
    }

    /** Inserts or updates a key-value mapping, returning the previous value or null. Average O(1) time. */
    public V put(K key, V value) {
        if (key == null) {
            throw new IllegalArgumentException("Null keys are not supported");
        }
        if ((size + 1) > buckets.length * MAX_LOAD_FACTOR) {
            rehash();
        }
        int idx = indexFor(key, buckets.length);
        Entry<K, V> cur = buckets[idx];
        while (cur != null) {
            if (Objects.equals(cur.key, key)) {
                V old = cur.value;
                cur.value = value;
                return old;
            }
            cur = cur.next;
        }
        buckets[idx] = new Entry<>(key, value, buckets[idx]);
        size++;
        return null;
    }

    /** Retrieves the value for the given key, or null if absent. Average O(1) time. */
    public V get(K key) {
        if (key == null) {
            return null;
        }
        int idx = indexFor(key, buckets.length);
        Entry<K, V> cur = buckets[idx];
        while (cur != null) {
            if (Objects.equals(cur.key, key)) {
                return cur.value;
            }
            cur = cur.next;
        }
        return null;
    }

    /** Retrieves the value for the key, or defaultValue if absent. Average O(1) time. */
    public V getOrDefault(K key, V defaultValue) {
        if (key == null) {
            return defaultValue;
        }
        int idx = indexFor(key, buckets.length);
        Entry<K, V> cur = buckets[idx];
        while (cur != null) {
            if (Objects.equals(cur.key, key)) {
                return cur.value;
            }
            cur = cur.next;
        }
        return defaultValue;
    }

    /** Removes the mapping for key and returns its previous value, or null. Average O(1) time. */
    public V remove(K key) {
        if (key == null) {
            return null;
        }
        int idx = indexFor(key, buckets.length);
        Entry<K, V> cur = buckets[idx];
        Entry<K, V> prev = null;
        while (cur != null) {
            if (Objects.equals(cur.key, key)) {
                if (prev == null) {
                    buckets[idx] = cur.next;
                } else {
                    prev.next = cur.next;
                }
                size--;
                return cur.value;
            }
            prev = cur;
            cur = cur.next;
        }
        return null;
    }

    /** Returns true if key is present in the map. Average O(1) time. */
    public boolean containsKey(K key) {
        if (key == null) {
            return false;
        }
        int idx = indexFor(key, buckets.length);
        Entry<K, V> cur = buckets[idx];
        while (cur != null) {
            if (Objects.equals(cur.key, key)) {
                return true;
            }
            cur = cur.next;
        }
        return false;
    }

    /** Returns the number of entries in the map. O(1) time. */
    public int size() {
        return size;
    }

    /** Returns true if empty. O(1) time. */
    public boolean isEmpty() {
        return size == 0;
    }

    /** Clears all buckets. O(B) time. */
    public void clear() {
        for (int i = 0; i < buckets.length; i++) {
            buckets[i] = null;
        }
        size = 0;
    }

    /** Returns all keys in a CustomArrayList. O(B + n) time and O(n) space. */
    public CustomArrayList<K> keys() {
        CustomArrayList<K> list = new CustomArrayList<>(Math.max(10, size));
        for (Entry<K, V> head : buckets) {
            Entry<K, V> cur = head;
            while (cur != null) {
                list.add(cur.key);
                cur = cur.next;
            }
        }
        return list;
    }

    /** Returns all values in a CustomArrayList. O(B + n) time and O(n) space. */
    public CustomArrayList<V> values() {
        CustomArrayList<V> list = new CustomArrayList<>(Math.max(10, size));
        for (Entry<K, V> head : buckets) {
            Entry<K, V> cur = head;
            while (cur != null) {
                list.add(cur.value);
                cur = cur.next;
            }
        }
        return list;
    }

    /** Returns all entries in a CustomArrayList. O(B + n) time and O(n) space. */
    public CustomArrayList<Entry<K, V>> entries() {
        CustomArrayList<Entry<K, V>> list = new CustomArrayList<>(Math.max(10, size));
        for (Entry<K, V> head : buckets) {
            Entry<K, V> cur = head;
            while (cur != null) {
                list.add(cur);
                cur = cur.next;
            }
        }
        return list;
    }

    /** Returns current bucket array length for live DSA telemetry. O(1) time. */
    public int getBucketCount() {
        return buckets.length;
    }

    /** Returns current load factor (size / bucketCount). O(1) time. */
    public double getLoadFactor() {
        return (double) size / buckets.length;
    }

    private int indexFor(K key, int capacity) {
        int h = key.hashCode();
        h ^= (h >>> 16);
        return h & (capacity - 1);
    }

    @SuppressWarnings("unchecked")
    private void rehash() {
        Entry<K, V>[] oldBuckets = buckets;
        int nextCap = oldBuckets.length * 2;
        buckets = new Entry[nextCap];
        for (Entry<K, V> head : oldBuckets) {
            Entry<K, V> cur = head;
            while (cur != null) {
                Entry<K, V> next = cur.next;
                int idx = indexFor(cur.key, nextCap);
                cur.next = buckets[idx];
                buckets[idx] = cur;
                cur = next;
            }
        }
    }
}
