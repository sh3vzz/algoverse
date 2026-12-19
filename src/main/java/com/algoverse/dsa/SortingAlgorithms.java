package com.algoverse.dsa;

import java.util.Comparator;
import java.util.function.LongPredicate;

/**
 * Custom sorting and binary-search algorithms operating directly on {@link CustomArrayList}.
 * <p>
 * Used in AlgoVerse for:
 * <ul>
 *   <li>Stable {@code mergeSort} on global and per-puzzle leaderboards and multiplayer standings</li>
 *   <li>Median-of-three {@code quickSort} on sweep-line events (#25 The Best Time to Be Alive)</li>
 *   <li>{@code binarySearchFirst} for exact digit-threshold solving (#19 Page Numbering)</li>
 * </ul>
 */
public final class SortingAlgorithms {
    private SortingAlgorithms() {}

    /**
     * Stable bottom-up/top-down Merge Sort in O(n log n) worst-case time and O(n) auxiliary space.
     */
    public static <T> void mergeSort(CustomArrayList<T> list, Comparator<T> comparator) {
        if (list == null || list.size() <= 1) {
            return;
        }
        Object[] buffer = new Object[list.size()];
        mergeSortRange(list, buffer, 0, list.size() - 1, comparator);
    }

    @SuppressWarnings("unchecked")
    private static <T> void mergeSortRange(CustomArrayList<T> list, Object[] buffer, int left, int right, Comparator<T> cmp) {
        if (left >= right) {
            return;
        }
        int mid = left + ((right - left) >>> 1);
        mergeSortRange(list, buffer, left, mid, cmp);
        mergeSortRange(list, buffer, mid + 1, right, cmp);

        for (int i = left; i <= right; i++) {
            buffer[i] = list.get(i);
        }
        int i = left;
        int j = mid + 1;
        int k = left;
        while (i <= mid && j <= right) {
            T a = (T) buffer[i];
            T b = (T) buffer[j];
            if (cmp.compare(a, b) <= 0) {
                list.set(k++, a);
                i++;
            } else {
                list.set(k++, b);
                j++;
            }
        }
        while (i <= mid) {
            list.set(k++, (T) buffer[i++]);
        }
        while (j <= right) {
            list.set(k++, (T) buffer[j++]);
        }
    }

    /**
     * In-place Quick Sort using Hoare partitioning with median-of-three pivot selection.
     * Average O(n log n) time, O(log n) stack space.
     */
    public static <T> void quickSort(CustomArrayList<T> list, Comparator<T> comparator) {
        if (list == null || list.size() <= 1) {
            return;
        }
        quickSortRange(list, 0, list.size() - 1, comparator);
    }

    private static <T> void quickSortRange(CustomArrayList<T> list, int lo, int hi, Comparator<T> cmp) {
        if (lo >= hi) {
            return;
        }
        int p = hoarePartition(list, lo, hi, cmp);
        quickSortRange(list, lo, p, cmp);
        quickSortRange(list, p + 1, hi, cmp);
    }

    private static <T> int hoarePartition(CustomArrayList<T> list, int lo, int hi, Comparator<T> cmp) {
        int mid = lo + ((hi - lo) >>> 1);
        if (cmp.compare(list.get(mid), list.get(lo)) < 0) {
            swap(list, lo, mid);
        }
        if (cmp.compare(list.get(hi), list.get(lo)) < 0) {
            swap(list, lo, hi);
        }
        if (cmp.compare(list.get(hi), list.get(mid)) < 0) {
            swap(list, mid, hi);
        }
        T pivot = list.get(mid);
        int i = lo - 1;
        int j = hi + 1;
        while (true) {
            do {
                i++;
            } while (cmp.compare(list.get(i), pivot) < 0);
            do {
                j--;
            } while (cmp.compare(list.get(j), pivot) > 0);
            if (i >= j) {
                return j;
            }
            swap(list, i, j);
        }
    }

    /**
     * Standard binary search on a sorted {@link CustomArrayList}.
     * Returns index if found, otherwise -(insertionPoint) - 1. O(log n) time.
     */
    public static <T> int binarySearch(CustomArrayList<T> sortedList, T target, Comparator<T> cmp) {
        int lo = 0;
        int hi = sortedList.size() - 1;
        while (lo <= hi) {
            int mid = lo + ((hi - lo) >>> 1);
            int c = cmp.compare(sortedList.get(mid), target);
            if (c < 0) {
                lo = mid + 1;
            } else if (c > 0) {
                hi = mid - 1;
            } else {
                return mid;
            }
        }
        return -(lo + 1);
    }

    /**
     * Parametric binary search finding the smallest x in [lo, hi] where {@code predicate.test(x)} is true.
     * Returns hi + 1 if predicate never holds. O(log(hi - lo)) time.
     */
    public static long binarySearchFirst(long lo, long hi, LongPredicate predicate) {
        long ans = hi + 1;
        while (lo <= hi) {
            long mid = lo + ((hi - lo) >>> 1);
            if (predicate.test(mid)) {
                ans = mid;
                hi = mid - 1;
            } else {
                lo = mid + 1;
            }
        }
        return ans;
    }

    private static <T> void swap(CustomArrayList<T> list, int i, int j) {
        T tmp = list.get(i);
        list.set(i, list.get(j));
        list.set(j, tmp);
    }
}
