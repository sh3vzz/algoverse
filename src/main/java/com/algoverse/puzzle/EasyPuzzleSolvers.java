package com.algoverse.puzzle;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomDisjointSet;
import com.algoverse.dsa.CustomHashMap;
import com.algoverse.dsa.CustomMinHeap;
import com.algoverse.dsa.CustomQueue;
import com.algoverse.dsa.CustomStack;
import com.algoverse.util.JsonUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Validators, adversarial action handlers, and real DSA solvers for Easy Puzzles #1 - #10.
 */
public final class EasyPuzzleSolvers {
    private EasyPuzzleSolvers() {}

    public static final int[][] ROW_COL_INITIAL = {
            {1, 2, 3, 4},
            {5, 6, 7, 8},
            {9, 10, 11, 12},
            {13, 14, 15, 16}
    };

    public static final int[][] ROW_COL_TARGET = {
            {12, 10, 11, 9},
            {16, 14, 5, 13},
            {8, 6, 7, 15},
            {4, 2, 3, 1}
    };

    // --- Action State Support (#2 Glove Selection, #10 Fake Among Eight Coins) ---

    public static Map<String, Object> startActionState(int id) {
        Map<String, Object> s = new LinkedHashMap<>();
        if (id == 2) {
            // Remaining gloves: 5 black, 3 brown, 2 gray (L and R)
            s.put("remBlackL", 5);
            s.put("remBlackR", 5);
            s.put("remBrownL", 3);
            s.put("remBrownR", 3);
            s.put("remGrayL", 2);
            s.put("remGrayR", 2);
            s.put("drawn", new ArrayList<String>());
        } else if (id == 10) {
            List<Integer> cands = new ArrayList<>();
            for (int i = 1; i <= 8; i++) cands.add(i);
            s.put("candidates", cands);
            s.put("weighings", new ArrayList<Map<String, Object>>());
        }
        return s;
    }

