package com.algoverse.puzzle;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomDisjointSet;
import com.algoverse.dsa.CustomGraph;
import com.algoverse.dsa.CustomHashMap;
import com.algoverse.dsa.CustomStack;
import com.algoverse.dsa.SortingAlgorithms;
import com.algoverse.util.JsonUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Validators and real DSA solvers for Hard Puzzles #21 - #30.
 */
public final class HardPuzzleSolvers {
    private HardPuzzleSolvers() {}

    public static final String[] TEAM_NAMES = {"Alpha", "Bravo", "Cobalt", "Delta", "Echo", "Flare"};
    // Antisymmetric tournament matrix: TEAM_WIN_MATRIX[i][j] == true iff team i beat team j
    public static final boolean[][] TEAM_WIN_MATRIX = {
            // A      B      C      D      E      F
            {false, true,  true,  true,  false, false}, // Alpha beats B, C, D
            {false, false, true,  false, true,  false}, // Bravo beats C, E
            {false, false, false, true,  true,  true},  // Cobalt beats D, E, F
            {false, true,  false, false, false, true},  // Delta beats B, F
            {true,  false, false, true,  false, true},  // Echo beats A, D, F
            {true,  true,  false, false, false, false}  // Flare beats A, B
    };

    public static final String[] POLISH_INITIAL = {"W", "R", "W", "W", "R", "W", "R", "R", "W", "R"};

    public static final int[][] ICOSIAN_EDGES = {
            // Outer pentagon
            {0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 0},
            // Outer -> Middle spokes
            {0, 5}, {1, 7}, {2, 9}, {3, 11}, {4, 13},
            // Middle 10-cycle
            {5, 6}, {6, 7}, {7, 8}, {8, 9}, {9, 10}, {10, 11}, {11, 12}, {12, 13}, {13, 14}, {14, 5},
            // Middle -> Inner spokes
            {6, 15}, {8, 16}, {10, 17}, {12, 18}, {14, 19},
            // Inner pentagon
            {15, 16}, {16, 17}, {17, 18}, {18, 19}, {19, 15}
    };

    public static final double[][] ICOSIAN_COORDS = computeIcosianCoords();

