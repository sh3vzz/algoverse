package com.algoverse.dsa;

import java.util.Locale;

/**
 * Case-insensitive prefix Trie supporting arbitrary Unicode/ASCII characters via {@link CustomHashMap}.
 * <p>
 * Used in AlgoVerse for instant prefix autocomplete of player usernames &amp; unique IDs
 * in the Friends &amp; Profile Search slide, as well as puzzle title indexing.
 * O(L) insert and remove; O(L + K) prefix search where L is key length and K is matched characters.
 */
public class CustomTrie {
    private static final class TrieNode {
        final CustomHashMap<Character, TrieNode> children = new CustomHashMap<>();
        final CustomArrayList<String> payloadIds = new CustomArrayList<>();
        boolean isTerminal;
    }

    private final TrieNode root;
    private int wordCount;

    /** Constructs an empty Trie. O(1) time. */
    public CustomTrie() {
        this.root = new TrieNode();
        this.wordCount = 0;
    }

    /** Inserts a key mapped to a payload ID (case-insensitive). O(L) time. */
    public void insert(String key, String payloadId) {
        if (key == null || key.isBlank() || payloadId == null) {
            return;
        }
        String norm = key.trim().toLowerCase(Locale.ROOT);
        TrieNode cur = root;
        for (int i = 0; i < norm.length(); i++) {
            char ch = norm.charAt(i);
            TrieNode next = cur.children.get(ch);
            if (next == null) {
                next = new TrieNode();
                cur.children.put(ch, next);
            }
            cur = next;
        }
        if (!cur.isTerminal) {
            cur.isTerminal = true;
            wordCount++;
        }
        if (!cur.payloadIds.contains(payloadId)) {
            cur.payloadIds.add(payloadId);
        }
    }

    /** Removes a payloadId association from a key. O(L) time. */
    public void remove(String key, String payloadId) {
        if (key == null || key.isBlank() || payloadId == null) {
            return;
        }
        String norm = key.trim().toLowerCase(Locale.ROOT);
        TrieNode cur = root;
        for (int i = 0; i < norm.length(); i++) {
            cur = cur.children.get(norm.charAt(i));
            if (cur == null) {
                return;
            }
        }
        cur.payloadIds.removeValue(payloadId);
        if (cur.isTerminal && cur.payloadIds.isEmpty()) {
            cur.isTerminal = false;
            wordCount = Math.max(0, wordCount - 1);
        }
    }

    /**
     * Finds up to {@code limit} distinct payload IDs whose indexed keys start with {@code prefix}.
     * O(P + subtree) time.
     */
    public CustomArrayList<String> searchPrefix(String prefix, int limit) {
        CustomArrayList<String> results = new CustomArrayList<>();
        CustomHashMap<String, Boolean> seen = new CustomHashMap<>();
        String norm = prefix == null ? "" : prefix.trim().toLowerCase(Locale.ROOT);
        TrieNode cur = root;
        for (int i = 0; i < norm.length(); i++) {
            cur = cur.children.get(norm.charAt(i));
            if (cur == null) {
                return results;
            }
        }
        collect(cur, results, seen, limit);
        return results;
    }

    /** Returns the count of distinct terminal keys stored in this Trie. O(1) time. */
    public int wordCount() {
        return wordCount;
    }

    /** Clears the Trie. O(1) time. */
    public void clear() {
        root.children.clear();
        root.payloadIds.clear();
        root.isTerminal = false;
        wordCount = 0;
    }

    private void collect(TrieNode node, CustomArrayList<String> results, CustomHashMap<String, Boolean> seen, int limit) {
        if (results.size() >= limit) {
            return;
        }
        if (node.isTerminal) {
            for (int i = 0; i < node.payloadIds.size(); i++) {
                String id = node.payloadIds.get(i);
                if (!seen.containsKey(id)) {
                    seen.put(id, Boolean.TRUE);
                    results.add(id);
                    if (results.size() >= limit) {
                        return;
                    }
                }
            }
        }
        CustomArrayList<Character> keys = node.children.keys();
        SortingAlgorithms.mergeSort(keys, Character::compareTo);
        for (int i = 0; i < keys.size(); i++) {
            collect(node.children.get(keys.get(i)), results, seen, limit);
            if (results.size() >= limit) {
                return;
            }
        }
    }
}