    public static Map<String, Object> handleAction(int id, Map<String, Object> state, Map<String, Object> payload) {
        if (id == 2) {
            return handleGloveAction(state, payload);
        }
        if (id == 10) {
            return handleEightCoinsAction(state, payload);
        }
        throw new IllegalArgumentException("Puzzle #" + id + " has no interactive action endpoint");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> handleGloveAction(Map<String, Object> state, Map<String, Object> payload) {
        String action = JsonUtil.str(payload, "action", "draw").toLowerCase();
        if ("reset".equals(action)) {
            state.clear();
            state.putAll(startActionState(2));
            return new LinkedHashMap<>(state);
        }
        int bL = JsonUtil.integer(state, "remBlackL", 5);
        int bR = JsonUtil.integer(state, "remBlackR", 5);
        int rL = JsonUtil.integer(state, "remBrownL", 3);
        int rR = JsonUtil.integer(state, "remBrownR", 3);
        int gL = JsonUtil.integer(state, "remGrayL", 2);
        int gR = JsonUtil.integer(state, "remGrayR", 2);
        List<Object> drawn = new ArrayList<>(JsonUtil.asList(state.get("drawn")));

        // Malevolent adversary:
        // Phase 1: hand all Left gloves (Black L, Brown L, Gray L) before any Right glove
        String picked;
        if (bL > 0) {
            bL--;
            picked = "BLACK_L";
        } else if (rL > 0) {
            rL--;
            picked = "BROWN_L";
        } else if (gL > 0) {
            gL--;
            picked = "GRAY_L";
        } else if (bR > 0) {
            bR--;
            picked = "BLACK_R";
        } else if (rR > 0) {
            rR--;
            picked = "BROWN_R";
        } else if (gR > 0) {
            gR--;
            picked = "GRAY_R";
        } else {
            throw new IllegalArgumentException("Drawer is already empty (all 20 gloves drawn)");
        }
        drawn.add(picked);
        state.put("remBlackL", bL);
        state.put("remBlackR", bR);
        state.put("remBrownL", rL);
        state.put("remBrownR", rR);
        state.put("remGrayL", gL);
        state.put("remGrayR", gR);
        state.put("drawn", drawn);
        state.put("lastDrawn", picked);
        return new LinkedHashMap<>(state);
    }

    private static Map<String, Object> handleEightCoinsAction(Map<String, Object> state, Map<String, Object> payload) {
        String action = JsonUtil.str(payload, "action", "weigh").toLowerCase();
        if ("reset".equals(action)) {
            state.clear();
            state.putAll(startActionState(10));
            return new LinkedHashMap<>(state);
        }
        List<Integer> left = JsonUtil.intList(payload.get("left"));
        List<Integer> right = JsonUtil.intList(payload.get("right"));
        if (left.isEmpty() || right.isEmpty()) {
            throw new IllegalArgumentException("Both pans must contain at least one coin.");
        }
        if (left.size() != right.size()) {
            throw new IllegalArgumentException("Place the exact same number of coins on both pans (no weights!).");
        }
        CustomHashMap<Integer, Boolean> leftMap = new CustomHashMap<>();
        CustomHashMap<Integer, Boolean> rightMap = new CustomHashMap<>();
        for (int c : left) {
            if (c < 1 || c > 8) throw new IllegalArgumentException("Invalid coin #" + c);
            if (leftMap.containsKey(c)) throw new IllegalArgumentException("Duplicate coin #" + c);
            leftMap.put(c, Boolean.TRUE);
        }
        for (int c : right) {
            if (c < 1 || c > 8) throw new IllegalArgumentException("Invalid coin #" + c);
            if (rightMap.containsKey(c) || leftMap.containsKey(c)) {
                throw new IllegalArgumentException("Coin #" + c + " cannot be on both pans or duplicated.");
            }
            rightMap.put(c, Boolean.TRUE);
        }

        List<Integer> cands = JsonUtil.intList(state.get("candidates"));
        List<Integer> inLeft = new ArrayList<>();
        List<Integer> inRight = new ArrayList<>();
        List<Integer> outside = new ArrayList<>();
        for (int c : cands) {
            if (leftMap.containsKey(c)) inLeft.add(c);
            else if (rightMap.containsKey(c)) inRight.add(c);
            else outside.add(c);
        }

        // Adversarial branch selection: pick the largest surviving candidate set
        String outcome;
        List<Integer> nextCands;
        if (outside.size() >= inLeft.size() && outside.size() >= inRight.size()) {
            outcome = "BALANCED";
            nextCands = outside;
        } else if (inLeft.size() >= inRight.size()) {
            outcome = "LEFT_LIGHTER";
            nextCands = inLeft;
        } else {
            outcome = "RIGHT_LIGHTER";
            nextCands = inRight;
        }

        List<Object> weighings = new ArrayList<>(JsonUtil.asList(state.get("weighings")));
        Map<String, Object> rec = new LinkedHashMap<>();
        rec.put("step", weighings.size() + 1);
        rec.put("left", left);
        rec.put("right", right);
        rec.put("outcome", outcome);
        rec.put("remaining", nextCands);
        weighings.add(rec);

        state.put("candidates", nextCands);
        state.put("weighings", weighings);
        state.put("lastOutcome", outcome);
        return new LinkedHashMap<>(state);
    }

    // --- Validation ---

    public static PuzzleResult validate(int id, Map<String, Object> sub, Map<String, Object> actionState) {
        return switch (id) {
            case 1 -> validateWolfGoatCabbage(sub);
            case 2 -> validateGloveSelection(sub);
            case 3 -> validateRectangleDissection(sub);
            case 4 -> validateFerryingSoldiers(sub);
            case 5 -> validateRowColumnExchanges(sub);
            case 6 -> validateFingerCount(sub);
            case 7 -> validateBridgeCrossing(sub);
            case 8 -> validateJigsawAssembly(sub);
            case 9 -> validateMentalArithmetic(sub);
            case 10 -> validateEightCoins(sub, actionState);
            default -> new PuzzleResult(false, false, 0, "Unknown easy puzzle #" + id);
        };
    }

    private static PuzzleResult validateWolfGoatCabbage(Map<String, Object> sub) {
        List<Object> raw = JsonUtil.asList(sub.get("moves"));
        if (raw.isEmpty()) {
            return new PuzzleResult(false, false, 0, "Make crossings to move Man, Wolf, Goat, and Cabbage to the right bank.");
        }
        boolean man = false, wolf = false, goat = false, cabbage = false; // false = Left, true = Right
        int step = 0;
        for (Object item : raw) {
            step++;
            String passenger = String.valueOf(item).trim().toUpperCase();
            switch (passenger) {
                case "NONE", "EMPTY" -> {
                }
                case "WOLF" -> {
                    if (wolf != man) return new PuzzleResult(false, false, step, "Step " + step + ": Wolf is on the opposite bank.");
                    wolf = !wolf;
                }
                case "GOAT" -> {
                    if (goat != man) return new PuzzleResult(false, false, step, "Step " + step + ": Goat is on the opposite bank.");
                    goat = !goat;
                }
                case "CABBAGE" -> {
                    if (cabbage != man) return new PuzzleResult(false, false, step, "Step " + step + ": Cabbage is on the opposite bank.");
                    cabbage = !cabbage;
                }
                default -> {
                    return new PuzzleResult(false, false, step, "Invalid passenger: " + passenger);
                }
            }
            man = !man;
            if (wolf == goat && wolf != man) {
                return new PuzzleResult(false, false, step, "Step " + step + ": Wolf ate the Goat while unattended!");
            }
            if (goat == cabbage && goat != man) {
                return new PuzzleResult(false, false, step, "Step " + step + ": Goat ate the Cabbage while unattended!");
            }
        }
        if (!(man && wolf && goat && cabbage)) {
            return new PuzzleResult(false, false, step, "Not all passengers reached the right bank safely.");
        }
        boolean optimal = step == 7;
        return new PuzzleResult(true, optimal, step,
                optimal ? "Optimal 7-crossing river transfer achieved!"
                        : "All crossed safely in " + step + " trips (optimal is 7).");
    }

    private static PuzzleResult validateGloveSelection(Map<String, Object> sub) {
        int partA = JsonUtil.integer(sub, "partA", -1);
        int partB = JsonUtil.integer(sub, "partB", -1);
        if (partA != 11) {
            return new PuzzleResult(false, false, 0,
                    partA == 4
                            ? "Hint: Gloves are left- or right-handed (not socks!). All 10 left-hand gloves can fail to match."
                            : "Part (a) is incorrect. Count the worst-case number of same-hand gloves before a pair is forced.");
        }
        if (partB != 19) {
            return new PuzzleResult(false, false, 0,
                    "Part (b) is incorrect. An adversary can give all 10 black, all 6 brown, and 2 left gray gloves before the 19th forces a gray pair.");
        }
        return new PuzzleResult(true, true, 2, "Exact worst-case adversary bounds verified: 11 and 19 gloves.");
    }

    private static PuzzleResult validateRectangleDissection(Map<String, Object> sub) {
        List<Object> ops = JsonUtil.asList(sub.get("ops"));
        int rects = 1;
        int tris = 0;
        for (Object o : ops) {
            String op = o instanceof Map<?, ?> m ? String.valueOf(m.get("op")).toLowerCase() : String.valueOf(o).toLowerCase();
            switch (op) {
                case "diag" -> {
                    if (rects < 1) return new PuzzleResult(false, false, ops.size(), "No rectangle left for diagonal split.");
                    rects--;
                    tris += 2;
                }
                case "hsplit" -> {
                    if (rects < 1) return new PuzzleResult(false, false, ops.size(), "No rectangle left for horizontal split.");
                    rects += 1;
                }
                case "alt" -> {
                    if (tris < 1) return new PuzzleResult(false, false, ops.size(), "No right triangle left for altitude split.");
                    tris += 1;
                }
                default -> {
                    return new PuzzleResult(false, false, ops.size(), "Invalid cut operation: " + op);
                }
            }
        }
        if (rects != 0 || tris != 7) {
            return new PuzzleResult(false, false, ops.size(),
                    "Your dissection currently has " + rects + " rectangle(s) and " + tris + " right triangle(s); target is 0 rectangles and 7 right triangles.");
        }
        String allValues = JsonUtil.str(sub, "allValuesChoice", "");
        String method = JsonUtil.str(sub, "methodChoice", "");
        if (!"ALL_GT_1".equalsIgnoreCase(allValues)) {
            return new PuzzleResult(false, false, ops.size(), "Check which integers n > 1 admit a right-triangle dissection.");
        }
        if (!"ALTITUDE".equalsIgnoreCase(method)) {
            return new PuzzleResult(false, false, ops.size(), "Select the geometric cut that splits any right triangle into two right triangles.");
        }
        return new PuzzleResult(true, ops.size() == 6, ops.size(), "Rectangle dissected into 7 right triangles and incremental rule verified!");
    }

    private static PuzzleResult validateFerryingSoldiers(Map<String, Object> sub) {
        List<Object> raw = JsonUtil.asList(sub.get("sampleMoves"));
        if (raw.isEmpty()) {
            return new PuzzleResult(false, false, 0, "Complete at least one 4-trip cycle ferrying 1 soldier across while returning both boys.");
        }
        int sL = 25, bL = 2, sR = 0, bR = 0;
        boolean boatRight = false;
        boolean cycleAchieved = false;
        int step = 0;
        for (Object o : raw) {
            step++;
            String mv = String.valueOf(o).trim().toUpperCase();
            switch (mv) {
                case "BB" -> {
                    if (!boatRight) {
                        if (bL < 2) return new PuzzleResult(false, false, step, "Step " + step + ": Fewer than 2 boys on Left bank.");
                        bL -= 2; bR += 2;
                    } else {
                        if (bR < 2) return new PuzzleResult(false, false, step, "Step " + step + ": Fewer than 2 boys on Right bank.");
                        bR -= 2; bL += 2;
                    }
                }
                case "B" -> {
                    if (!boatRight) {
                        if (bL < 1) return new PuzzleResult(false, false, step, "Step " + step + ": No boy on Left bank.");
                        bL--; bR++;
                    } else {
                        if (bR < 1) return new PuzzleResult(false, false, step, "Step " + step + ": No boy on Right bank.");
                        bR--; bL++;
                    }
                }
                case "S" -> {
                    if (!boatRight) {
                        if (sL < 1) return new PuzzleResult(false, false, step, "Step " + step + ": No soldier on Left bank.");
                        sL--; sR++;
                    } else {
                        if (sR < 1) return new PuzzleResult(false, false, step, "Step " + step + ": No soldier on Right bank.");
                        sR--; sL++;
                    }
                }
                default -> {
                    return new PuzzleResult(false, false, step, "Invalid boat load: " + mv);
                }
            }
            boatRight = !boatRight;
            if (sR >= 1 && bL == 2 && !boatRight) {
                cycleAchieved = true;
            }
        }
        if (!cycleAchieved) {
            return new PuzzleResult(false, false, step, "Complete a full cycle so at least 1 soldier is across and both boys + boat are back on the left bank.");
        }
        int totalTrips = JsonUtil.integer(sub, "totalTrips", -1);
        String formula = JsonUtil.str(sub, "formulaChoice", "");
        if (totalTrips != 100) {
            return new PuzzleResult(false, false, step, "Each soldier costs 4 crossings—recalculate total crossings for 25 soldiers.");
        }
        if (!"4N".equalsIgnoreCase(formula)) {
            return new PuzzleResult(false, false, step, "Select the general crossing count formula for n soldiers.");
        }
        return new PuzzleResult(true, step == 4, step, "Decrease-by-one cycle verified: 4 crossings per soldier -> 100 crossings total.");
    }

    private static PuzzleResult validateRowColumnExchanges(Map<String, Object> sub) {
        boolean possible = JsonUtil.bool(sub, "possible", true);
        if (possible) {
            return new PuzzleResult(false, false, 0, "Row swaps keep row sets intact and column swaps keep column sets intact. Check row 2 carefully!");
        }
        List<Integer> pair = JsonUtil.intList(sub.get("swappedPair"));
        if (pair.size() != 2) {
            return new PuzzleResult(false, false, 0, "Select the 2 numbers on the target table that broke the row/column invariant.");
        }
        int a = Math.min(pair.get(0), pair.get(1));
        int b = Math.max(pair.get(0), pair.get(1));
        if (a != 5 || b != 15) {
            return new PuzzleResult(false, false, 0, "Those two numbers aren't the mismatched pair. Compare {5,6,7,8} and {13,14,15,16} in the target table.");
        }
        return new PuzzleResult(true, true, 1, "Invariant break proven: 5 and 15 traded rows/columns, making transformation impossible.");
    }

    private static PuzzleResult validateFingerCount(Map<String, Object> sub) {
        int period = JsonUtil.integer(sub, "period", -1);
        String finger = JsonUtil.str(sub, "finger", "").trim().toUpperCase();
        if (period != 8) {
            return new PuzzleResult(false, false, 0, "Check the count period: Thumb(1) returns to Thumb(9) moving the same direction.");
        }
        if (!"INDEX".equals(finger)) {
            return new PuzzleResult(false, false, 0, "Compute 1000 mod 8 = 0, which matches the 8th count in the cycle!");
        }
        return new PuzzleResult(true, true, 1, "Exact! Period 8 and 1000 mod 8 = 0 lands on the Index finger.");
    }

    private static PuzzleResult validateBridgeCrossing(Map<String, Object> sub) {
        List<Object> raw = JsonUtil.asList(sub.get("trips"));
        if (raw.isEmpty()) {
            return new PuzzleResult(false, false, 0, "Send travelers across the bridge with the flashlight.");
        }
        int[] times = {1, 2, 5, 10};
        boolean[] onRight = new boolean[4];
        boolean lampRight = false;
        int totalMinutes = 0;
        int step = 0;

        for (Object item : raw) {
            step++;
            List<Integer> group = JsonUtil.intList(item);
            if (group.isEmpty() || group.size() > 2) {
                return new PuzzleResult(false, false, step, "Step " + step + ": 1 or 2 people must carry the flashlight.");
            }
            if (group.size() == 2 && group.get(0).equals(group.get(1))) {
                return new PuzzleResult(false, false, step, "Step " + step + ": Duplicate traveler selected.");
            }
            int tripTime = 0;
            for (int personIdx : group) {
                // Accept 0-based (0..3) or 1-based time/index if normalized; we standardize 0..3 indices in UI
                if (personIdx < 0 || personIdx > 3) {
                    return new PuzzleResult(false, false, step, "Invalid traveler index: " + personIdx);
                }
                if (onRight[personIdx] != lampRight) {
                    return new PuzzleResult(false, false, step, "Step " + step + ": Traveler " + times[personIdx] + "m is not on the flashlight side.");
                }
                tripTime = Math.max(tripTime, times[personIdx]);
            }
            for (int personIdx : group) {
                onRight[personIdx] = !onRight[personIdx];
            }
            lampRight = !lampRight;
            totalMinutes += tripTime;
        }

        for (boolean r : onRight) {
            if (!r) {
                return new PuzzleResult(false, false, step, "Not all 4 travelers reached the far side yet.");
            }
        }
        if (totalMinutes > 17) {
            return new PuzzleResult(false, false, step,
                    "All crossed, but it took " + totalMinutes + " minutes. You must cross in 17 minutes or less!");
        }
        return new PuzzleResult(true, totalMinutes == 17, step,
                "Bridge crossed in " + totalMinutes + " minutes (optimal minimum is 17 min)!");
    }

    private static PuzzleResult validateJigsawAssembly(Map<String, Object> sub) {
        List<Object> merges = JsonUtil.asList(sub.get("sandboxMerges"));
        CustomDisjointSet dsu = new CustomDisjointSet(8);
        for (Object m : merges) {
            List<Integer> pair = JsonUtil.intList(m);
            if (pair.size() != 2) {
                return new PuzzleResult(false, false, merges.size(), "Invalid merge pair.");
            }
            int a = pair.get(0), b = pair.get(1);
            if (a < 0 || a >= 8 || b < 0 || b >= 8) {
                return new PuzzleResult(false, false, merges.size(), "Sandbox shard index out of bounds.");
            }
            dsu.union(a, b);
        }
        if (dsu.componentCount() != 1) {
            return new PuzzleResult(false, false, merges.size(),
                    "Connect all 8 sandbox shards into 1 unified section (currently " + dsu.componentCount() + " sections).");
        }
        int answer = JsonUtil.integer(sub, "answer", -1);
        String inv = JsonUtil.str(sub, "invariantChoice", "");
        if (answer != 499) {
            return new PuzzleResult(false, false, merges.size(), "Each move reduces 500 sections by 1 until 1 section remains.");
        }
        if (!"MINUS_ONE".equalsIgnoreCase(inv)) {
            return new PuzzleResult(false, false, merges.size(), "Select the correct section-count invariant.");
        }
        return new PuzzleResult(true, merges.size() == 7, merges.size(),
                "Union-Find assembly complete! 500 sections require exactly 499 merges.");
    }

    private static PuzzleResult validateMentalArithmetic(Map<String, Object> sub) {
        int pairSum = JsonUtil.integer(sub, "pairSum", -1);
        int sum = JsonUtil.integer(sub, "sum", -1);
        if (pairSum != 20) {
            return new PuzzleResult(false, false, 0, "Check the sum of symmetric mirror pairs like 1 + 19 or 2 + 18.");
        }
        if (sum != 1000) {
            return new PuzzleResult(false, false, 0, "45 mirror pairs * 20 + 10 diagonal 10s = ?");
        }
        return new PuzzleResult(true, true, 1, "Gauss pairing mastered! Total sum = 1000.");
    }

    private static PuzzleResult validateEightCoins(Map<String, Object> sub, Map<String, Object> actionState) {
        int minWeighings = JsonUtil.integer(sub, "minWeighings", -1);
        int accused = JsonUtil.integer(sub, "accusedCoin", -1);
        List<Integer> cands = JsonUtil.intList(actionState.get("candidates"));
        List<Object> weighings = JsonUtil.asList(actionState.get("weighings"));

        if (minWeighings != 2) {
            return new PuzzleResult(false, false, weighings.size(),
                    "Minimum weighings in the worst case is NOT " + minWeighings + ". Use 3-way scale branching!");
        }
        if (weighings.isEmpty()) {
            return new PuzzleResult(false, false, 0, "Run weighings on the balance scale to uniquely isolate the fake coin.");
        }
        if (weighings.size() > 2) {
            return new PuzzleResult(false, false, weighings.size(),
                    "You used " + weighings.size() + " weighings. Reset the scale and isolate the fake in at most 2 weighings!");
        }
        if (cands.size() != 1) {
            return new PuzzleResult(false, false, weighings.size(),
                    "Not yet uniquely proven! Surviving candidates: " + cands + ". Use ternary 3 vs 3 splitting.");
        }
        if (accused != cands.get(0)) {
            return new PuzzleResult(false, false, weighings.size(),
                    "Your weighings proved Coin #" + cands.get(0) + " is fake, not Coin #" + accused + ".");
        }
        return new PuzzleResult(true, true, weighings.size(),
                "Optimal 2-weighing ternary decision tree! Coin #" + accused + " uniquely proven fake.");
    }

    // --- Real DSA Solvers (for Animated Solution Viewer & Tests) ---

    public static Map<String, Object> solve(int id) {
        Map<String, Object> out = new LinkedHashMap<>();
        switch (id) {
            case 1 -> {
                // BFS on 4-bit state (bit3=Man, bit2=Wolf, bit1=Goat, bit0=Cabbage)
                CustomQueue<Integer> q = new CustomQueue<>();
                CustomHashMap<Integer, Integer> parent = new CustomHashMap<>();
                CustomHashMap<Integer, String> moveLabel = new CustomHashMap<>();
                q.enqueue(0);
                parent.put(0, -1);
                String[] names = {"NONE", "WOLF", "GOAT", "CABBAGE"};
                int[] masks = {0, 4, 2, 1};
                while (!q.isEmpty()) {
                    int st = q.dequeue();
                    if (st == 15) break;
                    int m = (st >> 3) & 1;
                    for (int i = 0; i < 4; i++) {
                        if (i > 0 && ((st & masks[i]) != 0 ? 1 : 0) != m) continue;
                        int nxt = st ^ 8 ^ masks[i];
                        int nm = (nxt >> 3) & 1;
                        int nw = (nxt >> 2) & 1;
                        int ng = (nxt >> 1) & 1;
                        int nc = nxt & 1;
                        if ((nw == ng && nw != nm) || (ng == nc && ng != nm)) continue;
                        if (!parent.containsKey(nxt)) {
                            parent.put(nxt, st);
                            moveLabel.put(nxt, names[i]);
                            q.enqueue(nxt);
                        }
                    }
                }
                CustomStack<String> stack = new CustomStack<>();
                int cur = 15;
                while (cur != 0) {
                    stack.push(moveLabel.get(cur));
                    cur = parent.get(cur);
                }
                List<String> moves = new ArrayList<>();
                while (!stack.isEmpty()) moves.add(stack.pop());
                out.put("algorithm", "State-Space BFS (CustomQueue)");
                out.put("moves", moves);
            }
            case 5 -> {
                // Find mismatched row/col numbers via CustomHashMap
                CustomHashMap<Integer, Integer> initRow = new CustomHashMap<>();
                for (int r = 0; r < 4; r++) {
                    for (int c = 0; c < 4; c++) {
                        initRow.put(ROW_COL_INITIAL[r][c], r);
                    }
                }
                List<Integer> mismatched = new ArrayList<>();
                for (int r = 0; r < 4; r++) {
                    CustomHashMap<Integer, Integer> rowFreq = new CustomHashMap<>();
                    for (int c = 0; c < 4; c++) {
                        int origRow = initRow.get(ROW_COL_TARGET[r][c]);
                        rowFreq.put(origRow, rowFreq.getOrDefault(origRow, 0) + 1);
                    }
                    int majorityRow = -1, best = 0;
                    CustomArrayList<Integer> keys = rowFreq.keys();
                    for (int i = 0; i < keys.size(); i++) {
                        int k = keys.get(i);
                        if (rowFreq.get(k) > best) {
                            best = rowFreq.get(k);
                            majorityRow = k;
                        }
                    }
                    for (int c = 0; c < 4; c++) {
                        int val = ROW_COL_TARGET[r][c];
                        if (initRow.get(val) != majorityRow) {
                            mismatched.add(val);
                        }
                    }
                }
                mismatched.sort(Integer::compareTo);
                out.put("algorithm", "Row/Column Invariant Hashing (CustomHashMap)");
                out.put("possible", false);
                out.put("swappedPair", mismatched);
            }
            case 7 -> {
                // Dijkstra on 5-bit state (bits 0..3 = people on right, bit 4 = flashlight on right)
                int[] times = {1, 2, 5, 10};
                int[] dist = new int[32];
                int[] prev = new int[32];
                String[] desc = new String[32];
                Arrays.fill(dist, Integer.MAX_VALUE);
                Arrays.fill(prev, -1);
                dist[0] = 0;
                CustomMinHeap<int[]> pq = new CustomMinHeap<>(Comparator.comparingInt(a -> a[0]));
                pq.insert(new int[]{0, 0});
                while (!pq.isEmpty()) {
                    int[] top = pq.extractMin();
                    int d = top[0], u = top[1];
                    if (d > dist[u]) continue;
                    if (u == 31) break;
                    int lamp = (u >> 4) & 1;
                    for (int i = 0; i < 4; i++) {
                        if (((u >> i) & 1) != lamp) continue;
                        // Single person
                        int v1 = u ^ 16 ^ (1 << i);
                        int w1 = d + times[i];
                        if (w1 < dist[v1]) {
                            dist[v1] = w1;
                            prev[v1] = u;
                            desc[v1] = "[" + i + "]";
                            pq.insert(new int[]{w1, v1});
                        }
                        // Pair
                        for (int j = i + 1; j < 4; j++) {
                            if (((u >> j) & 1) != lamp) continue;
                            int v2 = u ^ 16 ^ (1 << i) ^ (1 << j);
                            int w2 = d + Math.max(times[i], times[j]);
                            if (w2 < dist[v2]) {
                                dist[v2] = w2;
                                prev[v2] = u;
                                desc[v2] = "[" + i + "," + j + "]";
                                pq.insert(new int[]{w2, v2});
                            }
                        }
                    }
                }
                CustomStack<List<Integer>> st = new CustomStack<>();
                int cur = 31;
                while (cur != 0) {
                    String s = desc[cur].replace("[", "").replace("]", "");
                    List<Integer> trip = new ArrayList<>();
                    for (String p : s.split(",")) trip.add(Integer.parseInt(p.trim()));
                    st.push(trip);
                    cur = prev[cur];
                }
                List<List<Integer>> trips = new ArrayList<>();
                while (!st.isEmpty()) trips.add(st.pop());
                out.put("algorithm", "Dijkstra State-Space Shortest Path (CustomMinHeap)");
                out.put("minMinutes", dist[31]);
                out.put("trips", trips);
            }
            case 8 -> {
                CustomDisjointSet dsu = new CustomDisjointSet(8);
                List<List<Integer>> merges = new ArrayList<>();
                for (int i = 0; i < 7; i++) {
                    dsu.union(i, i + 1);
                    merges.add(List.of(i, i + 1));
                }
                out.put("algorithm", "Union-Find Disjoint Set (CustomDisjointSet)");
                out.put("sandboxMerges", merges);
                out.put("answer", 499);
            }
            case 10 -> {
                out.put("algorithm", "Ternary Decision Tree (3 vs 3 -> 1 vs 1)");
                out.put("minWeighings", 2);
                out.put("firstWeighing", Map.of("left", List.of(1, 2, 3), "right", List.of(4, 5, 6)));
            }
            default -> {
                out.put("algorithm", "Analytical / Constructive Strategy");
                out.put("puzzleId", id);
            }
        }
        return out;
    }
}
