package com.algoverse.dsa;

import java.util.Objects;

/**
 * Adjacency-list Graph supporting both directed and undirected modes, BFS shortest paths,
 * BFS distance layers, and connectivity queries.
 * <p>
 * Used in AlgoVerse for:
 * <ul>
 *   <li>Social friend network + non-friend room checks + distance-2 friend suggestions</li>
 *   <li>Puzzle #22 Team Ordering tournament digraph</li>
 *   <li>Puzzle #27 The Icosian Game dodecahedron graph</li>
 *   <li>Puzzle #28 Figure Tracing multigraph/graph analysis</li>
 * </ul>
 */
public class CustomGraph<T> {
    private final boolean directed;
    private final CustomHashMap<T, CustomArrayList<T>> adj;
    private int edgeCount;

    /** Constructs a graph. Set directed=false for undirected graphs. O(1) time. */
    public CustomGraph(boolean directed) {
        this.directed = directed;
        this.adj = new CustomHashMap<>();
        this.edgeCount = 0;
    }

    /** Adds a vertex if not already present. Average O(1) time. */
    public void addVertex(T vertex) {
        if (vertex != null && !adj.containsKey(vertex)) {
            adj.put(vertex, new CustomArrayList<>());
        }
    }

    /** Adds an edge u -> v (and v -> u if undirected) without creating duplicate entries. Average O(deg(u)) time. */
    public void addEdge(T u, T v) {
        if (u == null || v == null || Objects.equals(u, v)) {
            return;
        }
        addVertex(u);
        addVertex(v);
        CustomArrayList<T> listU = adj.get(u);
        if (!listU.contains(v)) {
            listU.add(v);
            if (!directed) {
                adj.get(v).add(u);
            }
            edgeCount++;
        }
    }

    /** Removes edge u -> v (and v -> u if undirected). O(deg(u) + deg(v)) time. */
    public boolean removeEdge(T u, T v) {
        if (u == null || v == null || !adj.containsKey(u)) {
            return false;
        }
        boolean removed = adj.get(u).removeValue(v);
        if (removed) {
            if (!directed && adj.containsKey(v)) {
                adj.get(v).removeValue(u);
            }
            edgeCount--;
        }
        return removed;
    }

    /** Checks whether edge u -> v exists. O(deg(u)) time. */
    public boolean hasEdge(T u, T v) {
        CustomArrayList<T> neighbors = adj.get(u);
        return neighbors != null && neighbors.contains(v);
    }

    /** Returns a copy of neighbors for vertex u. O(deg(u)) time. */
    public CustomArrayList<T> neighbors(T u) {
        CustomArrayList<T> list = adj.get(u);
        return list == null ? new CustomArrayList<>() : list.copy();
    }

    /** Returns the out-degree (or degree for undirected graphs) of vertex u. O(1) time. */
    public int degree(T u) {
        CustomArrayList<T> list = adj.get(u);
        return list == null ? 0 : list.size();
    }

    /** Returns all vertices in the graph. O(V) time. */
    public CustomArrayList<T> vertices() {
        return adj.keys();
    }

    /** Returns vertex count V. O(1) time. */
    public int vertexCount() {
        return adj.size();
    }

    /** Returns edge count E. O(1) time. */
    public int edgeCount() {
        return edgeCount;
    }

    /** Clears all vertices and edges. O(V) time. */
    public void clear() {
        adj.clear();
        edgeCount = 0;
    }

    /**
     * Computes shortest unweighted path from src to dst using BFS via {@link CustomQueue}.
     * Returns empty list if unreachable. O(V + E) time and space.
     */
    public CustomArrayList<T> bfsShortestPath(T src, T dst) {
        CustomArrayList<T> path = new CustomArrayList<>();
        if (!adj.containsKey(src) || !adj.containsKey(dst)) {
            return path;
        }
        if (Objects.equals(src, dst)) {
            path.add(src);
            return path;
        }
        CustomQueue<T> queue = new CustomQueue<>();
        CustomHashMap<T, T> parent = new CustomHashMap<>();
        CustomHashMap<T, Boolean> visited = new CustomHashMap<>();

        visited.put(src, Boolean.TRUE);
        queue.enqueue(src);

        boolean found = false;
        while (!queue.isEmpty()) {
            T cur = queue.dequeue();
            CustomArrayList<T> nbrs = adj.get(cur);
            for (int i = 0; i < nbrs.size(); i++) {
                T nxt = nbrs.get(i);
                if (!visited.containsKey(nxt)) {
                    visited.put(nxt, Boolean.TRUE);
                    parent.put(nxt, cur);
                    if (Objects.equals(nxt, dst)) {
                        found = true;
                        break;
                    }
                    queue.enqueue(nxt);
                }
            }
            if (found) {
                break;
            }
        }
        if (!found) {
            return path;
        }
        CustomStack<T> rev = new CustomStack<>();
        T step = dst;
        while (step != null) {
            rev.push(step);
            step = parent.get(step);
        }
        while (!rev.isEmpty()) {
            path.add(rev.pop());
        }
        return path;
    }

    /**
     * Computes BFS hop distances from {@code src} to all reachable vertices.
     * Used for friend-of-friend (distance 2) recommendations. O(V + E) time and space.
     */
    public CustomHashMap<T, Integer> bfsDistances(T src) {
        CustomHashMap<T, Integer> dist = new CustomHashMap<>();
        if (!adj.containsKey(src)) {
            return dist;
        }
        CustomQueue<T> queue = new CustomQueue<>();
        dist.put(src, 0);
        queue.enqueue(src);
        while (!queue.isEmpty()) {
            T cur = queue.dequeue();
            int d = dist.get(cur);
            CustomArrayList<T> nbrs = adj.get(cur);
            for (int i = 0; i < nbrs.size(); i++) {
                T nxt = nbrs.get(i);
                if (!dist.containsKey(nxt)) {
                    dist.put(nxt, d + 1);
                    queue.enqueue(nxt);
                }
            }
        }
        return dist;
    }

    /** Checks if all vertices (or all vertices with edges) form a single connected component. O(V + E) time. */
    public boolean isConnected() {
        CustomArrayList<T> verts = vertices();
        if (verts.isEmpty()) {
            return true;
        }
        CustomHashMap<T, Integer> dist = bfsDistances(verts.get(0));
        return dist.size() == verts.size();
    }
}
