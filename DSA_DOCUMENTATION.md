# AlgoVerse Data Structures & Algorithms Reference

Every core index, cache, leaderboard, queue, graph, and solver algorithm in `AlgoVerse` is powered by **12 zero-dependency custom DSA classes** inside `src/main/java/com/algoverse/dsa/`:

| Custom Class | Complexity | Role in AlgoVerse |
|---|---|---|
| `CustomArrayList<E>` | Amortized $O(1)$ append, $O(1)$ index get | Ordered puzzle catalog, room players list, history & badges |
| `CustomLinkedList<E>` | $O(1)$ head/tail add & bounded eviction | Fixed-capacity room chat log & recent operative activity feed |
| `CustomStack<E>` | $O(1)$ push/pop/peek | Backtracking / DFS traversal state (Puzzle #22/#27/#28) & undoable stacks |
| `CustomQueue<E>` | $O(1)$ circular-array enqueue/dequeue/rotate | Multiplayer skip-and-retry puzzle rotation (`moveFrontToBack`) & BFS |
| `CustomHashMap<K, V>` | $O(1)$ avg put/get/remove with power-of-2 resizing | Primary store tables (`usersById`, `roomsByCode`, `sessions`, `puzzleRecords`) & grouping |
| `CustomMaxHeap<E>` | $O(\log n)$ insert/extract, $O(k \log n)$ `topK` | Live leading operative per room & Top-K global/puzzle leaderboard selection |
| `CustomMinHeap<E>` | $O(\log n)$ insert/extractMin | Priority-ordered events & lowest-time selection |
| `CustomTrie` | $O(L + k)$ prefix lookup | Instant username/ID operative search & puzzle title prefix search |
| `CustomGraph<V>` | $O(V + E)$ BFS | Social friend graph (`bfsDistances` for mutual friend-of-friend suggestions & non-friend checks) + Eulerian/Hamiltonian graph solvers (#27, #28) |
| `CustomDisjointSet` | $O(\alpha(n))$ near-$O(1)$ union/find | Puzzle #8 Union-Find jigsaw section invariant & connected-component verification |
| `CustomAVLTree<K, V>` | $O(\log n)$ insert/delete/rank | Balanced self-rotating global score rank index (`globalRankTree`) |
| `SortingAlgorithms` | $O(n \log n)$ `mergeSort` & `quickSort` | Deterministic stable leaderboard ties (`Scoreboard`, `Room` final placements) & Sweep-line sorting (#25) |

## Puzzles #1–#30 Mapping (*Algorithmic Puzzles*, pp. 32–39)
- **Easy (#1–#10, pp. 32–34)**: #1 Wolf/Goat/Cabbage (State-space BFS), #2 Glove Selection (Adversary/Pigeonhole), #3 Rectangle Dissection (Loop invariant), #4 Ferrying Soldiers (Decrease-by-one), #5 Row-Column Exchanges (Row/col set invariant), #6 Finger Counting (Modular arithmetic mod 8), #7 Bridge Crossing at Night (Greedy / shortest-pair exchange), #8 Jigsaw Assembly (Disjoint-Set invariant $n-1$), #9 Mental Arithmetic (Gauss mirror pairing), #10 Eight Coins (Ternary decision tree, 2 weighings).
- **Medium (#11–#20, pp. 34–36)**: #11 Stack of Fake Coins (Weighted binary/radix encoding in 1 weighing), #12 Questionable Tiling (Contradiction staircase), #13 Blocked Paths (2D Dynamic Programming), #14 Chessboard Reassembly (2x2 parity adjacency cuts), #15 Tromino Tilings (Divide-and-conquer + mod-3 area invariant), #16 Making Pancakes (Optimal interleaved pipeline scheduling), #17 King's Reach (Chebyshev vs Manhattan lattice growth), #18 Corner to Corner (Checkerboard bicoloring parity), #19 Page Numbering (Digit-bucket analysis), #20 Maximum-Sum Descent (Bottom-up triangle DP).
- **Hard (#21–#30, pp. 36–39)**: #21 Square Dissection (Inductive base cases & corner-covering bound), #22 Team Ordering (Tournament Hamiltonian path insertion), #23 Polish National Flag (Hoare 2-pointer minimum-swap partition), #24 Chessboard Colorings (Graph chromatic numbers for Knight/Bishop/King/Rook), #25 Best Time to Be Alive (Sweep-line interval sorting), #26 Find the Rank (Factorial number system permutation ranking), #27 The Icosian Game (Hamiltonian circuit backtracking), #28 Tracing Figures (Hierholzer Eulerian trail + odd-vertex degree parity), #29 Magic Squares (D4 symmetry group + backtracking), #30 Cutting a Stick (Simultaneous binary halving $\lceil \log_2 n \rceil$).
