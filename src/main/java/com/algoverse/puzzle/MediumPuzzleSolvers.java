package com.algoverse.puzzle;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomHashMap;
import com.algoverse.dsa.CustomQueue;
import com.algoverse.dsa.SortingAlgorithms;
import com.algoverse.util.JsonUtil;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Validators, adversarial action handlers, and real DSA solvers for Medium Puzzles #11 - #20.
 */
public final class MediumPuzzleSolvers {
    private static final SecureRandom RNG = new SecureRandom();

    private MediumPuzzleSolvers() {}

    public static final int[][] TRIANGLE = {
            {5},
            {12, 8},
            {9, 7, 11},
            {4, 6, 10, 8},
            {8, 15, 3, 7, 14},
            {2, 5, 6, 4, 9, 13}
    };

    public static Map<String, Object> startActionState(int id) {
        Map<String, Object> s = new LinkedHashMap<>();
        if (id == 11) {
            List<Integer> cands = new ArrayList<>();
            for (int i = 1; i <= 10; i++) cands.add(i);
            s.put("candidates", cands);
            s.put("secretStack", 1 + RNG.nextInt(10));
            s.put("weighings", new ArrayList<Map<String, Object>>());
        }
        return s;
    }

    public static Map<String, Object> handleAction(int id, Map<String, Object> state, Map<String, Object> payload) {
        if (id == 11) {
            return handleStackCoinsAction(state, payload);
        }
        throw new IllegalArgumentException("Puzzle #" + id + " has no interactive action endpoint");
    }

    private static Map<String, Object> handleStackCoinsAction(Map<String, Object> state, Map<String, Object> payload) {
        String action = JsonUtil.str(payload, "action", "weigh").toLowerCase();
        if ("reset".equals(action)) {
            state.clear();
            state.putAll(startActionState(11));
            return new LinkedHashMap<>(state);
        }
        List<Integer> counts = JsonUtil.intList(payload.get("counts"));
        if (counts.size() != 10) {
            throw new IllegalArgumentException("Provide coin counts for all 10 stacks.");
        }
        int totalCoins = 0;
        for (int i = 0; i < 10; i++) {
            int c = counts.get(i);
            if (c < 0 || c > 10) {
                throw new IllegalArgumentException("Stack #" + (i + 1) + " count must be between 0 and 10.");
            }
            totalCoins += c;
        }
        if (totalCoins == 0) {
            throw new IllegalArgumentException("Place at least 1 coin on the analytical scale.");
        }

        List<Integer> cands = JsonUtil.intList(state.get("candidates"));
        int secret = JsonUtil.integer(state, "secretStack", 1);

        // Group surviving candidates by how many coins were taken from them using CustomHashMap
        CustomHashMap<Integer, List<Integer>> groups = new CustomHashMap<>();
        for (int stackId : cands) {
            int c = counts.get(stackId - 1);
            List<Integer> g = groups.get(c);
            if (g == null) {
                g = new ArrayList<>();
                groups.put(c, g);
            }
            g.add(stackId);
        }

        // Adversary chooses the excess gram count with the most candidates (tie-break: secretStack's group)
        int chosenExcess = -1;
        int bestSize = -1;
        CustomArrayList<Integer> keys = groups.keys();
        for (int i = 0; i < keys.size(); i++) {
            int k = keys.get(i);
            List<Integer> g = groups.get(k);
            if (g.size() > bestSize || (g.size() == bestSize && g.contains(secret))) {
                bestSize = g.size();
                chosenExcess = k;
            }
        }
        List<Integer> nextCands = groups.get(chosenExcess);
        int weight = 10 * totalCoins + chosenExcess;

        List<Object> weighings = new ArrayList<>(JsonUtil.asList(state.get("weighings")));
        Map<String, Object> rec = new LinkedHashMap<>();
        rec.put("step", weighings.size() + 1);
        rec.put("counts", counts);
        rec.put("totalCoins", totalCoins);
        rec.put("weight", weight);
        rec.put("excessGrams", chosenExcess);
        rec.put("remaining", nextCands);
        weighings.add(rec);

        state.put("candidates", nextCands);
        state.put("weighings", weighings);
        state.put("lastWeight", weight);
        state.put("lastExcess", chosenExcess);
        return new LinkedHashMap<>(state);
    }

