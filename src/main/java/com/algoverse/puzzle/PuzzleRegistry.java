package com.algoverse.puzzle;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomHashMap;
import com.algoverse.dsa.CustomTrie;
import com.algoverse.model.PuzzleMeta;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central registry of Puzzles #1-#30 from "Algorithmic Puzzles" (pp. 32-39)
 * by Anany Levitin &amp; Maria Levitin, stored in a {@link CustomHashMap} and indexed
 * by title prefix in a {@link CustomTrie}.
 */
public class PuzzleRegistry {
    private final CustomHashMap<Integer, PuzzleMeta> byId = new CustomHashMap<>();
    private final CustomArrayList<PuzzleMeta> ordered = new CustomArrayList<>(30);
    private final CustomTrie titleTrie = new CustomTrie();

    public PuzzleRegistry() {
        registerAll();
    }

    public PuzzleMeta get(int id) {
        return byId.get(id);
    }

    public CustomArrayList<PuzzleMeta> all() {
        return ordered.copy();
    }

    public int count() {
        return ordered.size();
    }

    public CustomArrayList<PuzzleMeta> searchByPrefix(String prefix, int limit) {
        CustomArrayList<String> ids = titleTrie.searchPrefix(prefix, limit);
        CustomArrayList<PuzzleMeta> out = new CustomArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            PuzzleMeta m = byId.get(Integer.parseInt(ids.get(i)));
            if (m != null) out.add(m);
        }
        return out;
    }

    /** Returns fixed puzzle geometry/data shared between server solvers and browser renderers. */
    public Map<String, Object> getPuzzleData(int id) {
        Map<String, Object> d = new LinkedHashMap<>();
        switch (id) {
            case 5 -> {
                d.put("initialTable", EasyPuzzleSolvers.ROW_COL_INITIAL);
                d.put("targetTable", EasyPuzzleSolvers.ROW_COL_TARGET);
            }
            case 7 -> d.put("personTimes", new int[]{1, 2, 5, 10});
            case 10 -> d.put("coinCount", 8);
            case 11 -> {
                d.put("stacks", 10);
                d.put("coinsPerStack", 10);
                d.put("genuineWeight", 10);
                d.put("fakeWeight", 11);
            }
            case 13 -> {
                d.put("rows", 4);
                d.put("cols", 5);
                d.put("blockedRow", 2);
                d.put("blockedCol", 2);
            }
            case 20 -> d.put("triangle", MediumPuzzleSolvers.TRIANGLE);
            case 22 -> {
                d.put("teams", HardPuzzleSolvers.TEAM_NAMES);
                d.put("winMatrix", HardPuzzleSolvers.TEAM_WIN_MATRIX);
            }
            case 23 -> d.put("initialCheckers", HardPuzzleSolvers.POLISH_INITIAL);
            case 25 -> d.put("scientists", HardPuzzleSolvers.getScientistsList());
            case 27 -> {
                d.put("vertexCount", 20);
                d.put("edges", HardPuzzleSolvers.ICOSIAN_EDGES);
                d.put("coords", HardPuzzleSolvers.ICOSIAN_COORDS);
            }
            case 28 -> {
                d.put("graphA", HardPuzzleSolvers.getFigureAGraphDto());
                d.put("graphB", HardPuzzleSolvers.getFigureBGraphDto());
                d.put("graphC", HardPuzzleSolvers.getFigureCGraphDto());
            }
            case 30 -> d.put("initialLength", 100);
            default -> {
            }
        }
        return d;
    }

    private void add(PuzzleMeta meta) {
        byId.put(meta.id, meta);
        ordered.add(meta);
        titleTrie.insert(meta.title, String.valueOf(meta.id));
    }

    private void registerAll() {
        // --- EASY (#1 - #10) ---
        add(new PuzzleMeta(1, "A Wolf, a Goat, and a Cabbage", 32, 72, 82, "EASY",
                "State-Space Graph BFS", "graph", "O(V + E) on 16 states", 55,
                "A ferryman must carry a wolf, a goat, and a cabbage across a river. His boat holds only himself plus one item. Unattended, the wolf eats the goat and the goat eats the cabbage.",
                "Transport all four safely to the right bank in the fewest crossings.",
                "Model each riverbank configuration as a vertex in a state-space graph and run Breadth-First Search (BFS) to guarantee the shortest safe sequence of trips.",
                List.of(
                        "Think about which two pairs cannot be left alone together without the man.",
                        "On your very first trip, only one passenger leaves the remaining two safe.",
                        "Remember: the boat can bring a passenger back to the left bank!",
                        "Take the Goat first, then bring the Wolf (or Cabbage) across and return with the Goat.",
                        "Full 7-step solution: Goat ->, Empty <-, Wolf ->, Goat <-, Cabbage ->, Empty <-, Goat ->."
                ),
                "State-space BFS shows 7 crossings is the strict minimum: the Goat must cross first and return once on trip 4 so Wolf and Goat or Goat and Cabbage are never unattended. (Levitin & Levitin, p. 82)",
                "Riverine Drift (C Major)", "Optimal: 7 crossings"));

        add(new PuzzleMeta(2, "Glove Selection", 32, 72, 83, "EASY",
                "Worst-Case Adversary Analysis", "analysis", "O(1) closed form", 50,
                "A dark drawer holds 20 gloves: 5 pairs of black, 3 pairs of brown, and 2 pairs of gray. You draw blindfolded and inspect only afterward.",
                "Test the malevolent drawer simulator and determine the minimum draws to guarantee (a) one matching pair and (b) one matching pair of each color.",
                "In worst-case analysis, imagine an adversary handing you gloves to delay your goal for as long as possible. Unlike socks, gloves have left and right hands!",
                List.of(
                        "Gloves are handed (left vs right), not interchangeable like socks.",
                        "For (a): you could draw every single left-hand glove across all 3 colors before getting any right-hand glove.",
                        "For (b): the adversary withholds the rarest color's right-hand match until last!",
                        "Count 5 + 3 + 2 = 10 same-hand gloves for (a), and 10 + 6 + 2 = 18 before the final gray match for (b).",
                        "Exact answers: (a) 11 gloves, (b) 19 gloves."
                ),
                "Worst-case adversary: (a) 5+3+2 = 10 left gloves fail to pair; the 11th must pair. (b) All 10 black + 6 brown + 2 left gray = 18 leave zero gray pairs; the 19th guarantees all three colors. (Levitin & Levitin, p. 83)",
                "Midnight Drawer (A Minor)", "Answers: 11 and 19"));

        add(new PuzzleMeta(3, "Rectangle Dissection", 32, 72, 83, "EASY",
                "Decrease-by-One (Incremental)", "decrease", "O(n) cuts", 65,
                "You can slice a rectangle along its diagonal into two right triangles, or slice any right triangle along the altitude to its hypotenuse into two smaller right triangles.",
                "Dissect the rectangle into exactly 7 right triangles, then identify all valid n > 1 and the general cutting primitive.",
                "An incremental (bottom-up) construction starts with a solved base case (n = 2) and increases the piece count by +1 per step—just like splitting one right triangle along its altitude.",
                List.of(
                        "Right triangles do not have to be congruent or equal in size.",
                        "Start by cutting the rectangle along its diagonal to get 2 right triangles.",
                        "Splitting any right triangle along the altitude to its hypotenuse turns 1 triangle into 2 (+1 total).",
                        "Apply 1 diagonal cut followed by 5 altitude cuts (or any 6 valid cuts) to reach 7 right triangles; every n > 1 works.",
                        "Solution: Diagonal cut -> 2 triangles, then 5 altitude-to-hypotenuse splits -> 7 right triangles. Works for all integers n > 1."
                ),
                "Any rectangle splits into 2 right triangles via a diagonal; dropping the altitude onto the hypotenuse splits any right triangle into 2 smaller right triangles (+1 per cut), achieving every integer n > 1. (Levitin & Levitin, pp. 83-84)",
                "Euclidean Vector (G Major)", "Optimal: 6 cuts for n = 7"));

        add(new PuzzleMeta(4, "Ferrying Soldiers", 32, 72, 84, "EASY",
                "Decrease-by-One", "decrease", "O(n) trips (4n)", 60,
                "25 soldiers must cross a deep river using a tiny rowboat controlled by 2 boys. The boat holds at most 2 boys or 1 soldier (cannot carry a soldier plus a boy).",
                "Complete one full 4-trip cycle to ferry 1 soldier while returning the boys to the boat, then compute total crossings for all 25 soldiers.",
                "Solve the subproblem of reducing the remaining soldiers on the left bank by 1 while restoring the boat and boys to their starting invariant.",
                List.of(
                        "First solve how to get just ONE soldier across and leave the boys back with the boat.",
                        "Send both boys across so one stays on the far bank to ferry the empty boat back later!",
                        "4-trip cycle: 2 Boys ->, 1 Boy <-, 1 Soldier ->, 1 Boy <-.",
                        "Each soldier takes 4 trips, so 25 soldiers require 25 * 4 = 100 trips (4n in general).",
                        "Full cycle: BB ->, B <-, S ->, B <-; total trips for 25 soldiers = 100, formula = 4n."
                ),
                "The 4-trip cycle (2 boys across, 1 boy returns, 1 soldier crosses, 1 boy returns) decreases the waiting soldiers by 1 and restores the boys/boat invariant. Repeating 25 times takes 100 trips (4n). (Levitin & Levitin, p. 84)",
                "River Vanguard (D Dorian)", "Optimal: 4-step cycle & 100 trips"));

        add(new PuzzleMeta(5, "Row and Column Exchanges", 33, 72, 85, "EASY",
                "Row/Column Set Invariant", "invariants", "O(n^2) set check", 55,
                "Can the left 4x4 table (1..16 in row order) be transformed into the target 4x4 table solely by swapping whole rows or swapping whole columns?",
                "Test row/column swaps in the 4x4 workbench, state whether transformation is possible, and pinpoint the two misplaced numbers.",
                "Swapping two rows changes row order, never the multiset of numbers inside any row. Likewise, column swaps preserve the set of numbers in every column!",
                List.of(
                        "Notice what stays invariant when you swap two rows: every row keeps the exact same 4 numbers.",
                        "Compare row 2 of the initial table {5, 6, 7, 8} against the target rows.",
                        "In the target table, 5 sits in a row with {16, 14, 13}, while 15 sits with {8, 6, 7}!",
                        "The transformation is IMPOSSIBLE because numbers 5 and 15 swapped places across rows/columns.",
                        "Solution: Impossible; clicking numbers 5 and 15 identifies the broken invariant."
                ),
                "Row exchanges preserve row membership and column exchanges preserve column membership. In the target table, 5 and 15 have traded places relative to {5,6,7,8} and {13,14,15,16}, making transformation impossible. (Levitin & Levitin, p. 85)",
                "Matrix Symmetry (E Minor)", "Answer: Impossible (5 & 15)"));

        add(new PuzzleMeta(6, "Predicting a Finger Count", 33, 72, 85, "EASY",
                "Periodic Cycle & Modulo", "analysis", "O(1) arithmetic", 45,
                "A girl counts 1..1000 on her left hand: Thumb(1), Index(2), Middle(3), Ring(4), Little(5), then reverses Ring(6), Middle(7), Index(8), Thumb(9), Index(10), and so on.",
                "Determine the repeating cycle period and select the finger she lands on at 1000.",
                "Trace the output sequence for small counts until the exact `(finger, direction)` state repeats, then apply modulo arithmetic.",
                List.of(
                        "Notice that Thumb(1) and Thumb(9) both move toward the Index finger next.",
                        "The cycle repeats every 8 counts: 1..8 aligns with 9..16, 17..24, ...",
                        "Compute 1000 mod 8.",
                        "Since 1000 = 8 * 125 (remainder 0), 1000 lands on the same finger as count 8.",
                        "Solution: Period = 8; 1000 mod 8 = 0 -> Index finger."
                ),
                "Each bounce repeats every 8 counts (1..8: Thumb, Index, Middle, Ring, Little, Ring, Middle, Index). Since 1000 is divisible by 8, count 1000 matches count 8: the Index finger. (Levitin & Levitin, p. 85)",
                "Pendulum Count (F Lydian)", "Answer: Period 8, Index Finger"));

        add(new PuzzleMeta(7, "Bridge Crossing at Night", 33, 72, 86, "EASY",
                "Shortest Path (Dijkstra)", "graph", "O(2^n log 2^n) state search", 70,
                "Four travelers taking 1, 2, 5, and 10 minutes must cross a dark rickety bridge with one flashlight. At most two cross together (at the slower pace) and someone must walk the flashlight back.",
                "Guide all four travelers across in at most 17 minutes total.",
                "A greedy strategy (always using person 1 as courier) costs 19 minutes! To beat 19, send the two slowest travelers (5 and 10) together so their slow paces overlap.",
                List.of(
                        "Greedy fails here: having Person 1 ferry everyone takes 2 + 1 + 5 + 1 + 10 = 19 minutes.",
                        "To avoid paying 5 and 10 separately, 5 and 10 must cross together!",
                        "Send 1 & 2 first (2 min), return 1 (1 min), then send 5 & 10 together (10 min).",
                        "Now Person 2 is already waiting on the right bank to return the flashlight (2 min)!",
                        "Optimal 17-min sequence: [1,2]-> (2m), [1]<- (1m), [5,10]-> (10m), [2]<- (2m), [1,2]-> (2m)."
                ),
                "Sending the slowest pair (5, 10) together hides the 5-minute cost inside the 10-minute crossing, while Person 2 serves as the far-side courier: 2 + 1 + 10 + 2 + 2 = 17 minutes. (Levitin & Levitin, pp. 86-87)",
                "Torchlight Span (D Minor)", "Optimal: 17 minutes"));

        add(new PuzzleMeta(8, "Jigsaw Puzzle Assembly", 33, 72, 87, "EASY",
                "Monovariant & Union-Find", "invariants", "O(α(n)) per merge", 55,
                "A 500-piece jigsaw starts as 500 single-piece sections. Each move connects any two sections into one larger section.",
                "Connect all 8 test shards into one unified puzzle (Union-Find sandbox), then enter the exact minimum moves for 500 pieces and the governing invariant.",
                "Track the number of remaining disconnected components (sections). Every valid join of two distinct components alters that count by a fixed amount regardless of order.",
                List.of(
                        "Think of the number of remaining sections as a strict monovariant.",
                        "Initially there are 500 sections; when completed, there is 1 section.",
                        "Every move connects two separate sections, reducing the section count by exactly 1.",
                        "No matter what order you join pieces, 500 -> 1 requires 500 - 1 = 499 merges.",
                        "Solution: Merge all 8 sandbox shards (7 unions), answer = 499, invariant = Each merge decreases sections by 1."
                ),
                "Starting with 500 components and ending with 1 component, every merge decreases the component count by 1 regardless of order. Thus every valid assembly takes exactly 499 moves. (Levitin & Levitin, p. 87)",
                "Shard Synthesis (Bb Major)", "Optimal: 7 sandbox merges & 499"));

        add(new PuzzleMeta(9, "Mental Arithmetic", 34, 72, 87, "EASY",
                "Representation Change (Gauss Pairing)", "transform", "O(1) formula", 50,
                "A 10x10 table has entry (r, c) = r + c - 1 (1..10 in row 1, 2..11 in row 2, ..., 10..19 in row 10).",
                "Compute the constant sum of symmetric mirror pairs across the anti-diagonal and the total sum of all 100 entries.",
                "Instead of adding 10 rows one by one, pair each cell (r, c) with its anti-diagonal mirror (11-c, 11-r) just like Gauss paired 1 + 100.",
                List.of(
                        "Compare opposite corners: 1 (top-left) and 19 (bottom-right) add up to 20!",
                        "Inspect the anti-diagonal running from bottom-left (10) to top-right (10): all 10 entries equal 10.",
                        "The 90 cells off that diagonal form 45 symmetric pairs, each summing to 20.",
                        "45 * 20 + 10 * 10 = 900 + 100.",
                        "Solution: Mirror pair sum = 20, total table sum = 1000."
                ),
                "Every cell pairs symmetrically across the anti-diagonal of 10s with sum 20 (45 pairs * 20 = 900, plus 10 * 10 = 100 -> 1000), or equivalently avg 10 * 100 cells = 1000. (Levitin & Levitin, pp. 87-88)",
                "Gauss Horizon (C Mixolydian)", "Answers: Pair 20, Total 1000"));

        add(new PuzzleMeta(10, "A Fake Among Eight Coins", 34, 73, 88, "EASY",
                "Decrease-by-Constant-Factor (3)", "decrease", "O(log_3 n) weighings", 75,
                "Among 8 identical coins, 1 counterfeit coin is slightly lighter. You have a two-pan balance scale with no weights and an adversarial oracle.",
                "Uniquely isolate the fake coin in at most 2 weighings and accuse both the coin and the minimum weighing count.",
                "A balance scale has THREE outcomes (<, =, >), not two! Splitting into thirds instead of halves narrows 8 candidates to at most 3 in a single weighing.",
                List.of(
                        "Halving 4 vs 4 only cuts 8 -> 4 -> 2 -> 1 (3 weighings). Use 3-way branching instead!",
                        "Weigh 3 coins vs 3 coins on Weighing 1, leaving 2 coins off the scale.",
                        "If balanced, the fake is among the 2 off-scale coins (1 more weighing of 1 vs 1 solves it).",
                        "If tilted, weigh any 2 of the 3 lighter coins against each other!",
                        "Optimal strategy: Weigh [1,2,3] vs [4,5,6], then compare 1v1 on the surviving 2 or 3 candidates. Min weighings = 2."
                ),
                "Because a balance scale yields 3 outcomes, weighing 3 vs 3 reduces 8 candidates to at most 3; a second 1 vs 1 weighing resolves either the 2 remaining or 3 lighter coins in 2 weighings total. (Levitin & Levitin, pp. 88-89)",
                "Ternary Scale (G Dorian)", "Optimal: <= 2 weighings"));

        // --- MEDIUM (#11 - #20) ---
        add(new PuzzleMeta(11, "A Stack of Fake Coins", 34, 73, 89, "MEDIUM",
                "Representation Change (Weighted Sample)", "transform", "O(1) weighing", 75,
                "Ten stacks hold 10 coins each. Genuine coins weigh 10g; all coins in ONE counterfeit stack weigh 11g. You have a digital analytical scale.",
                "Pick distinct coin counts from the 10 stacks to identify the fake stack in exactly 1 weighing.",
                "Encode each stack's index directly into the quantity of coins sampled from it so the excess grams uniquely reveal the stack number.",
                List.of(
                        "One weighing gives a single exact integer in grams. Can one number distinguish all 10 stacks?",
                        "Every fake coin adds +1 gram above the genuine baseline of 10g * totalCoins.",
                        "Take a DIFFERENT number of coins from each stack so no two stacks produce the same excess!",
                        "Sample 1 coin from Stack 1, 2 from Stack 2, ..., 10 from Stack 10 (55 coins total; excess = stack #).",
                        "Solution: Take 1..10 coins (or any 10 distinct counts 0..9 / 1..10), weigh once, and accuse the uniquely identified stack. Min weighings = 1."
                ),
                "Sampling i coins from stack i (for i = 1..10, or any 10 distinct counts) yields 55 coins whose weight exceeds 550g by k grams iff stack k is counterfeit—solving it in 1 weighing. (Levitin & Levitin, p. 89)",
                "Quantum Mass (A Dorian)", "Optimal: 1 weighing"));

        add(new PuzzleMeta(12, "Questionable Tiling", 34, 73, 90, "MEDIUM",
                "Proof by Contradiction", "analysis", "O(n) forced cascade", 80,
                "Can an 8x8 chessboard be completely tiled by 2x1 dominoes such that NO two dominoes ever form a 2x2 square?",
                "Explore the interactive 8x8 tiling board, determine if a valid tiling exists, and select the true mathematical proof.",
                "Assume such a tiling exists and place a single domino in the top-left corner (horizontal by symmetry). Observe how the 'no 2x2 square' constraint forces every adjacent tile!",
                List.of(
                        "Try placing domino 1 horizontally at top-left: (0,0)-(0,1).",
                        "Now (1,0) cannot pair with (1,1) horizontally or it forms a 2x2 square! So (1,0)-(2,0) must be vertical.",
                        "This forces (1,1)-(1,2) horizontal, then (2,1)-(3,1) vertical — a forced staircase down the diagonal!",
                        "At the bottom-right corner, the last two squares force a horizontal domino that collides into a 2x2 square.",
                        "Solution: Impossible; forced diagonal staircase creates an unavoidable 2x2 square at the opposite corner."
                ),
                "Starting horizontally at (0,0)-(0,1) forces a diagonal staircase of alternating vertical and horizontal dominoes (Figure 4.6) that corners the last two cells into an unavoidable 2x2 square. (Levitin & Levitin, p. 90)",
                "Cascading Grid (E Phrygian)", "Answer: Impossible"));

        add(new PuzzleMeta(13, "Blocked Paths", 34, 73, 90, "MEDIUM",
                "Dynamic Programming", "dp", "O(R * C) table", 85,
                "Count all shortest paths from intersection A (top-left) to B (bottom-right) on a 4x5 grid moving only Right or Down, avoiding the fenced square at row 3, col 3.",
                "Fill the DP path counts at every valid grid intersection and submit B's total.",
                "Let P[r][c] be the number of shortest paths to (r, c). Each cell sums P[r-1][c] + P[r][c-1], while the blocked intersection has P = 0.",
                List.of(
                        "Top-row and left-column intersections each have only 1 incoming shortest path.",
                        "Every other unblocked intersection sums the numbers immediately above it and to its left.",
                        "The fenced intersection at (row 3, col 3) contributes 0 paths.",
                        "Row 2 is [1,2,3,4,5]; Row 3 is [1,3,0,4,9]; Row 4 sums to [1,4,4,8,17].",
                        "Solution: Full DP grid ends at B = 17 shortest paths."
                ),
                "Bottom-up 2D Dynamic Programming yields Row 1: [1,1,1,1,1], Row 2: [1,2,3,4,5], Row 3: [1,3,0,4,9], Row 4: [1,4,4,8,17]. Total = 17 paths. (Levitin & Levitin, pp. 90-91)",
                "Lattice Pulse (C Minor)", "Answer: 17 paths"));

        add(new PuzzleMeta(14, "Chessboard Reassembly", 35, 73, 91, "MEDIUM",
                "Partition Invariant", "invariants", "O(n^2) cut verification", 95,
                "An 8x8 board was misprinted in 2x2 alternating blocks. Cut only along grid lines between rows and columns so the pieces can be reassembled into a standard 8x8 chessboard.",
                "Place the minimum horizontal and vertical cuts so no piece contains adjacent same-color squares, and enter the minimum piece count.",
                "In a standard chessboard, NO 1x2 or 2x1 pair of adjacent squares ever shares the same color. Therefore, every 2x2 monochromatic block must be severed both horizontally and vertically!",
                List.of(
                        "Examine any 2x2 block of identical color: adjacent squares inside it have the same color.",
                        "Because standard chessboards alternate every adjacent square, NO piece can retain a 1x2 or 2x1 same-color pair.",
                        "Which grid lines pass straight through the 2x2 blocks? Rows 1/2, 3/4, 5/6, 7/8 (odd-indexed dividers: 0, 2, 4, 6)!",
                        "Making 4 horizontal cuts and 4 vertical cuts produces (4+1) * (4+1) = 25 pieces.",
                        "Solution: Cut after indices 0, 2, 4, 6 horizontally and vertically -> 25 pieces minimum."
                ),
                "Cutting along grid lines 1, 3, 5, 7 (0-based 0,2,4,6) both horizontally and vertically severs every monochromatic 2x2 block into 25 valid chessboard-colored pieces (4 of 1x1, 12 of 1x2, 9 of 2x2). (Levitin & Levitin, p. 91)",
                "Mosaic Fracture (D Major)", "Optimal: 25 pieces"));

        add(new PuzzleMeta(15, "Tromino Tilings", 35, 73, 92, "MEDIUM",
                "Divide-and-Conquer + Divisibility", "divide", "O(n^2) tiling", 90,
                "Can right L-trominoes (3-square L tiles) completely tile every n > 0 board of sizes (a) 3^n x 3^n, (b) 5^n x 5^n, and (c) 6^n x 6^n?",
                "Answer (a), (b), (c), state why 5^n x 5^n fails, and interactively tile a 2x3 building block with 2 right trominoes.",
                "Check two requirements: total area must be divisible by 3, AND the smallest case n = 1 must actually be tileable! A 2x3 rectangle tiled by 2 trominoes builds any 6^n x 6^n board.",
                List.of(
                        "For (a), check the smallest case n = 1: can a 3x3 square be tiled by three L-trominoes?",
                        "Placing an L-tromino in a 3x3 corner leaves 6 squares shaped such that only one more L-tromino fits!",
                        "For (b), 5^(2n) is never divisible by 3 (area invariant).",
                        "For (c), 6^n = 2 * 3 * 6^(n-1), so every 6^n x 6^n board decomposes into 2x3 rectangles, each tiled by 2 opposite L-trominoes.",
                        "Solution: (a) No, (b) No (area not divisible by 3), (c) Yes, and place 2 interlocking L-trominoes in the 2x3 block."
                ),
                "(a) No: 3x3 fails by exhaustive check of corner placements. (b) No: 5^(2n) is not divisible by 3. (c) Yes: partition any 6^n x 6^n board into 2x3 rectangles, each tiled by 2 right trominoes. (Levitin & Levitin, p. 92)",
                "L-Shape Waltz (G Major)", "Answers: No, No, Yes"));

        add(new PuzzleMeta(16, "Making Pancakes", 36, 73, 93, "MEDIUM",
                "Decrease-by-Two", "decrease", "O(n) optimal schedule", 80,
                "A skillet holds at most 2 pancakes at once. Each pancake needs 1 minute per side (2 sides each). Frying 1 or 2 pancakes takes 1 minute.",
                "Cook 3 pancakes on both sides in 3 minutes in the skillet simulator, then enter the minimum time for n = 1 and general n > 1.",
                "Don't leave half the skillet idle! With 3 pancakes (6 total sides), swap one half-cooked pancake out on minute 2 so all 3 finish in 3 minutes.",
                List.of(
                        "Total sides to fry for 3 pancakes = 6; at 2 sides/minute, 3 minutes is the theoretical lower bound.",
                        "Minute 1: fry P1(A) + P2(A).",
                        "Minute 2: flip P1 to B, remove P2 temporarily, and fry P3(A)! Now P1 is done.",
                        "Minute 3: fry P2(B) + P3(B). Watch out: n = 1 cannot share the skillet, so n = 1 takes 2 minutes!",
                        "Solution: 3-minute 3-pancake schedule; n = 1 takes 2 min; n > 1 takes n min."
                ),
                "By interleaving 3 pancakes in 3 minutes (1A+2A, 1B+3A, 2B+3B) and pairing remaining even pairs (decrease-by-2), any n > 1 takes n minutes; n = 1 is an exception taking 2 minutes. (Levitin & Levitin, p. 93)",
                "Skillet Rhythm (F Major)", "Optimal: 3 min, n=1->2, n>1->n"));

        add(new PuzzleMeta(17, "A King's Reach", 36, 73, 93, "MEDIUM",
                "BFS Wave & Square Formula", "analysis", "O(1) formula", 85,
                "A chess king stands on an infinite chessboard and makes exactly n moves (revisiting squares is allowed). Compare (a) standard 8-direction moves vs (b) horizontal/vertical only.",
                "Explore the n = 0..4 wave simulator, select the general formulas, and verify n = 1 (8-dir) and n = 5 (both modes).",
                "Look at the parity and bounding box after n moves. Beware the n = 1 edge case in 8-direction mode where the king must leave its starting square and cannot return in 1 step!",
                List.of(
                        "In 8-dir mode for n > 1, the king can reach every square in a (2n + 1) x (2n + 1) box—including its start square!",
                        "At n = 1 in 8-dir mode, the king must move to one of the 8 neighbors and cannot stay on its origin (8, not 9).",
                        "In 4-dir (orthogonal) mode, each move flips the square's checkerboard color!",
                        "The orthogonal diamond of same-parity squares forms an (n + 1) x (n + 1) rotated grid -> (n + 1)^2 squares.",
                        "Solution: n=1 (8-dir) = 8; 8-dir (n>1) = (2n+1)^2 (n=5 -> 121); 4-dir = (n+1)^2 (n=5 -> 36)."
                ),
                "After n > 1 standard moves the king reaches all (2n+1)^2 squares (8 when n=1). Without diagonals, parity alternates each move, yielding (n+1)^2 reachable squares. (Levitin & Levitin, pp. 93-94)",
                "Royal Wave (Bb Lydian)", "Answers: 8, (2n+1)^2, (n+1)^2"));

        add(new PuzzleMeta(18, "A Corner-to-Corner Journey", 36, 73, 94, "MEDIUM",
                "Checkerboard Coloring Invariant", "invariants", "O(1) parity proof", 70,
                "Can a chess knight start at the lower-left corner (a1) of an 8x8 chessboard, visit all 64 squares exactly once, and finish at the upper-right corner (h8)?",
                "Test knight hops on the 8x8 board, declare whether the journey is possible, enter the required move count, and pick the invariant proof.",
                "Watch the checkerboard color indicator as the knight jumps. Every knight move leaps from a dark square to a light square or vice versa!",
                List.of(
                        "Visiting all 64 squares once requires how many knight jumps?",
                        "64 squares = 63 jumps (an ODD number of color flips).",
                        "After 63 color flips, the ending square MUST have the OPPOSITE color from a1.",
                        "Check the colors of a1 (lower-left) and h8 (upper-right): both are DARK squares!",
                        "Solution: Impossible; 63 moves require opposite-colored endpoints, but a1 and h8 share the same color."
                ),
                "Visiting 64 squares requires 63 moves; since every knight jump switches square color, 63 jumps must end on the opposite color. Yet a1 and h8 are the same color, proving impossibility. (Levitin & Levitin, p. 94)",
                "Knight's Parity (C# Minor)", "Answer: Impossible (63 moves)"));

        add(new PuzzleMeta(19, "Page Numbering", 36, 73, 94, "MEDIUM",
                "Piecewise Formula & Binary Search", "analysis", "O(log N) search", 75,
                "Book pages are numbered sequentially 1, 2, ..., N. Exactly 1,578 decimal digits are printed in total.",
                "Use the digit-tier visualizer and determine the exact number of pages N in the book.",
                "Count digits in tiers: 1-digit pages (1..9) use 9 digits; 2-digit pages (10..99) use 180 digits; remaining digits belong to 3-digit pages.",
                List.of(
                        "Pages 1..9 use 9 * 1 = 9 digits.",
                        "Pages 10..99 use 90 * 2 = 180 digits (cumulative 189).",
                        "Remaining digits for 3-digit pages: 1578 - 189 = 1389.",
                        "Divide 1389 by 3 = 463 three-digit pages -> 99 + 463 = 562.",
                        "Solution: N = 562 pages."
                ),
                "D(n) = 189 + 3(n - 99) for 100 <= n <= 999. Solving 189 + 3(n - 99) = 1578 gives 3(n - 99) = 1389, so n = 99 + 463 = 562 pages. (Levitin & Levitin, pp. 94-95)",
                "Archival Digits (Eb Major)", "Answer: 562 pages"));

        add(new PuzzleMeta(20, "Maximum Sum Descent", 36, 73, 95, "MEDIUM",
                "Dynamic Programming", "dp", "O(R^2) bottom-up DP", 95,
                "Positive integers form a 6-row triangle. Starting at the apex (5), descend row by row to adjacent numbers (left-down or right-down) to maximize the path sum.",
                "Click one adjacent number per row from top to bottom to trace the true maximum-sum descent.",
                "A greedy choice at the top (5 -> 12) can trap you in weaker subtrees! Dynamic Programming evaluates optimal sub-paths from bottom to top or top to bottom.",
                List.of(
                        "Watch out: picking 12 on row 2 looks greedy, but explore what lies beneath 8 on the right!",
                        "At row 5, the number 14 sits on the right side above 13 at the base.",
                        "Try computing the best sum reachable at each node from top to bottom.",
                        "Check the right-hand path: 5 + 8 + 11 + 8 + 14 + 13.",
                        "Optimal path: [5 -> 8 -> 11 -> 8 -> 14 -> 13], columns [0, 1, 2, 3, 4, 5], sum = 59 (beating greedy 53)."
                ),
                "Dynamic Programming computes M[r][c] = val[r][c] + max(M[r-1][c-1], M[r-1][c]), discovering optimal sum 59 along [5, 8, 11, 8, 14, 13], beating the greedy trap of 53. (Levitin & Levitin, p. 95)",
                "Apex Cascade (A Major)", "Optimal sum: 59"));

        // --- HARD (#21 - #30) ---
        add(new PuzzleMeta(21, "Square Dissection", 37, 73, 96, "HARD",
                "Odd-to-Even Transformation", "transform", "O(1) constructive splits", 115,
                "A unit square can be split using Quarter Split (+3 squares via 2x2) or L-Border Split (replace 1 square with 2k squares: a (k-1)x(k-1) square plus 2k-1 border squares).",
                "Dissect 1 square into exactly 9 smaller squares, and highlight all integers n > 1 for which square dissection is IMPOSSIBLE.",
                "Every corner of the large square must be occupied by its own sub-square unless one sub-square covers multiple corners (impossible for n > 1!). Try reaching even n first, then add +3.",
                List.of(
                        "Can you fit 2 or 3 smaller squares into a large square so all 4 right-angle corners are covered cleanly?",
                        "n = 2, 3, and 5 are impossible! Every n >= 6 works by reducing odd n to even (n - 3) plus a 2x2 quarter split.",
                        "To reach n = 9: first use L-Border (k = 3) to split 1 square into 2*3 = 6 squares.",
                        "Then apply one Quarter Split (+3 squares) to any of those 6 squares: 6 + 3 = 9!",
                        "Solution: L-Border(k=3) + Quarter Split -> 9 squares (2 ops); impossible values = [2, 3, 5]."
                ),
                "A square can be dissected into any n > 1 smaller squares except n = 2, 3, 5. Any even n = 2k uses a (k-1)x(k-1) corner + 2k-1 border squares; odd n > 5 dissects into n-3 then quarters one square (+3). (Levitin & Levitin, p. 96)",
                "Fractal Subdivision (F# Minor)", "Optimal: 2 ops & [2, 3, 5]"));

        add(new PuzzleMeta(22, "Team Ordering", 37, 73, 97, "HARD",
                "Decrease-by-One / Tournament Path", "graph", "O(n^2) insertion", 120,
                "Six teams played a round-robin tournament with no ties. Arrange all 6 teams in a sequence so EVERY team defeated the team immediately following it.",
                "Order all 6 teams into a valid chain of consecutive wins and confirm whether such an ordering always exists for any n-team tournament.",
                "Sorting by total wins fails when cyclic upsets exist! Instead, build the chain incrementally: insert each new team right before the first team in the current chain that lost to it (or at the end).",
                List.of(
                        "Cycles exist here: Alpha(3 wins), Cobalt(3), Echo(3) vs Bravo(2), Delta(2), Flare(2) — win count alone won't work.",
                        "Use decrease-by-one insertion: maintain a valid win-chain and insert the next team before the first team it beat.",
                        "Check who beat Alpha, or who lost to Flare!",
                        "One valid chain starts with Echo (who beat Alpha) and ends with Flare (beat Alpha, Bravo).",
                        "Solution: Always possible (Yes); e.g. Echo -> Alpha -> Bravo -> Cobalt -> Delta -> Flare."
                ),
                "By mathematical induction (decrease-by-1 insertion), any tournament graph without ties always contains a Hamiltonian path: insert team k before the first team on the path it beat, or at the tail if it lost to all. (Levitin & Levitin, p. 97)",
                "Tournament Arc (E Major)", "Answer: Always Yes + valid chain"));

        add(new PuzzleMeta(23, "Polish National Flag Problem", 37, 73, 97, "HARD",
                "Two-Pointer Hoare Partition", "decrease", "O(n) time, O(1) space", 100,
                "Ten checkers (5 Red, 5 White) lie in a row: W R W W R W R R W R. Only pairwise swaps are allowed.",
                "Move all Red checkers before all White checkers in the minimum possible number of swaps.",
                "Point one pointer at the leftmost White checker and another at the rightmost Red checker. Swap them until the two pointers cross!",
                List.of(
                        "There are 5 Red checkers, so the final layout must have all 5 Red checkers in slots 1..5.",
                        "Count how many White checkers currently sit in slots 1..5: indices 0, 2, 3 (three Whites!).",
                        "Each swap can fix at most one misplaced White and one misplaced Red simultaneously -> lower bound is 3 swaps.",
                        "Swap leftmost W with rightmost R: (0,9), then (2,7), then (3,6).",
                        "Optimal 3 swaps: (0,9), (2,7), (3,6)."
                ),
                "Hoare's two-pointer partition scans inward from leftmost White and rightmost Red, fixing two misplaced checkers per swap in exactly 3 swaps (matching the 3 Whites in the first 5 slots). (Levitin & Levitin, p. 97)",
                "Dual Pointer (B Minor)", "Optimal: 3 swaps"));

        add(new PuzzleMeta(24, "Chessboard Colorings", 37, 73, 98, "HARD",
                "Greedy Graph Coloring & Latin Squares", "greedy", "O(n^2) construction", 140,
                "Find the minimum colors for an n x n chessboard (n > 1) so no two identical chess pieces on same-colored squares threaten each other: (a) Knight, (b) Bishop, (c) King, (d) Rook.",
                "Fill the general-n formulas AND paint a valid 4-color 4x4 Rook coloring (Latin square) in the interactive board.",
                "For Knights watch n = 2 vs n > 2! Bishops share diagonals -> look at a column or main diagonal. Kings threaten 2x2 blocks. Rooks threaten full rows/columns -> Latin square.",
                List.of(
                        "(a) Knight: for n = 2 no two squares are a knight's move apart (1 color!); for n > 2 standard 2-color chessboard works.",
                        "(b) Bishop: all n squares on the main diagonal threaten each other -> at least n colors; extend columns uniformly.",
                        "(c) King: any 2x2 block of 4 squares is mutually adjacent -> 4 colors tiling 2x2 blocks.",
                        "(d) Rook: every row/column needs n distinct colors -> cyclic shift Latin square (0,1,2,3 / 3,0,1,2 / ...).",
                        "Solution: Knight n=2: 1, n>2: 2; Bishop: n; King: 4; Rook: n + 4x4 Latin square."
                ),
                "Knight: 1 (n=2) or 2 (n>2); Bishop: n (column-extended main diagonal); King: 4 (repeating 2x2 blocks); Rook: n (cyclic Latin square). (Levitin & Levitin, pp. 98-99)",
                "Chromatic Strategy (Ab Major)", "Answers: 1, 2, n, 4, n"));

        add(new PuzzleMeta(25, "The Best Time to Be Alive", 37, 73, 99, "HARD",
                "Sweep-Line & QuickSort", "transform", "O(n log n) sweep", 120,
                "Given 8 scientists with birth and death years (open intervals: if A died in the same year B was born, A's death occurs BEFORE B's birth), find the peak interval.",
                "Use the timeline scanner to find the maximum simultaneous living scientists, the exact peak interval (start, end), and the tie-breaking rule.",
                "Convert each interval (b, d) into two bracket events: '+1' at b and '-1' at d. Sort events by year (placing deaths before births on ties) and sweep left to right!",
                List.of(
                        "Pay close attention to 1879 (Maxwell died, Einstein born) and 1912 (Poincare died, Turing born)!",
                        "Because death precedes birth in the same year, the alive count drops before rising at those ties.",
                        "Sweep across 1916 (Shannon born) while Curie(1934), Einstein(1955), Noether(1935), Turing(1954), von Neumann(1957) are all alive.",
                        "At 1916 the count hits 6, then drops to 5 in 1934 when Curie dies.",
                        "Solution: Max alive = 6 during (1916, 1934), tie rule = Death before birth."
                ),
                "Sorting all 16 birth/death bracket events with QuickSort (deaths before births on identical years) and sweeping left-to-right identifies a unique peak of 6 scientists during (1916, 1934). (Levitin & Levitin, p. 99)",
                "Chrono Sweep (C Minor)", "Answer: 6 alive in (1916, 1934)"));

        add(new PuzzleMeta(26, "Find the Rank", 37, 73, 100, "HARD",
                "Permutation Ranking / Factoradic", "analysis", "O(k^2) or O(k)", 90,
                "All 720 permutations of {G, I, N, R, T, U} are listed in lexicographic order from GINRTU (#1) to UTRNIG (#720).",
                "Find the exact 1-based position (rank) occupied by TURING.",
                "Either count words preceding TURING letter by letter, or count words AFTER TURING and subtract from 6! = 720.",
                List.of(
                        "Sorted letters are [G, I, N, R, T, U]. Total permutations = 6! = 720.",
                        "Counting words AFTER TURING is super clean: any word starting with U comes after T.",
                        "How many U***** words exist? 5! = 120.",
                        "Starting with TU: remaining {G, I, N, R} -> TUR comes before TUI/TUG/TUN? Wait: after TUR come TURN** (since N > I)! There are 2! = 2 words (TURNGI, TURNIG).",
                        "Solution: 720 - (5! + 2!) = 720 - 122 = 598."
                ),
                "Words following TURING are U***** (5! = 120) and TURN** (2! = 2). Thus TURING sits at rank 720 - 122 = 598. (Levitin & Levitin, p. 100)",
                "Lexicon Engine (D Minor)", "Answer: 598"));

        add(new PuzzleMeta(27, "The Icosian Game", 38, 73, 100, "HARD",
                "Hamiltonian Circuit (Backtracking)", "graph", "O(b^V) pruned DFS", 150,
                "Sir William Hamilton's dodecahedron board connects 20 cities along 30 edges.",
                "Trace a circular Hamiltonian tour visiting all 20 cities exactly once and returning directly to your starting city.",
                "Every vertex has degree 3. Avoid creating stranded degree-1 dead ends by hugging edges cleanly around the outer, middle, and inner pentagons.",
                List.of(
                        "You must visit all 20 vertices once and end on a city directly connected to city #1.",
                        "Whenever you enter a pentagon ring, try sweeping 4 of its 5 edges before diving inward or outward.",
                        "Notice the 5 spokes connecting outer (0..4) to middle (5..14), and 5 spokes from middle to inner (15..19).",
                        "Keep track of unvisited neighbors: if an unvisited city ever has 0 unvisited exits back out, backtrack early!",
                        "Sample valid cycle (0-indexed): 0-1-2-3-4-13-14-19-15-6-5-7-8-16-17-10-9-11-12-18... (use Solver after win or follow edges carefully)."
                ),
                "The dodecahedron graph admits 30 distinct Hamiltonian circuits (up to orientation/starting shift). Backtracking DFS over the CustomGraph adjacency list finds a valid 20-cycle cleanly. (Levitin & Levitin, p. 100)",
                "Dodecahedron Orbit (E Minor)", "Optimal: 20-city closed tour"));

        add(new PuzzleMeta(28, "Figure Tracing", 38, 74, 101, "HARD",
                "Eulerian Circuit/Path (Hierholzer)", "invariants", "O(V + E) Hierholzer", 165,
                "For each of the three figures (a, b, c), either trace every edge exactly once without lifting your pen, or prove it impossible.",
                "Complete full single-stroke traces for Figure (a) and Figure (b), and declare Figure (c) impossible with its exact odd-degree vertex count.",
                "By Euler's theorem, a connected graph is traceable iff it has 0 odd-degree vertices (Euler circuit, any start) or 2 odd-degree vertices (Euler path, must start & end at the two odd vertices!).",
                List.of(
                        "Check vertex degrees first! Even-degree vertices let you pass through cleanly; odd-degree vertices must be endpoints.",
                        "Figure (a) has all even degrees -> start anywhere and return to your start.",
                        "Figure (b) has ONLY TWO odd-degree vertices: top and bottom tips of the vertical diameter inside the circle (v3 and v10)! Start at one, end at the other.",
                        "Figure (c) sailboat has FOUR odd-degree vertices (bow, stern, mast-top, mast-base) -> impossible!",
                        "Solution: Trace all 20 edges of (a), trace all 21 edges of (b) starting at one odd endpoint of the central vertical diameter, and mark (c) Impossible with 4 odd vertices."
                ),
                "(a) All 15 vertices have even degree -> Euler circuit (20 edges). (b) Connected with exactly 2 odd-degree vertices (endpoints of the vertical diameter) -> Euler path (21 edges). (c) Has 4 odd-degree vertices (> 2) -> impossible. (Levitin & Levitin, pp. 101-103)",
                "Eulerian Pen (G Minor)", "Optimal: (a) 20 edges, (b) 21 edges, (c) 4 odd"));

        add(new PuzzleMeta(29, "Magic Square Revisited", 39, 74, 103, "HARD",
                "Backtracking + D4 Symmetry", "graph", "O(8) via symmetry", 155,
                "Fill a 3x3 grid with distinct digits 1..9 so every row, column, and main diagonal shares the same magic sum.",
                "Lock in the magic sum and center digit, then forge and store all 8 distinct 3x3 magic squares using rotations and reflections.",
                "Add the middle row, middle column, and both diagonals: 3*center + sum(1..9) = 4*magicSum, forcing center = 5! Every pair opposite 5 sums to 10, and 1 cannot sit in a corner.",
                List.of(
                        "Magic sum = (1 + 2 + ... + 9) / 3 = 45 / 3 = 15.",
                        "Summing the 4 lines through the center proves 3*e + 45 = 60, so the center cell MUST be 5.",
                        "Corner cells participate in 3 magic lines, so even numbers {2, 4, 6, 8} must go in the corners!",
                        "Find just ONE Lo Shu magic square (e.g. [8,1,6 / 3,5,7 / 4,9,2]), then rotate 90° and reflect to populate all 8.",
                        "Solution: Magic sum = 15, Center = 5, plus all 8 D4 symmetries of [8,1,6,3,5,7,4,9,2]."
                ),
                "Each order-3 magic square has sum 15 and center 5, leaving 2 choices for the edge-1/9 pair and 2 for 6/8 — yielding 8 symmetric squares under the dihedral group D4. (Levitin & Levitin, pp. 103-104)",
                "Lo Shu Symmetry (C Lydian)", "Answer: Sum 15, Center 5, all 8 squares"));

        add(new PuzzleMeta(30, "Cutting a Stick", 39, 74, 105, "HARD",
                "Decrease-by-Half", "decrease", "O(log_2 n) cuts", 110,
                "A 100-unit rod must be cut into 100 pieces of length 1. On each cut, you may stack any subset of current pieces and saw through all of them simultaneously.",
                "Reduce the 100-unit stick completely into 100 unit-length pieces in at most 7 simultaneous cuts, and select the general formula.",
                "To minimize cuts, always cut the longest remaining piece (and every piece > 1) as close to half as possible: 100 -> 50 -> 25 -> 13 -> 7 -> 4 -> 2 -> 1.",
                List.of(
                        "Notice that cutting multiple pieces simultaneously means only the LONGEST piece determines how many cuts remain!",
                        "Cutting a piece of length L in half yields ceil(L/2) and floor(L/2).",
                        "Track the longest piece from 100: Cut 1 -> 50, Cut 2 -> 25, Cut 3 -> 13, Cut 4 -> 7, Cut 5 -> 4, Cut 6 -> 2, Cut 7 -> 1.",
                        "Always cut all groups with length > 1 simultaneously at floor(len/2) (or ceil(len/2)).",
                        "Solution: 7 simultaneous halving cuts; general minimum for length n is ceil(log2(n))."
                ),
                "Simultaneous cutting makes the longest piece length a monovariant: each optimal cut halves every piece > 1, reducing 100 -> 50 -> 25 -> 13 -> 7 -> 4 -> 2 -> 1 in ceil(log2(100)) = 7 cuts. (Levitin & Levitin, p. 105)",
                "Binary Laser (A Minor)", "Optimal: 7 cuts, ceil(log2 n)"));
    }
}