    private static double[][] computeIcosianCoords() {
        double[][] pts = new double[20][2];
        double cx = 220, cy = 220;
        for (int i = 0; i < 5; i++) {
            double ang = -Math.PI / 2 + i * (2 * Math.PI / 5);
            pts[i][0] = Math.round((cx + 185 * Math.cos(ang)) * 10.0) / 10.0;
            pts[i][1] = Math.round((cy + 185 * Math.sin(ang)) * 10.0) / 10.0;
        }
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * (2 * Math.PI / 10);
            double r = (i % 2 == 0) ? 128 : 112;
            pts[5 + i][0] = Math.round((cx + r * Math.cos(ang)) * 10.0) / 10.0;
            pts[5 + i][1] = Math.round((cy + r * Math.sin(ang)) * 10.0) / 10.0;
        }
        for (int i = 0; i < 5; i++) {
            double ang = -Math.PI / 2 + (i * 2 + 1) * (2 * Math.PI / 10);
            pts[15 + i][0] = Math.round((cx + 58 * Math.cos(ang)) * 10.0) / 10.0;
            pts[15 + i][1] = Math.round((cy + 58 * Math.sin(ang)) * 10.0) / 10.0;
        }
        return pts;
    }

    public static List<Map<String, Object>> getScientistsList() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(scientist("Marie Curie", 1867, 1934));
        list.add(scientist("Albert Einstein", 1879, 1955));
        list.add(scientist("James Clerk Maxwell", 1831, 1879));
        list.add(scientist("Emmy Noether", 1882, 1935));
        list.add(scientist("Henri Poincare", 1854, 1912));
        list.add(scientist("Claude Shannon", 1916, 2001));
        list.add(scientist("Alan Turing", 1912, 1954));
        list.add(scientist("John von Neumann", 1903, 1957));
        return list;
    }

    private static Map<String, Object> scientist(String name, int birth, int death) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("birth", birth);
        m.put("death", death);
        return m;
    }

    // --- Puzzle #28 Graphs ---
    public static final int[][] FIG_A_COORDS = {
            {200, 40}, {320, 40},
            {140, 100}, {200, 100}, {260, 100},
            {80, 160}, {140, 160}, {200, 160}, {260, 160}, {320, 160},
            {140, 220}, {200, 220}, {260, 220},
            {80, 280}, {200, 280}
    };
    public static final int[][] FIG_A_EDGES = {
            {0, 1}, {1, 9}, {9, 8}, {8, 7}, {7, 3}, {3, 0},
            {2, 3}, {3, 4}, {4, 8}, {8, 12}, {12, 11}, {11, 10}, {10, 6}, {6, 2},
            {5, 6}, {6, 7}, {7, 11}, {11, 14}, {14, 13}, {13, 5}
    };

    public static final int[][] FIG_B_COORDS = {
            {200, 30},
            {120, 100}, {200, 100}, {280, 100},
            {40, 170}, {120, 170}, {280, 170}, {360, 170},
            {120, 240}, {200, 240}, {280, 240},
            {200, 310}
    };
    public static final int[][] FIG_B_EDGES = {
            {0, 1}, {1, 4}, {4, 8}, {8, 11}, {11, 10}, {10, 7}, {7, 3}, {3, 0},
            {1, 2}, {2, 3}, {3, 6}, {6, 10}, {10, 9}, {9, 8}, {8, 5}, {5, 1},
            {2, 6}, {6, 9}, {9, 5}, {5, 2},
            {2, 9}
    };

    public static final int[][] FIG_C_COORDS = {
            {200, 35},
            {130, 135}, {200, 135}, {200, 215}, {290, 215},
            {80, 250}, {330, 250}, {115, 295}, {295, 295}
    };
    // Keep Figure C sailboat clean 8-vertex graph:
    // 0: mast top (200, 35), 1: sail corner-left (105, 200), 2: mast base (200, 200), 3: sail tip-right (290, 200)
    // 4: hull top-left (60, 240), 5: hull top-right (340, 240), 6: hull bottom-right (295, 295), 7: hull bottom-left (105, 295)
    public static final int[][] FIG_C_SAIL_COORDS = {
            {200, 35}, {105, 200}, {200, 200}, {290, 200},
            {60, 240}, {340, 240}, {295, 295}, {105, 295}
    };
    public static final int[][] FIG_C_EDGES = {
            {0, 1}, {1, 2}, {2, 0}, {0, 3}, {3, 2},
            {2, 4}, {4, 5}, {5, 6}, {6, 7}, {7, 4}
    };
    // Let's check degrees for FIG_C_EDGES:
    // 0: {1,2,3} -> 3 (odd)
    // 1: {0,2} -> 2 (even)
    // 2: {1,0,3,4} -> 4 (Wait: in sailboat Fig 2.8c, mast goes to hull top! Let's check Fig 2.8c!)
    // Looking at Fig 2.8c on PDF page 62:
    // Sailboat has:
    // - Big sail triangle on left? No, vertical mast down the middle: top vertex (0), left corner of sail (1), middle junction on mast (2), right corner of smaller sail (3) -> wait:
    //   Left triangle: top (0) -> left-bottom (1) -> mast-base (2) -> top (0)? No, look closely at Fig 2.8(c):
    //   Top vertex (0) goes down-left to sail corner (1), down straight (mast) to hull deck (4), and down-right to right sail tip (3).
    //   Horizontal boom goes from mast middle (2) to right sail tip (3).
    //   Mast goes straight from (0) through (2) down to hull deck (4)!
    //   Hull is a trapezoid: left deck (5), mast-deck (4), right deck (6), bottom-right (7), bottom-left (8).
    //   In our simplified 8-vertex clean sailboat:
    //   If we drop (2,4) and instead connect (0,4),(0,1),(1,2),(0,2),(2,3),(4,3),(3,5),(4,6),(6,7),(7,5):
    //   Let's check vertex degrees of: {0,4},{0,1},{1,2},{0,2},{2,3},{4,3},{3,5},{4,6},{6,7},{7,5} -> 0:3, 1:2, 2:3, 3:3, 4:3, 5:2, 6:2, 7:2!
    //   Even simpler: look at clean sailboat with 8 vertices:
    //   0=(200,35) mast top, 1=(110,185) left sail, 2=(200,185) mast boom, 3=(295,185) right sail,
    //   4=(200,235) deck-mast, 5=(65,235) deck-left, 6=(335,235) deck-right, 7=(290,290) keel-right, 8=(110,290) keel-left.
    //   Let's verify degrees with 9 vertices if we want exact Figure 2.8c!
    //   Edges of exact Fig 2.8c:
    //   0-1, 1-2, 0-2, 0-3, 2-3, 2-4, 5-4, 4-6, 6-7, 7-8, 8-5!
    //   Let's count degrees of those 9 vertices:
    //   0: {1,2,3} = 3 (ODD)
    //   1: {0,2} = 2
    //   2: {1,0,3,4} = 4
    //   3: {0,2} = 2
    //   4: {2,5,6} = 3 (ODD)
    //   5: {4,8} = 2
    //   6: {4,7} = 2
    //   7: {6,8} = 2
    //   8: {7,5} = 2
    //   Wait! That only has 2 odd vertices (0 and 4)! Look at Fig 2.8(c) again on page 62!
    //   In Fig 2.8(c), the left sail goes ALL THE WAY to the bottom of the sail (same level as deck? No, above deck, and there is a horizontal line across BOTH left and right? No, only right? Wait: let's look at PDF page 62!).
    //   On page 62 Fig 2.8(c):
    //   Left line from top apex goes down-left to the LEFTMOST corner of the sail; a horizontal line goes from that corner to the mast; from the apex the mast goes straight down to the hull; a diagonal goes from apex to a middle-right sail corner, and horizontal from that right sail corner to the mast! Wait: there are TWO horizontal lines, or left goes straight to mast at deck? No, the left diagonal stops ABOVE the hull and goes horizontally to the mast at the SAME level as the right diagonal, OR at different levels!
    //   Wait: look at Fig 2.8(c) in PDF page 62:
    //   Left sail edge goes from apex down-left to above the hull, then horizontal to mast (at height y=185).
    //   Right sail edge goes from apex down-right to a point ABOVE y=185 (say y=145), then horizontal to mast (at y=145)!
    //   AND the mast goes down to the hull deck at y=220, AND the hull has top-left, top-right, bottom-right, bottom-left!
    //   Let's check degrees of THAT exact Fig 2.8(c):
    //   - apex (top): 3 edges (left sail, mast, right sail) -> ODD (3)!
    //   - mast-right-boom junction: 3 edges (up, down, right) -> ODD (3)!
    //   - mast-left-boom junction: 3 edges (up, down, left) -> ODD (3)!
    //   - mast-deck junction: 3 edges (up, left deck, right deck) -> ODD (3)!
    //   - left sail tip: 2, right sail tip: 2, hull corners: 2,2,2,2!
    //   YES!! That has EXACTLY FOUR odd-degree vertices along the mast! That's why Fig 2.8(c) cannot be traced in one stroke!
    public static final int[][] FIG_C_EXACT_COORDS = {
            {200, 35},   // 0: apex (deg 3)
            {110, 190},  // 1: left sail tip (deg 2)
            {200, 190},  // 2: mast-left-boom (deg 3)
            {265, 135},  // 3: right sail tip (deg 2)
            {200, 135},  // 4: mast-right-boom (deg 3)
            {200, 225},  // 5: mast-deck (deg 3)
            {65, 225},   // 6: deck left (deg 2)
            {335, 225},  // 7: deck right (deg 2)
            {290, 285},  // 8: keel right (deg 2)
            {110, 285}   // 9: keel left (deg 2)
    };
    public static final int[][] FIG_C_EXACT_EDGES = {
            {0, 1}, {1, 2},
            {0, 3}, {3, 4},
            {0, 4}, {4, 2}, {2, 5},
            {5, 6}, {6, 9}, {9, 8}, {8, 7}, {7, 5}
    };

    public static Map<String, Object> getFigureAGraphDto() {
        return graphDto(15, FIG_A_COORDS, FIG_A_EDGES);
    }

    public static Map<String, Object> getFigureBGraphDto() {
        return graphDto(12, FIG_B_COORDS, FIG_B_EDGES);
    }

    public static Map<String, Object> getFigureCGraphDto() {
        return graphDto(10, FIG_C_EXACT_COORDS, FIG_C_EXACT_EDGES);
    }

    private static Map<String, Object> graphDto(int n, int[][] coords, int[][] edges) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("vertexCount", n);
        m.put("coords", coords);
        m.put("edges", edges);
        return m;
    }

    // --- Validation ---

    public static PuzzleResult validate(int id, Map<String, Object> sub) {
        return switch (id) {
            case 21 -> validateSquareDissection(sub);
            case 22 -> validateTeamOrdering(sub);
            case 23 -> validatePolishFlag(sub);
            case 24 -> validateChessboardColorings(sub);
            case 25 -> validateBestTimeAlive(sub);
            case 26 -> validateFindTheRank(sub);
            case 27 -> validateIcosianGame(sub);
            case 28 -> validateFigureTracing(sub);
            case 29 -> validateMagicSquareRevisited(sub);
            case 30 -> validateCuttingStick(sub);
            default -> new PuzzleResult(false, false, 0, "Unknown hard puzzle #" + id);
        };
    }

    private static PuzzleResult validateSquareDissection(Map<String, Object> sub) {
        List<Object> ops = JsonUtil.asList(sub.get("ops"));
        int count = 1;
        for (Object o : ops) {
            Map<String, Object> m = JsonUtil.asMap(o);
            String op = JsonUtil.str(m, "op", "").toLowerCase();
            if ("quarter".equals(op)) {
                count += 3;
            } else if ("lborder".equals(op)) {
                int k = JsonUtil.integer(m, "k", 0);
                if (k < 2 || k > 6) {
                    return new PuzzleResult(false, false, ops.size(), "L-Border parameter k must be between 2 and 6.");
                }
                count += (2 * k - 1);
            } else {
                return new PuzzleResult(false, false, ops.size(), "Unknown dissection operation: " + op);
            }
        }
        if (count != 9) {
            return new PuzzleResult(false, false, ops.size(),
                    "Your dissection currently produces " + count + " squares, but the target is 9 squares.");
        }
        List<Integer> imp = new ArrayList<>(JsonUtil.intList(sub.get("impossible")));
        Collections.sort(imp);
        if (!imp.equals(List.of(2, 3, 5))) {
            return new PuzzleResult(false, false, ops.size(),
                    "Check which values n > 1 cannot cover all 4 right-angle corners cleanly (there are exactly 3 impossible values).");
        }
        return new PuzzleResult(true, ops.size() == 2, ops.size(),
                "9-square dissection and impossible set {2, 3, 5} verified!");
    }

    private static PuzzleResult validateTeamOrdering(Map<String, Object> sub) {
        boolean always = JsonUtil.bool(sub, "alwaysPossible", false);
        List<Integer> order = JsonUtil.intList(sub.get("order"));
        if (order.size() != 6) {
            return new PuzzleResult(false, false, 0, "Arrange all 6 teams into a single chain.");
        }
        boolean[] seen = new boolean[6];
        for (int t : order) {
            if (t < 0 || t >= 6 || seen[t]) {
                return new PuzzleResult(false, false, 0, "Each of the 6 teams must appear exactly once.");
            }
            seen[t] = true;
        }
        for (int i = 0; i < 5; i++) {
            int a = order.get(i), b = order.get(i + 1);
            if (!TEAM_WIN_MATRIX[a][b]) {
                return new PuzzleResult(false, false, 0,
                        TEAM_NAMES[a] + " did NOT beat " + TEAM_NAMES[b] + "! Fix that link.");
            }
        }
        if (!always) {
            return new PuzzleResult(false, false, 0,
                    "By decrease-by-one insertion, a valid chain ALWAYS exists for any no-tie round-robin tournament!");
        }
        return new PuzzleResult(true, true, 1, "Valid tournament Hamiltonian path constructed and existence rule confirmed!");
    }

    private static PuzzleResult validatePolishFlag(Map<String, Object> sub) {
        List<Object> swaps = JsonUtil.asList(sub.get("swaps"));
        String[] arr = Arrays.copyOf(POLISH_INITIAL, POLISH_INITIAL.length);
        for (int i = 0; i < swaps.size(); i++) {
            List<Integer> pair = JsonUtil.intList(swaps.get(i));
            if (pair.size() != 2) {
                return new PuzzleResult(false, false, i, "Invalid swap entry at step " + (i + 1));
            }
            int a = pair.get(0), b = pair.get(1);
            if (a < 0 || a >= arr.length || b < 0 || b >= arr.length || a == b) {
                return new PuzzleResult(false, false, i, "Invalid checker indices in swap " + (i + 1));
            }
            String tmp = arr[a];
            arr[a] = arr[b];
            arr[b] = tmp;
        }
        for (int i = 0; i < 5; i++) {
            if (!"R".equals(arr[i])) {
                return new PuzzleResult(false, false, swaps.size(), "All Red checkers must precede all White checkers.");
            }
        }
        for (int i = 5; i < 10; i++) {
            if (!"W".equals(arr[i])) {
                return new PuzzleResult(false, false, swaps.size(), "All Red checkers must precede all White checkers.");
            }
        }
        if (swaps.size() > 3) {
            return new PuzzleResult(false, false, swaps.size(),
                    "Partitioned in " + swaps.size() + " swaps—reset and solve in the minimum 3 swaps!");
        }
        return new PuzzleResult(true, true, swaps.size(), "Optimal 3-swap Hoare two-pointer partition achieved!");
    }

    private static PuzzleResult validateChessboardColorings(Map<String, Object> sub) {
        int knightN2 = JsonUtil.integer(sub, "knightN2", -1);
        int knightGt2 = JsonUtil.integer(sub, "knightGt2", -1);
        String bishop = JsonUtil.str(sub, "bishopChoice", "");
        int king = JsonUtil.integer(sub, "king", -1);
        String rook = JsonUtil.str(sub, "rookChoice", "");

        if (knightN2 != 1 || knightGt2 != 2) {
            return new PuzzleResult(false, false, 0, "Knight needs 1 color on 2x2 (no threats possible) and 2 colors for n > 2.");
        }
        if (!"N".equalsIgnoreCase(bishop)) {
            return new PuzzleResult(false, false, 0, "Bishop threatens the entire main diagonal of n squares -> minimum n colors.");
        }
        if (king != 4) {
            return new PuzzleResult(false, false, 0, "King threatens every 2x2 block of 4 mutually adjacent squares -> minimum 4 colors.");
        }
        if (!"N".equalsIgnoreCase(rook)) {
            return new PuzzleResult(false, false, 0, "Rook threatens every square in a row/column -> minimum n colors (Latin square).");
        }

        List<Object> rawBoard = JsonUtil.asList(sub.get("rookBoard"));
        if (rawBoard.size() != 4) {
            return new PuzzleResult(false, false, 0, "Complete the 4x4 Rook Latin-Square coloring board using 4 colors.");
        }
        int[][] board = new int[4][4];
        for (int r = 0; r < 4; r++) {
            List<Integer> row = JsonUtil.intList(rawBoard.get(r));
            if (row.size() != 4) {
                return new PuzzleResult(false, false, 0, "Row " + (r + 1) + " of the 4x4 Rook board is incomplete.");
            }
            boolean[] used = new boolean[4];
            for (int c = 0; c < 4; c++) {
                int color = row.get(c);
                if (color < 0 || color > 3 || used[color]) {
                    return new PuzzleResult(false, false, 0, "Rook conflict or missing color in row " + (r + 1) + ".");
                }
                used[color] = true;
                board[r][c] = color;
            }
        }
        for (int c = 0; c < 4; c++) {
            boolean[] used = new boolean[4];
            for (int r = 0; r < 4; r++) {
                int color = board[r][c];
                if (used[color]) {
                    return new PuzzleResult(false, false, 0, "Rook conflict in column " + (c + 1) + ".");
                }
                used[color] = true;
            }
        }
        return new PuzzleResult(true, true, 16, "All 4 piece formulas and 4x4 Latin square verified!");
    }

    private static PuzzleResult validateBestTimeAlive(Map<String, Object> sub) {
        int maxAlive = JsonUtil.integer(sub, "maxAlive", -1);
        int startYear = JsonUtil.integer(sub, "startYear", -1);
        int endYear = JsonUtil.integer(sub, "endYear", -1);
        String tieRule = JsonUtil.str(sub, "tieRule", "");

        if (!"DEATH_FIRST".equalsIgnoreCase(tieRule)) {
            return new PuzzleResult(false, false, 0, "Check the problem statement: if A died the same year B was born, death occurs BEFORE birth.");
        }
        if (maxAlive != 6 || startYear != 1916 || endYear != 1934) {
            return new PuzzleResult(false, false, 0, "Sweep the open intervals carefully: count hits peak 6 from 1916 to 1934.");
        }
        return new PuzzleResult(true, true, 1, "Sweep-line peak verified: 6 scientists alive during (1916, 1934)!");
    }

    private static PuzzleResult validateFindTheRank(Map<String, Object> sub) {
        int rank = JsonUtil.integer(sub, "rank", -1);
        if (rank != 598) {
            return new PuzzleResult(false, false, 0, "Total words = 720. Count words after TURING (U***** and TURN**) and subtract from 720.");
        }
        return new PuzzleResult(true, true, 1, "Exact lexicographic rank: TURING is #598 of 720!");
    }

    private static PuzzleResult validateIcosianGame(Map<String, Object> sub) {
        List<Integer> cycle = JsonUtil.intList(sub.get("cycle"));
        if (cycle.size() == 21 && cycle.get(0).equals(cycle.get(20))) {
            cycle = cycle.subList(0, 20);
        }
        if (cycle.size() != 20) {
            return new PuzzleResult(false, false, cycle.size(),
                    "Visit all 20 cities (currently " + cycle.size() + ") and close the loop back to the start.");
        }
        CustomGraph<Integer> g = buildIcosianGraph();
        boolean[] seen = new boolean[20];
        for (int i = 0; i < 20; i++) {
            int u = cycle.get(i);
            int v = cycle.get((i + 1) % 20);
            if (u < 0 || u >= 20 || seen[u]) {
                return new PuzzleResult(false, false, cycle.size(), "City " + u + " is invalid or visited more than once.");
            }
            seen[u] = true;
            if (!g.hasEdge(u, v)) {
                return new PuzzleResult(false, false, cycle.size(),
                        "No edge connects city " + (u + 1) + " to city " + (v + 1) + ".");
            }
        }
        return new PuzzleResult(true, true, 20, "Hamiltonian circuit complete across all 20 Icosian cities!");
    }

    private static PuzzleResult validateFigureTracing(Map<String, Object> sub) {
        List<Integer> pathA = JsonUtil.intList(sub.get("pathA"));
        List<Integer> pathB = JsonUtil.intList(sub.get("pathB"));
        boolean cPossible = JsonUtil.bool(sub, "cPossible", true);
        int cOddCount = JsonUtil.integer(sub, "cOddCount", -1);

        String errA = verifyEulerTrace(15, FIG_A_EDGES, pathA, "Figure (a)");
        if (errA != null) {
            return new PuzzleResult(false, false, 0, errA);
        }
        String errB = verifyEulerTrace(12, FIG_B_EDGES, pathB, "Figure (b)");
        if (errB != null) {
            return new PuzzleResult(false, false, 0, errB);
        }
        if (cPossible) {
            return new PuzzleResult(false, false, 0, "Figure (c) has more than 2 odd-degree vertices—it cannot be traced in one stroke!");
        }
        if (cOddCount != 4) {
            return new PuzzleResult(false, false, 0, "Count every vertex in Figure (c) with an odd number of incident edges (there are 4 along the mast).");
        }
        return new PuzzleResult(true, true, pathA.size() + pathB.size() - 2,
                "Both Euler traces completed (20 & 21 edges) and Figure (c)'s 4 odd-degree vertices proven untraceable!");
    }

    private static String verifyEulerTrace(int nVerts, int[][] edges, List<Integer> path, String label) {
        if (path.size() != edges.length + 1) {
            return label + " must traverse all " + edges.length + " edges (currently " + Math.max(0, path.size() - 1) + ").";
        }
        CustomHashMap<String, Integer> edgeMap = new CustomHashMap<>();
        for (int i = 0; i < edges.length; i++) {
            int a = Math.min(edges[i][0], edges[i][1]);
            int b = Math.max(edges[i][0], edges[i][1]);
            edgeMap.put(a + "-" + b, i);
        }
        boolean[] used = new boolean[edges.length];
        for (int i = 0; i < path.size() - 1; i++) {
            int u = path.get(i);
            int v = path.get(i + 1);
            if (u < 0 || u >= nVerts || v < 0 || v >= nVerts) {
                return label + ": vertex out of range.";
            }
            String key = Math.min(u, v) + "-" + Math.max(u, v);
            Integer idx = edgeMap.get(key);
            if (idx == null) {
                return label + ": no edge between vertices " + (u + 1) + " and " + (v + 1) + ".";
            }
            if (used[idx]) {
                return label + ": edge " + (u + 1) + "-" + (v + 1) + " traced more than once.";
            }
            used[idx] = true;
        }
        return null;
    }

    private static PuzzleResult validateMagicSquareRevisited(Map<String, Object> sub) {
        int magicSum = JsonUtil.integer(sub, "magicSum", -1);
        int center = JsonUtil.integer(sub, "centerValue", -1);
        if (magicSum != 15 || center != 5) {
            return new PuzzleResult(false, false, 0, "Magic sum must be 15 and the center digit must be 5.");
        }
        List<Object> rawSquares = JsonUtil.asList(sub.get("squares"));
        if (rawSquares.size() != 8) {
            return new PuzzleResult(false, false, 0, "Store all 8 distinct 3x3 magic squares in the vault (currently " + rawSquares.size() + "/8).");
        }
        CustomHashMap<String, Boolean> distinct = new CustomHashMap<>();
        for (int s = 0; s < rawSquares.size(); s++) {
            List<Integer> sq = JsonUtil.intList(rawSquares.get(s));
            if (!isValidMagicSquare(sq)) {
                return new PuzzleResult(false, false, s, "Square #" + (s + 1) + " is not a valid 3x3 magic square of digits 1..9.");
            }
            StringBuilder sig = new StringBuilder();
            for (int v : sq) sig.append(v);
            if (distinct.containsKey(sig.toString())) {
                return new PuzzleResult(false, false, s, "Duplicate magic square detected at slot #" + (s + 1) + ".");
            }
            distinct.put(sig.toString(), Boolean.TRUE);
        }
        return new PuzzleResult(true, true, 8, "All 8 D4-symmetric order-3 magic squares forged!");
    }

    public static boolean isValidMagicSquare(List<Integer> sq) {
        if (sq == null || sq.size() != 9) return false;
        boolean[] seen = new boolean[10];
        for (int v : sq) {
            if (v < 1 || v > 9 || seen[v]) return false;
            seen[v] = true;
        }
        for (int r = 0; r < 3; r++) {
            if (sq.get(r * 3) + sq.get(r * 3 + 1) + sq.get(r * 3 + 2) != 15) return false;
        }
        for (int c = 0; c < 3; c++) {
            if (sq.get(c) + sq.get(3 + c) + sq.get(6 + c) != 15) return false;
        }
        if (sq.get(0) + sq.get(4) + sq.get(8) != 15) return false;
        return sq.get(2) + sq.get(4) + sq.get(6) == 15;
    }

    private static PuzzleResult validateCuttingStick(Map<String, Object> sub) {
        List<Object> cuts = JsonUtil.asList(sub.get("cuts"));
        if (cuts.isEmpty()) {
            return new PuzzleResult(false, false, 0, "Perform simultaneous cuts to reduce the 100-unit stick into 100 unit pieces.");
        }
        CustomHashMap<Integer, Integer> sticks = new CustomHashMap<>();
        sticks.put(100, 1);

        int step = 0;
        for (Object stepObj : cuts) {
            step++;
            List<Object> entries = JsonUtil.asList(stepObj);
            if (entries.isEmpty()) {
                return new PuzzleResult(false, false, step, "Cut #" + step + " did not slice any stick.");
            }
            // Apply all cuts in this simultaneous round against a snapshot of available counts
            CustomHashMap<Integer, Integer> toSub = new CustomHashMap<>();
            CustomHashMap<Integer, Integer> toAdd = new CustomHashMap<>();
            for (Object eObj : entries) {
                Map<String, Object> e = JsonUtil.asMap(eObj);
                int len = JsonUtil.integer(e, "len", 0);
                int qty = JsonUtil.integer(e, "qty", 0);
                int leftLen = JsonUtil.integer(e, "leftLen", 0);
                if (len <= 1 || qty <= 0 || leftLen < 1 || leftLen >= len) {
                    return new PuzzleResult(false, false, step, "Invalid cut parameter at step " + step + ".");
                }
                int prevSub = toSub.getOrDefault(len, 0);
                if (prevSub + qty > sticks.getOrDefault(len, 0)) {
                    return new PuzzleResult(false, false, step, "Step " + step + ": not enough sticks of length " + len + ".");
                }
                toSub.put(len, prevSub + qty);
                int rightLen = len - leftLen;
                toAdd.put(leftLen, toAdd.getOrDefault(leftLen, 0) + qty);
                toAdd.put(rightLen, toAdd.getOrDefault(rightLen, 0) + qty);
            }
            CustomArrayList<Integer> subKeys = toSub.keys();
            for (int i = 0; i < subKeys.size(); i++) {
                int len = subKeys.get(i);
                int rem = sticks.getOrDefault(len, 0) - toSub.get(len);
                if (rem <= 0) sticks.remove(len);
                else sticks.put(len, rem);
            }
            CustomArrayList<Integer> addKeys = toAdd.keys();
            for (int i = 0; i < addKeys.size(); i++) {
                int len = addKeys.get(i);
                sticks.put(len, sticks.getOrDefault(len, 0) + toAdd.get(len));
            }
        }

        if (sticks.size() != 1 || sticks.getOrDefault(1, 0) != 100) {
            return new PuzzleResult(false, false, step,
                    "All pieces must reach length 1 (currently " + sticks.getOrDefault(1, 0) + " unit pieces).");
        }
        if (step > 7) {
            return new PuzzleResult(false, false, step,
                    "Finished in " + step + " cuts, but 7 simultaneous halving cuts is the minimum! Reset and try halving.");
        }
        String formula = JsonUtil.str(sub, "formulaChoice", "");
        if (!"CEIL_LOG2_N".equalsIgnoreCase(formula)) {
            return new PuzzleResult(false, false, step, "Select the general minimum-cuts formula for length n.");
        }
        return new PuzzleResult(true, true, step, "Optimal 7-cut binary halving verified (ceil(log2 100) = 7)!");
    }

    // --- Real DSA Solvers ---

    public static CustomGraph<Integer> buildIcosianGraph() {
        CustomGraph<Integer> g = new CustomGraph<>(false);
        for (int i = 0; i < 20; i++) g.addVertex(i);
        for (int[] e : ICOSIAN_EDGES) g.addEdge(e[0], e[1]);
        return g;
    }

    public static CustomGraph<Integer> buildTournamentGraph() {
        CustomGraph<Integer> g = new CustomGraph<>(true);
        for (int i = 0; i < 6; i++) g.addVertex(i);
        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 6; j++) {
                if (TEAM_WIN_MATRIX[i][j]) g.addEdge(i, j);
            }
        }
        return g;
    }

    public static Map<String, Object> solve(int id) {
        Map<String, Object> out = new LinkedHashMap<>();
        switch (id) {
            case 22 -> {
                // Decrease-by-1 incremental insertion using CustomArrayList
                CustomGraph<Integer> g = buildTournamentGraph();
                CustomArrayList<Integer> chain = new CustomArrayList<>();
                chain.add(0);
                for (int team = 1; team < 6; team++) {
                    int insertIdx = chain.size();
                    for (int pos = 0; pos < chain.size(); pos++) {
                        if (g.hasEdge(team, chain.get(pos))) {
                            insertIdx = pos;
                            break;
                        }
                    }
                    chain.add(insertIdx, team);
                }
                out.put("algorithm", "Decrease-by-1 Incremental Insertion (CustomGraph + CustomArrayList)");
                out.put("order", chain.toList());
            }
            case 23 -> {
                String[] arr = Arrays.copyOf(POLISH_INITIAL, POLISH_INITIAL.length);
                List<List<Integer>> swaps = new ArrayList<>();
                int left = 0, right = arr.length - 1;
                while (true) {
                    while (left < arr.length && "R".equals(arr[left])) left++;
                    while (right >= 0 && "W".equals(arr[right])) right--;
                    if (left >= right) break;
                    String tmp = arr[left];
                    arr[left] = arr[right];
                    arr[right] = tmp;
                    swaps.add(List.of(left, right));
                }
                out.put("algorithm", "Two-Pointer Hoare Partition");
                out.put("swaps", swaps);
            }
            case 25 -> {
                record Event(int year, int delta, String name) {}
                CustomArrayList<Event> events = new CustomArrayList<>();
                for (Map<String, Object> s : getScientistsList()) {
                    String name = (String) s.get("name");
                    int b = (Integer) s.get("birth");
                    int d = (Integer) s.get("death");
                    events.add(new Event(b, +1, name));
                    events.add(new Event(d, -1, name));
                }
                // QuickSort: year ascending, DEATH (-1) before BIRTH (+1) on identical year
                SortingAlgorithms.quickSort(events, (a, b) -> {
                    if (a.year != b.year) return Integer.compare(a.year, b.year);
                    return Integer.compare(a.delta, b.delta);
                });
                int cur = 0, best = 0, startYear = 0, endYear = 0;
                boolean inPeak = false;
                List<Map<String, Object>> timeline = new ArrayList<>();
                for (int i = 0; i < events.size(); i++) {
                    Event e = events.get(i);
                    cur += e.delta;
                    timeline.add(Map.of("year", e.year, "delta", e.delta, "alive", cur, "name", e.name));
                    if (cur > best) {
                        best = cur;
                        startYear = e.year;
                        inPeak = true;
                    } else if (inPeak && cur < best) {
                        endYear = e.year;
                        inPeak = false;
                    }
                }
                out.put("algorithm", "Sweep-Line + QuickSort (SortingAlgorithms.quickSort)");
                out.put("maxAlive", best);
                out.put("startYear", startYear);
                out.put("endYear", endYear);
                out.put("events", timeline);
            }
            case 26 -> {
                char[] sorted = {'G', 'I', 'N', 'R', 'T', 'U'};
                String target = "TURING";
                int[] fact = {1, 1, 2, 6, 24, 120, 720};
                List<Character> avail = new ArrayList<>();
                for (char c : sorted) avail.add(c);
                int zeroIdx = 0;
                List<Map<String, Object>> steps = new ArrayList<>();
                for (int i = 0; i < target.length(); i++) {
                    char ch = target.charAt(i);
                    int pos = avail.indexOf(ch);
                    int weight = fact[target.length() - 1 - i];
                    zeroIdx += pos * weight;
                    steps.add(Map.of("letter", String.valueOf(ch), "smallerCount", pos, "factorial", weight, "contrib", pos * weight));
                    avail.remove(pos);
                }
                out.put("algorithm", "Factoradic Permutation Ranking");
                out.put("rank", zeroIdx + 1);
                out.put("steps", steps);
            }
            case 27 -> {
                CustomGraph<Integer> g = buildIcosianGraph();
                List<Integer> cycle = new ArrayList<>();
                boolean[] vis = new boolean[20];
                cycle.add(0);
                vis[0] = true;
                findHamiltonianCycle(g, 0, cycle, vis);
                out.put("algorithm", "Pruned Backtracking DFS (CustomGraph)");
                out.put("cycle", cycle);
            }
            case 28 -> {
                List<Integer> pathA = hierholzer(15, FIG_A_EDGES, 0);
                List<Integer> pathB = hierholzer(12, FIG_B_EDGES, 2); // starts at odd vertex 2 (book #3)
                CustomGraph<Integer> gc = new CustomGraph<>(false);
                for (int i = 0; i < 10; i++) gc.addVertex(i);
                for (int[] e : FIG_C_EXACT_EDGES) gc.addEdge(e[0], e[1]);
                List<Integer> oddVerts = new ArrayList<>();
                for (int i = 0; i < 10; i++) {
                    if (gc.degree(i) % 2 == 1) oddVerts.add(i);
                }
                CustomDisjointSet dsuA = new CustomDisjointSet(15);
                for (int[] e : FIG_A_EDGES) dsuA.union(e[0], e[1]);
                out.put("algorithm", "Hierholzer Eulerian Algorithm (CustomStack + CustomGraph + CustomDisjointSet)");
                out.put("pathA", pathA);
                out.put("pathB", pathB);
                out.put("connectedA", dsuA.componentCount() == 1);
                out.put("cOddVertices", oddVerts);
                out.put("cOddCount", oddVerts.size());
            }
            case 29 -> {
                List<List<Integer>> all = new ArrayList<>();
                int[] grid = new int[9];
                boolean[] used = new boolean[10];
                int[] nodesVisited = {0};
                backtrackMagic(grid, used, 0, all, nodesVisited);
                out.put("algorithm", "Pruned Backtracking Search (vs 9! = 362,880 exhaustive)");
                out.put("nodesVisited", nodesVisited[0]);
                out.put("squares", all);
            }
            case 30 -> {
                CustomHashMap<Integer, Integer> sticks = new CustomHashMap<>();
                sticks.put(100, 1);
                List<List<Map<String, Object>>> cuts = new ArrayList<>();
                while (true) {
                    List<Map<String, Object>> round = new ArrayList<>();
                    CustomArrayList<Integer> lens = sticks.keys();
                    for (int i = 0; i < lens.size(); i++) {
                        int len = lens.get(i);
                        if (len > 1) {
                            int qty = sticks.get(len);
                            int leftLen = len / 2;
                            round.add(Map.of("len", len, "qty", qty, "leftLen", leftLen));
                        }
                    }
                    if (round.isEmpty()) break;
                    cuts.add(round);
                    for (Map<String, Object> c : round) {
                        int len = (Integer) c.get("len");
                        int qty = (Integer) c.get("qty");
                        int leftLen = (Integer) c.get("leftLen");
                        sticks.remove(len);
                        sticks.put(leftLen, sticks.getOrDefault(leftLen, 0) + qty);
                        sticks.put(len - leftLen, sticks.getOrDefault(len - leftLen, 0) + qty);
                    }
                }
                out.put("algorithm", "Decrease-by-Half Simultaneous Cutting");
                out.put("minCuts", cuts.size());
                out.put("cuts", cuts);
            }
            default -> {
                out.put("algorithm", "Constructive / Formula Strategy");
                out.put("puzzleId", id);
            }
        }
        return out;
    }

    private static boolean findHamiltonianCycle(CustomGraph<Integer> g, int cur, List<Integer> path, boolean[] vis) {
        if (path.size() == 20) {
            return g.hasEdge(cur, path.get(0));
        }
        CustomArrayList<Integer> nbrs = g.neighbors(cur);
        for (int i = 0; i < nbrs.size(); i++) {
            int nxt = nbrs.get(i);
            if (!vis[nxt]) {
                vis[nxt] = true;
                path.add(nxt);
                if (findHamiltonianCycle(g, nxt, path, vis)) return true;
                path.remove(path.size() - 1);
                vis[nxt] = false;
            }
        }
        return false;
    }

    private static List<Integer> hierholzer(int n, int[][] edges, int start) {
        @SuppressWarnings("unchecked")
        List<int[]>[] adj = new List[n];
        for (int i = 0; i < n; i++) adj[i] = new ArrayList<>();
        for (int eid = 0; eid < edges.length; eid++) {
            int u = edges[eid][0], v = edges[eid][1];
            adj[u].add(new int[]{v, eid});
            adj[v].add(new int[]{u, eid});
        }
        boolean[] used = new boolean[edges.length];
        int[] ptr = new int[n];
        CustomStack<Integer> stack = new CustomStack<>();
        CustomArrayList<Integer> circuit = new CustomArrayList<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            int u = stack.peek();
            while (ptr[u] < adj[u].size() && used[adj[u].get(ptr[u])[1]]) {
                ptr[u]++;
            }
            if (ptr[u] == adj[u].size()) {
                circuit.add(stack.pop());
            } else {
                int[] edge = adj[u].get(ptr[u]++);
                used[edge[1]] = true;
                stack.push(edge[0]);
            }
        }
        List<Integer> rev = new ArrayList<>(circuit.size());
        for (int i = circuit.size() - 1; i >= 0; i--) {
            rev.add(circuit.get(i));
        }
        return rev;
    }

    private static void backtrackMagic(int[] g, boolean[] used, int pos, List<List<Integer>> out, int[] nodes) {
        nodes[0]++;
        if (pos == 9) {
            if (g[2] + g[4] + g[6] == 15 && g[0] + g[4] + g[8] == 15) {
                List<Integer> sq = new ArrayList<>(9);
                for (int v : g) sq.add(v);
                out.add(sq);
            }
            return;
        }
        // Center cell pruning: center must be 5
        if (pos == 4) {
            if (!used[5]) {
                used[5] = true;
                g[4] = 5;
                if (g[3] + g[4] <= 14) {
                    backtrackMagic(g, used, 5, out, nodes);
                }
                used[5] = false;
            }
            return;
        }
        for (int d = 1; d <= 9; d++) {
            if (used[d]) continue;
            g[pos] = d;
            // Prune completed rows and columns
            if (pos == 2 && g[0] + g[1] + g[2] != 15) continue;
            if (pos == 5 && g[3] + g[4] + g[5] != 15) continue;
            if (pos == 6 && g[0] + g[3] + g[6] != 15) continue;
            if (pos == 7 && g[1] + g[4] + g[7] != 15) continue;
            if (pos == 8 && (g[6] + g[7] + g[8] != 15 || g[2] + g[5] + g[8] != 15)) continue;
            used[d] = true;
            backtrackMagic(g, used, pos + 1, out, nodes);
            used[d] = false;
        }
    }
}