    public static PuzzleResult validate(int id, Map<String, Object> sub, Map<String, Object> actionState) {
        return switch (id) {
            case 11 -> validateStackOfFakeCoins(sub, actionState);
            case 12 -> validateQuestionableTiling(sub);
            case 13 -> validateBlockedPaths(sub);
            case 14 -> validateChessboardReassembly(sub);
            case 15 -> validateTrominoTilings(sub);
            case 16 -> validateMakingPancakes(sub);
            case 17 -> validateKingsReach(sub);
            case 18 -> validateCornerToCorner(sub);
            case 19 -> validatePageNumbering(sub);
            case 20 -> validateMaxSumDescent(sub);
            default -> new PuzzleResult(false, false, 0, "Unknown medium puzzle #" + id);
        };
    }

    private static PuzzleResult validateStackOfFakeCoins(Map<String, Object> sub, Map<String, Object> actionState) {
        int minWeighings = JsonUtil.integer(sub, "minWeighings", -1);
        int accused = JsonUtil.integer(sub, "accusedStack", -1);
        List<Integer> cands = JsonUtil.intList(actionState.get("candidates"));
        List<Object> weighings = JsonUtil.asList(actionState.get("weighings"));

        if (minWeighings != 1) {
            return new PuzzleResult(false, false, weighings.size(),
                    "With an analytical scale giving exact weight, you can solve this in fewer weighings!");
        }
        if (weighings.isEmpty()) {
            return new PuzzleResult(false, false, 0, "Weigh a sample on the analytical scale first.");
        }
        if (weighings.size() > 1) {
            return new PuzzleResult(false, false, weighings.size(),
                    "You used " + weighings.size() + " weighings. Reset and identify the fake stack in exactly 1 weighing!");
        }
        if (cands.size() != 1) {
            return new PuzzleResult(false, false, weighings.size(),
                    "Sample counts had collisions! Surviving stacks: " + cands + ". Use 10 distinct counts.");
        }
        if (accused != cands.get(0)) {
            return new PuzzleResult(false, false, weighings.size(),
                    "Your weighing isolated Stack #" + cands.get(0) + ", not Stack #" + accused + ".");
        }
        return new PuzzleResult(true, true, 1,
                "Single-weighing weighted sample! Stack #" + accused + " uniquely identified.");
    }

    private static PuzzleResult validateQuestionableTiling(Map<String, Object> sub) {
        boolean possible = JsonUtil.bool(sub, "possible", true);
        String reason = JsonUtil.str(sub, "reasonChoice", "");
        if (possible) {
            return new PuzzleResult(false, false, 0, "Try tiling from the top-left corner—every domino avoids a 2x2 square only by forcing a staircase!");
        }
        if (!"FORCED_STAIRCASE".equalsIgnoreCase(reason)) {
            return new PuzzleResult(false, false, 0, "Select the true contradiction proof.");
        }
        return new PuzzleResult(true, true, 1, "Contradiction verified: forced diagonal staircase traps the final domino into a 2x2 square.");
    }

    private static PuzzleResult validateBlockedPaths(Map<String, Object> sub) {
        int answer = JsonUtil.integer(sub, "answer", -1);
        List<Object> rawGrid = JsonUtil.asList(sub.get("grid"));
        int[][] expected = computeBlockedPathsDp();
        if (rawGrid.size() == 4) {
            for (int r = 0; r < 4; r++) {
                List<Integer> row = JsonUtil.intList(rawGrid.get(r));
                if (row.size() != 5) {
                    return new PuzzleResult(false, false, 0, "Incomplete DP table row " + (r + 1));
                }
                for (int c = 0; c < 5; c++) {
                    if (r == 2 && c == 2) continue;
                    if (row.get(c) != expected[r][c]) {
                        return new PuzzleResult(false, false, 0,
                                "DP cell (" + (r + 1) + "," + (c + 1) + ") has " + row.get(c) + ", expected sum of above + left.");
                    }
                }
            }
        } else {
            return new PuzzleResult(false, false, 0, "Fill out the 4x5 DP intersection grid.");
        }
        if (answer != 17) {
            return new PuzzleResult(false, false, 0, "Intersection B has a different path total—check the bottom-right DP cell.");
        }
        return new PuzzleResult(true, true, 1, "2D Dynamic Programming complete: 17 shortest paths to B!");
    }

