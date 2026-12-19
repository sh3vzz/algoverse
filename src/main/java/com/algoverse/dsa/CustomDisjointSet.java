package com.algoverse.dsa;

/**
 * Disjoint-Set (Union-Find) data structure with path compression and union by rank.
 * <p>
 * Used in AlgoVerse for Puzzle #8 (Jigsaw Puzzle Assembly) to track connected section merges
 * and verify component counts, as well as connectivity checks in #28 (Figure Tracing).
 * Nearly O(1) amortized (inverse Ackermann α(n)) per find/union; O(n) space.
 */
public class CustomDisjointSet {
    private final int[] parent;
    private final int[] rank;
    private int componentCount;

    /** Initializes {@code n} singleton sets 0..n-1. O(n) time and space. */
    public CustomDisjointSet(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("Size must be non-negative");
        }
        this.parent = new int[n];
        this.rank = new int[n];
        reset();
    }

    /** Resets all elements into individual singleton components. O(n) time. */
    public void reset() {
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
            rank[i] = 0;
        }
        this.componentCount = parent.length;
    }

    /** Finds the canonical representative of x using path compression. Amortized O(α(n)) time. */
    public int find(int x) {
        if (x < 0 || x >= parent.length) {
            throw new IndexOutOfBoundsException("Element " + x + " out of range");
        }
        if (parent[x] != x) {
            parent[x] = find(parent[x]);
        }
        return parent[x];
    }

    /** Unites the sets containing a and b. Returns true if a merge occurred. Amortized O(α(n)) time. */
    public boolean union(int a, int b) {
        int ra = find(a);
        int rb = find(b);
        if (ra == rb) {
            return false;
        }
        if (rank[ra] < rank[rb]) {
            parent[ra] = rb;
        } else if (rank[ra] > rank[rb]) {
            parent[rb] = ra;
        } else {
            parent[rb] = ra;
            rank[ra]++;
        }
        componentCount--;
        return true;
    }

    /** Returns true if a and b belong to the same component. Amortized O(α(n)) time. */
    public boolean connected(int a, int b) {
        return find(a) == find(b);
    }

    /** Returns the remaining number of disjoint components. O(1) time. */
    public int componentCount() {
        return componentCount;
    }
}
