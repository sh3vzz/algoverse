package com.algoverse.dsa;

/**
 * Self-balancing AVL Binary Search Tree maintaining height balance via LL, RR, LR, and RL rotations.
 * <p>
 * Used in AlgoVerse as an ordered global score index for fast rank queries and descending traversal.
 * O(log n) insert, delete, get, countGreaterThan; O(n) inOrderDescending traversal; O(n) space.
 */
public class CustomAVLTree<K extends Comparable<K>, V> {
    private static final class Node<K, V> {
        K key;
        V value;
        Node<K, V> left;
        Node<K, V> right;
        int height;
        int subtreeSize;

        Node(K key, V value) {
            this.key = key;
            this.value = value;
            this.height = 1;
            this.subtreeSize = 1;
        }
    }

    private Node<K, V> root;

    /** Inserts or updates a key-value entry while rebalancing the tree. O(log n) time. */
    public void insert(K key, V value) {
        if (key == null) {
            throw new IllegalArgumentException("Null keys are not supported");
        }
        root = insertNode(root, key, value);
    }

    /** Deletes a key if present and rebalances the tree. O(log n) time. */
    public void delete(K key) {
        if (key == null) {
            return;
        }
        root = deleteNode(root, key);
    }

    /** Retrieves the value mapped to {@code key}, or null if absent. O(log n) time. */
    public V get(K key) {
        if (key == null) {
            return null;
        }
        Node<K, V> cur = root;
        while (cur != null) {
            int cmp = key.compareTo(cur.key);
            if (cmp < 0) {
                cur = cur.left;
            } else if (cmp > 0) {
                cur = cur.right;
            } else {
                return cur.value;
            }
        }
        return null;
    }

    /** Returns all values ordered from highest key to lowest key. O(n) time and space. */
    public CustomArrayList<V> inOrderDescending() {
        CustomArrayList<V> out = new CustomArrayList<>(Math.max(10, size()));
        traverseDesc(root, out);
        return out;
    }

    /**
     * Counts how many keys in the tree are strictly greater than {@code key}.
     * Enables O(log n) global rank calculation without scanning all players.
     */
    public int countGreaterThan(K key) {
        if (key == null) {
            return 0;
        }
        int count = 0;
        Node<K, V> cur = root;
        while (cur != null) {
            int cmp = key.compareTo(cur.key);
            if (cmp < 0) {
                count += 1 + subtreeSize(cur.right);
                cur = cur.left;
            } else if (cmp > 0) {
                cur = cur.right;
            } else {
                count += subtreeSize(cur.right);
                break;
            }
        }
        return count;
    }

    /** Returns the height of the AVL tree (0 for empty). O(1) time. */
    public int height() {
        return height(root);
    }

    /** Returns the total number of nodes in the tree. O(1) time. */
    public int size() {
        return subtreeSize(root);
    }

    /** Clears all nodes. O(1) time. */
    public void clear() {
        root = null;
    }

    private void traverseDesc(Node<K, V> node, CustomArrayList<V> out) {
        if (node == null) {
            return;
        }
        traverseDesc(node.right, out);
        out.add(node.value);
        traverseDesc(node.left, out);
    }

    private Node<K, V> insertNode(Node<K, V> node, K key, V value) {
        if (node == null) {
            return new Node<>(key, value);
        }
        int cmp = key.compareTo(node.key);
        if (cmp < 0) {
            node.left = insertNode(node.left, key, value);
        } else if (cmp > 0) {
            node.right = insertNode(node.right, key, value);
        } else {
            node.value = value;
            return node;
        }
        return rebalance(node);
    }

    private Node<K, V> deleteNode(Node<K, V> node, K key) {
        if (node == null) {
            return null;
        }
        int cmp = key.compareTo(node.key);
        if (cmp < 0) {
            node.left = deleteNode(node.left, key);
        } else if (cmp > 0) {
            node.right = deleteNode(node.right, key);
        } else {
            if (node.left == null || node.right == null) {
                return node.left != null ? node.left : node.right;
            }
            Node<K, V> successor = minNode(node.right);
            node.key = successor.key;
            node.value = successor.value;
            node.right = deleteNode(node.right, successor.key);
        }
        return rebalance(node);
    }

    private Node<K, V> minNode(Node<K, V> node) {
        while (node.left != null) {
            node = node.left;
        }
        return node;
    }

    private Node<K, V> rebalance(Node<K, V> node) {
        updateMetrics(node);
        int balance = height(node.left) - height(node.right);
        if (balance > 1) {
            if (height(node.left.left) < height(node.left.right)) {
                node.left = rotateLeft(node.left); // LR case
            }
            return rotateRight(node); // LL case
        }
        if (balance < -1) {
            if (height(node.right.right) < height(node.right.left)) {
                node.right = rotateRight(node.right); // RL case
            }
            return rotateLeft(node); // RR case
        }
        return node;
    }

    private Node<K, V> rotateRight(Node<K, V> y) {
        Node<K, V> x = y.left;
        Node<K, V> t2 = x.right;
        x.right = y;
        y.left = t2;
        updateMetrics(y);
        updateMetrics(x);
        return x;
    }

    private Node<K, V> rotateLeft(Node<K, V> x) {
        Node<K, V> y = x.right;
        Node<K, V> t2 = y.left;
        y.left = x;
        x.right = t2;
        updateMetrics(x);
        updateMetrics(y);
        return y;
    }

    private void updateMetrics(Node<K, V> node) {
        node.height = 1 + Math.max(height(node.left), height(node.right));
        node.subtreeSize = 1 + subtreeSize(node.left) + subtreeSize(node.right);
    }

    private int height(Node<K, V> node) {
        return node == null ? 0 : node.height;
    }

    private int subtreeSize(Node<K, V> node) {
        return node == null ? 0 : node.subtreeSize;
    }
}