    private static PuzzleResult validateChessboardReassembly(Map<String, Object> sub) {
        List<Integer> hCuts = JsonUtil.intList(sub.get("hCuts"));
        List<Integer> vCuts = JsonUtil.intList(sub.get("vCuts"));
        int minPieces = JsonUtil.integer(sub, "minPieces", -1);

        boolean[] hCut = new boolean[7];
        boolean[] vCut = new boolean[7];
        int hCount = 0, vCount = 0;
        for (int h : hCuts) {
            if (h >= 0 && h < 7 && !hCut[h]) {
                hCut[h] = true;
                hCount++;
            }
        }
        for (int v : vCuts) {
            if (v >= 0 && v < 7 && !vCut[v]) {
                vCut[v] = true;
                vCount++;
            }
        }

        // Check that no uncut adjacent cells share the same color
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int col = ((r / 2) + (c / 2)) & 1;
                if (c < 7 && !vCut[c]) {
                    int rightCol = ((r / 2) + ((c + 1) / 2)) & 1;
                    if (col == rightCol) {
                        return new PuzzleResult(false, false, hCount + vCount,
                                "Horizontal same-color pair at row " + (r + 1) + ", cols " + (c + 1) + "-" + (c + 2) + " must be separated by a vertical cut.");
                    }
                }
                if (r < 7 && !hCut[r]) {
                    int downCol = (((r + 1) / 2) + (c / 2)) & 1;
                    if (col == downCol) {
                        return new PuzzleResult(false, false, hCount + vCount,
                                "Vertical same-color pair at col " + (c + 1) + ", rows " + (r + 1) + "-" + (r + 2) + " must be separated by a horizontal cut.");
                    }
                }
            }
        }

        int pieces = (hCount + 1) * (vCount + 1);
        if (minPieces != 25 || pieces != 25) {
            return new PuzzleResult(false, false, hCount + vCount,
                    "Your cuts produce " + pieces + " pieces, but the minimum possible is 25 (4 horizontal + 4 vertical cuts).");
        }
        return new PuzzleResult(true, true, hCount + vCount, "Exact 25-piece chessboard dissection verified!");
    }

    private static PuzzleResult validateTrominoTilings(Map<String, Object> sub) {
        boolean partA = JsonUtil.bool(sub, "partA", true);
        boolean partB = JsonUtil.bool(sub, "partB", true);
        boolean partC = JsonUtil.bool(sub, "partC", false);
        String reasonB = JsonUtil.str(sub, "reasonB", "");

        if (partA) return new PuzzleResult(false, false, 0, "Part (a) fails at n = 1: test a 3x3 board with right trominoes!");
        if (partB) return new PuzzleResult(false, false, 0, "Part (b) fails: check if 5^(2n) is divisible by 3.");
        if (!partC) return new PuzzleResult(false, false, 0, "Part (c) IS possible: every 6^n x 6^n board partitions into 2x3 blocks!");
        if (!"NOT_DIV_3".equalsIgnoreCase(reasonB)) {
            return new PuzzleResult(false, false, 0, "Select why 5^n x 5^n cannot be tiled by 3-square trominoes.");
        }

        // Validate 2x3 block tiled by 2 right trominoes
        List<Object> tiles = JsonUtil.asList(sub.get("blockTiles"));
        if (tiles.size() != 2) {
            return new PuzzleResult(false, false, 0, "Tile the 2x3 building block with 2 right L-trominoes.");
        }
        boolean[][] covered = new boolean[2][3];
        for (int t = 0; t < 2; t++) {
            List<Object> cells = JsonUtil.asList(tiles.get(t));
            if (cells.size() != 3) {
                return new PuzzleResult(false, false, 0, "Each tromino must cover exactly 3 cells.");
            }
            int minR = 99, maxR = -1, minC = 99, maxC = -1;
            for (Object cellObj : cells) {
                List<Integer> rc = JsonUtil.intList(cellObj);
                if (rc.size() != 2) return new PuzzleResult(false, false, 0, "Invalid cell coordinate.");
                int r = rc.get(0), c = rc.get(1);
                if (r < 0 || r >= 2 || c < 0 || c >= 3) {
                    return new PuzzleResult(false, false, 0, "Tromino cell out of 2x3 bounds.");
                }
                if (covered[r][c]) {
                    return new PuzzleResult(false, false, 0, "Trominoes overlap at (" + r + "," + c + ").");
                }
                covered[r][c] = true;
                minR = Math.min(minR, r); maxR = Math.max(maxR, r);
                minC = Math.min(minC, c); maxC = Math.max(maxC, c);
            }
            if ((maxR - minR) != 1 || (maxC - minC) != 1) {
                return new PuzzleResult(false, false, 0, "Tromino #" + (t + 1) + " must be an L-shaped right tromino (2x2 bounding box).");
            }
        }
        return new PuzzleResult(true, true, 2, "Tromino tilings proven and 2x3 divide-and-conquer kernel tiled!");
    }

    private static PuzzleResult validateMakingPancakes(Map<String, Object> sub) {
        List<Object> rounds = JsonUtil.asList(sub.get("rounds"));
        if (rounds.isEmpty()) {
            return new PuzzleResult(false, false, 0, "Cook all 3 pancakes on both sides in the skillet.");
        }
        boolean[][] cooked = new boolean[3][2];
        int step = 0;
        for (Object rObj : rounds) {
            step++;
            List<Object> slots = JsonUtil.asList(rObj);
            if (slots.isEmpty() || slots.size() > 2) {
                return new PuzzleResult(false, false, step, "Minute " + step + ": skillet holds 1 or 2 pancakes.");
            }
            int prevId = -1;
            for (Object sObj : slots) {
                Map<String, Object> slot = JsonUtil.asMap(sObj);
                int pid = JsonUtil.integer(slot, "id", -1);
                int side = JsonUtil.integer(slot, "side", -1);
                if (pid < 0 || pid > 2 || (side != 0 && side != 1)) {
                    return new PuzzleResult(false, false, step, "Minute " + step + ": invalid pancake or side.");
                }
                if (pid == prevId) {
                    return new PuzzleResult(false, false, step, "Minute " + step + ": cannot fry the same pancake twice simultaneously.");
                }
                prevId = pid;
                cooked[pid][side] = true;
            }
        }
        for (int p = 0; p < 3; p++) {
            if (!cooked[p][0] || !cooked[p][1]) {
                return new PuzzleResult(false, false, step, "Pancake #" + (p + 1) + " is not cooked on both sides yet!");
            }
        }
        if (step > 3) {
            return new PuzzleResult(false, false, step, "You cooked all 3 in " + step + " minutes—interleave them to finish in 3 minutes!");
        }
        int timeN1 = JsonUtil.integer(sub, "timeN1", -1);
        String formula = JsonUtil.str(sub, "formulaChoice", "");
        if (timeN1 != 2) {
            return new PuzzleResult(false, false, step, "A single pancake (n = 1) has 2 sides and cannot share the skillet, so it takes 2 minutes!");
        }
        if (!"N".equalsIgnoreCase(formula)) {
            return new PuzzleResult(false, false, step, "Select the optimal frying time formula for any n > 1.");
        }
        return new PuzzleResult(true, true, step, "Optimal 3-minute skillet schedule and n > 1 rule verified!");
    }

    private static PuzzleResult validateKingsReach(Map<String, Object> sub) {
        int f8n1 = JsonUtil.integer(sub, "formula8N1", -1);
        String f8 = JsonUtil.str(sub, "formula8Choice", "");
        String f4 = JsonUtil.str(sub, "formula4Choice", "");
        int t8n5 = JsonUtil.integer(sub, "test8N5", -1);
        int t4n5 = JsonUtil.integer(sub, "test4N5", -1);

        if (f8n1 != 8) {
            return new PuzzleResult(false, false, 0, "For n = 1, the king must leave its starting square and can reach 8 adjacent squares (not 9).");
        }
        if (!"(2N+1)^2".equalsIgnoreCase(f8)) {
            return new PuzzleResult(false, false, 0, "Check the 8-direction formula for n > 1.");
        }
        if (!"(N+1)^2".equalsIgnoreCase(f4)) {
            return new PuzzleResult(false, false, 0, "Check the 4-direction (no diagonals) parity formula.");
        }
        if (t8n5 != 121 || t4n5 != 36) {
            return new PuzzleResult(false, false, 0, "Evaluate both formulas for n = 5: (2*5+1)^2 = 121 and (5+1)^2 = 36.");
        }
        return new PuzzleResult(true, true, 1, "King's Reach formulas & n=1 edge case verified!");
    }

    private static PuzzleResult validateCornerToCorner(Map<String, Object> sub) {
        boolean possible = JsonUtil.bool(sub, "possible", true);
        int movesNeeded = JsonUtil.integer(sub, "movesNeeded", -1);
        String reason = JsonUtil.str(sub, "reasonChoice", "");
        if (possible) {
            return new PuzzleResult(false, false, 0, "Count the number of jumps needed (63) and track how square color alternates every jump.");
        }
        if (movesNeeded != 63) {
            return new PuzzleResult(false, false, 0, "Visiting 64 squares takes 64 - 1 = 63 jumps.");
        }
        if (!"SAME_COLOR_ODD_MOVES".equalsIgnoreCase(reason)) {
            return new PuzzleResult(false, false, 0, "Select the true coloring invariant explanation.");
        }
        return new PuzzleResult(true, true, 1, "Coloring parity invariant proven: 63 odd moves cannot connect same-color corners!");
    }

    private static PuzzleResult validatePageNumbering(Map<String, Object> sub) {
        int pages = JsonUtil.integer(sub, "pages", -1);
        if (pages != 562) {
            return new PuzzleResult(false, false, 0, "189 + 3*(N - 99) = 1578. Solve carefully for N!");
        }
        return new PuzzleResult(true, true, 1, "Exact match: 562 pages use 1,578 digits!");
    }

    private static PuzzleResult validateMaxSumDescent(Map<String, Object> sub) {
        List<Integer> cols = JsonUtil.intList(sub.get("pathCols"));
        if (cols.size() != TRIANGLE.length) {
            return new PuzzleResult(false, false, 0, "Trace a complete 6-row path from apex to base.");
        }
        if (cols.get(0) != 0) {
            return new PuzzleResult(false, false, 0, "Path must start at the apex (row 1, col 1).");
        }
        int sum = TRIANGLE[0][0];
        for (int r = 1; r < TRIANGLE.length; r++) {
            int prev = cols.get(r - 1);
            int cur = cols.get(r);
            if (cur != prev && cur != prev + 1) {
                return new PuzzleResult(false, false, r, "Row " + (r + 1) + " choice is not adjacent to the previous node.");
            }
            if (cur < 0 || cur >= TRIANGLE[r].length) {
                return new PuzzleResult(false, false, r, "Invalid column at row " + (r + 1));
            }
            sum += TRIANGLE[r][cur];
        }
        int optimalSum = computeMaxTriangleSum();
        if (sum < optimalSum) {
            return new PuzzleResult(false, false, cols.size(),
                    "Your path sums to " + sum + ", which is less than the maximum sum! (Tip: don't fall for the greedy trap at row 2.)");
        }
        return new PuzzleResult(true, true, cols.size(),
                "Optimal Dynamic Programming descent! Maximum sum = " + sum + ".");
    }

    // --- Real DSA Solvers ---

    public static int[][] computeBlockedPathsDp() {
        int[][] dp = new int[4][5];
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 5; c++) {
                if (r == 2 && c == 2) {
                    dp[r][c] = 0;
                } else if (r == 0 && c == 0) {
                    dp[r][c] = 1;
                } else {
                    int up = r > 0 ? dp[r - 1][c] : 0;
                    int left = c > 0 ? dp[r][c - 1] : 0;
                    dp[r][c] = up + left;
                }
            }
        }
        return dp;
    }

    public static int computeMaxTriangleSum() {
        int rows = TRIANGLE.length;
        int[][] dp = new int[rows][];
        for (int r = 0; r < rows; r++) {
            dp[r] = new int[TRIANGLE[r].length];
        }
        dp[0][0] = TRIANGLE[0][0];
        for (int r = 1; r < rows; r++) {
            for (int c = 0; c < TRIANGLE[r].length; c++) {
                int bestPrev = 0;
                if (c < TRIANGLE[r - 1].length) bestPrev = Math.max(bestPrev, dp[r - 1][c]);
                if (c - 1 >= 0) bestPrev = Math.max(bestPrev, dp[r - 1][c - 1]);
                dp[r][c] = TRIANGLE[r][c] + bestPrev;
            }
        }
        int best = 0;
        for (int v : dp[rows - 1]) best = Math.max(best, v);
        return best;
    }

    public static long digitsForPages(long n) {
        if (n <= 0) return 0;
        if (n <= 9) return n;
        if (n <= 99) return 9 + 2 * (n - 9);
        return 189 + 3 * (n - 99);
    }

    public static Map<String, Object> solve(int id) {
        Map<String, Object> out = new LinkedHashMap<>();
        switch (id) {
            case 12 -> {
                // Forced staircase coordinates from (0,0)-(0,1)
                List<Map<String, Object>> steps = new ArrayList<>();
                steps.add(Map.of("r1", 0, "c1", 0, "r2", 0, "c2", 1, "label", "1"));
                int label = 2;
                for (int k = 0; k < 6; k++) {
                    steps.add(Map.of("r1", k + 1, "c1", k, "r2", k + 2, "c2", k, "label", String.valueOf(label++)));
                    steps.add(Map.of("r1", k + 1, "c1", k + 1, "r2", k + 1, "c2", k + 2, "label", String.valueOf(label++)));
                }
                out.put("algorithm", "Proof by Contradiction (Forced Domino Cascade)");
                out.put("possible", false);
                out.put("forcedDominoes", steps);
            }
            case 13 -> {
                out.put("algorithm", "Bottom-Up 2D Dynamic Programming");
                out.put("grid", computeBlockedPathsDp());
                out.put("answer", 17);
            }
            case 17 -> {
                // Exact-depth BFS on infinite grid centered at (0,0) for n=1..3
                List<Map<String, Object>> layers8 = new ArrayList<>();
                List<Map<String, Object>> layers4 = new ArrayList<>();
                for (int n = 1; n <= 3; n++) {
                    layers8.add(Map.of("n", n, "count", bfsKingExactSteps(n, true)));
                    layers4.add(Map.of("n", n, "count", bfsKingExactSteps(n, false)));
                }
                out.put("algorithm", "Exact-Depth Parity BFS (CustomQueue)");
                out.put("layers8", layers8);
                out.put("layers4", layers4);
            }
            case 19 -> {
                long pages = SortingAlgorithms.binarySearchFirst(1, 999, p -> digitsForPages(p) >= 1578);
                out.put("algorithm", "Parametric Binary Search (SortingAlgorithms.binarySearchFirst)");
                out.put("pages", pages);
                out.put("d1", 9);
                out.put("d2", 180);
                out.put("d3", 1389);
            }
            case 20 -> {
                int rows = TRIANGLE.length;
                int[][] dp = new int[rows][];
                int[][] parentCol = new int[rows][];
                for (int r = 0; r < rows; r++) {
                    dp[r] = new int[TRIANGLE[r].length];
                    parentCol[r] = new int[TRIANGLE[r].length];
                }
                dp[0][0] = TRIANGLE[0][0];
                for (int r = 1; r < rows; r++) {
                    for (int c = 0; c < TRIANGLE[r].length; c++) {
                        int left = (c - 1 >= 0) ? dp[r - 1][c - 1] : -1;
                        int right = (c < TRIANGLE[r - 1].length) ? dp[r - 1][c] : -1;
                        if (left >= right) {
                            dp[r][c] = TRIANGLE[r][c] + left;
                            parentCol[r][c] = c - 1;
                        } else {
                            dp[r][c] = TRIANGLE[r][c] + right;
                            parentCol[r][c] = c;
                        }
                    }
                }
                int bestCol = 0;
                for (int c = 1; c < dp[rows - 1].length; c++) {
                    if (dp[rows - 1][c] > dp[rows - 1][bestCol]) bestCol = c;
                }
                int[] pathCols = new int[rows];
                int cur = bestCol;
                for (int r = rows - 1; r >= 0; r--) {
                    pathCols[r] = cur;
                    if (r > 0) cur = parentCol[r][cur];
                }
                out.put("algorithm", "Triangle Dynamic Programming");
                out.put("dpTable", dp);
                out.put("pathCols", pathCols);
                out.put("maxSum", dp[rows - 1][bestCol]);
            }
            default -> {
                out.put("algorithm", "Transform / Invariant / Decrease-and-Conquer");
                out.put("puzzleId", id);
            }
        }
        return out;
    }

    private static int bfsKingExactSteps(int targetSteps, boolean allowDiagonal) {
        int[][] dirs8 = {{-1,-1},{-1,0},{-1,1},{0,-1},{0,1},{1,-1},{1,0},{1,1}};
        int[][] dirs4 = {{-1,0},{1,0},{0,-1},{0,1}};
        int[][] dirs = allowDiagonal ? dirs8 : dirs4;

        CustomHashMap<String, Boolean> current = new CustomHashMap<>();
        current.put("0,0", Boolean.TRUE);
        for (int step = 0; step < targetSteps; step++) {
            CustomHashMap<String, Boolean> next = new CustomHashMap<>();
            CustomQueue<String> q = new CustomQueue<>();
            CustomArrayList<String> keys = current.keys();
            for (int i = 0; i < keys.size(); i++) q.enqueue(keys.get(i));
            while (!q.isEmpty()) {
                String[] parts = q.dequeue().split(",");
                int r = Integer.parseInt(parts[0]);
                int c = Integer.parseInt(parts[1]);
                for (int[] d : dirs) {
                    next.put((r + d[0]) + "," + (c + d[1]), Boolean.TRUE);
                }
            }
            current = next;
        }
        return current.size();
    }
}
