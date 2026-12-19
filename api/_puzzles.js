'use strict';

/**
 * Zero-dependency JS port of AlgoVerse's PuzzleEngine (#1–#30).
 * Reads verbatim metadata, hints, tutorials, geometry data, and solutions
 * exported from Java PuzzleRegistry / PuzzleEngine in `_puzzles_data.json`.
 */
const PUZZLES_LIST = require('./_puzzles_data.json');

const BY_ID = new Map();
for (const p of PUZZLES_LIST) BY_ID.set(p.id, p);

const toInt = (v, def = -1) => {
    const n = Number(v);
    return Number.isFinite(n) ? Math.trunc(n) : def;
};
const toStr = (v, def = '') => (v === null || v === undefined ? def : String(v));
const toBool = (v, def = false) => (typeof v === 'boolean' ? v : def);
const toArr = (v) => (Array.isArray(v) ? v : []);
const toIntArr = (v) => toArr(v).map((x) => toInt(x, -999)).filter((x) => x !== -999);

function getMeta(id) {
    return BY_ID.get(Number(id)) || null;
}

function getAllMetas() {
    return PUZZLES_LIST;
}

function toSummary(meta) {
    return {
        id: meta.id,
        title: meta.title,
        bookPage: meta.bookPage,
        hintPage: meta.hintPage,
        solutionPage: meta.solutionPage,
        difficulty: meta.difficulty,
        strategy: meta.strategy,
        strategyKey: meta.strategyKey,
        complexity: meta.complexity,
        parTimeSeconds: meta.parTimeSeconds,
        statement: meta.statement,
        objective: meta.objective,
        musicTitle: meta.musicTitle,
        optimalInfo: meta.optimalInfo
    };
}

function toDetail(meta) {
    return {
        ...toSummary(meta),
        tutorial: meta.tutorial,
        freeHintsCount: 3,
        data: meta.data || {}
    };
}

function startActionState(id) {
    if (id === 2) {
        return { remBlackL: 5, remBlackR: 5, remBrownL: 3, remBrownR: 3, remGrayL: 2, remGrayR: 2, drawn: [] };
    }
    if (id === 10) {
        return { candidates: [1, 2, 3, 4, 5, 6, 7, 8], weighings: [] };
    }
    if (id === 11) {
        return { candidates: [1, 2, 3, 4, 5, 6, 7, 8, 9, 10], secretStack: 1 + Math.floor(Math.random() * 10), weighings: [] };
    }
    return {};
}

function sanitizeActionState(id, state) {
    const copy = Object.assign({}, state || {});
    if (id === 11) delete copy.secretStack;
    return copy;
}

function handleAction(id, state, payload) {
    const s = Object.assign(startActionState(id), state || {});
    const action = toStr(payload && payload.action, id === 2 ? 'draw' : 'weigh').toLowerCase();

    if (id === 2) {
        if (action === 'reset') return startActionState(2);
        let { remBlackL, remBlackR, remBrownL, remBrownR, remGrayL, remGrayR } = s;
        const drawn = Array.isArray(s.drawn) ? s.drawn.slice() : [];
        let picked = null;
        if (remBlackL > 0) { remBlackL--; picked = 'Black-L'; }
        else if (remBrownL > 0) { remBrownL--; picked = 'Brown-L'; }
        else if (remGrayL > 0) { remGrayL--; picked = 'Gray-L'; }
        else if (remBlackR > 0) { remBlackR--; picked = 'Black-R'; }
        else if (remBrownR > 0) { remBrownR--; picked = 'Brown-R'; }
        else if (remGrayR > 0) { remGrayR--; picked = 'Gray-R'; }
        else { throw new Error('The drawer is empty.'); }
        drawn.push(picked);
        return { remBlackL, remBlackR, remBrownL, remBrownR, remGrayL, remGrayR, drawn, lastDrawn: picked };
    }

    if (id === 10) {
        if (action === 'reset') return startActionState(10);
        const left = toIntArr(payload.left);
        const right = toIntArr(payload.right);
        if (!left.length || !right.length) throw new Error('Both pans must contain at least one coin.');
        if (left.length !== right.length) throw new Error('Place the exact same number of coins on both pans (no weights!).');
        const ls = new Set(), rs = new Set();
        for (const c of left) {
            if (c < 1 || c > 8 || ls.has(c)) throw new Error('Invalid or duplicate coin #' + c);
            ls.add(c);
        }
        for (const c of right) {
            if (c < 1 || c > 8 || rs.has(c) || ls.has(c)) throw new Error('Coin #' + c + ' cannot be on both pans or duplicated.');
            rs.add(c);
        }
        const cands = toIntArr(s.candidates);
        const inL = [], inR = [], out = [];
        for (const c of cands) {
            if (ls.has(c)) inL.push(c);
            else if (rs.has(c)) inR.push(c);
            else out.push(c);
        }
        let outcome, nextCands;
        if (out.length >= inL.length && out.length >= inR.length) { outcome = 'BALANCED'; nextCands = out; }
        else if (inL.length >= inR.length) { outcome = 'LEFT_LIGHTER'; nextCands = inL; }
        else { outcome = 'RIGHT_LIGHTER'; nextCands = inR; }
        const weighings = (Array.isArray(s.weighings) ? s.weighings : []).slice();
        weighings.push({ step: weighings.length + 1, left, right, outcome, remaining: nextCands });
        return { candidates: nextCands, weighings, lastOutcome: outcome };
    }

    if (id === 11) {
        if (action === 'reset') return startActionState(11);
        const counts = toIntArr(payload.counts);
        if (counts.length !== 10) throw new Error('Provide coin counts for all 10 stacks.');
        let totalCoins = 0;
        for (let i = 0; i < 10; i++) {
            if (counts[i] < 0 || counts[i] > 10) throw new Error('Stack #' + (i + 1) + ' count must be between 0 and 10.');
            totalCoins += counts[i];
        }
        if (totalCoins === 0) throw new Error('Place at least 1 coin on the analytical scale.');
        const cands = toIntArr(s.candidates);
        const secret = toInt(s.secretStack, 1);
        const groups = new Map();
        for (const sid of cands) {
            const c = counts[sid - 1];
            if (!groups.has(c)) groups.set(c, []);
            groups.get(c).push(sid);
        }
        let chosenExcess = -1, bestSize = -1;
        for (const [k, g] of groups.entries()) {
            if (g.length > bestSize || (g.length === bestSize && g.includes(secret))) {
                bestSize = g.length;
                chosenExcess = k;
            }
        }
        const nextCands = groups.get(chosenExcess) || [];
        const weight = 10 * totalCoins + chosenExcess;
        const weighings = (Array.isArray(s.weighings) ? s.weighings : []).slice();
        weighings.push({ step: weighings.length + 1, counts, totalCoins, weight, excessGrams: chosenExcess, remaining: nextCands });
        return { candidates: nextCands, secretStack: secret, weighings, lastWeight: weight, lastExcess: chosenExcess };
    }

    throw new Error('Puzzle #' + id + ' has no interactive action endpoint');
}

const ok = (optimal, moves, feedback) => ({ correct: true, optimal: !!optimal, moves: moves || 0, feedback, details: {} });
const fail = (feedback, moves = 0) => ({ correct: false, optimal: false, moves, feedback, details: {} });

function validate(id, subRaw, actionStateRaw) {
    const sub = subRaw && typeof subRaw === 'object' ? subRaw : {};
    const act = actionStateRaw && typeof actionStateRaw === 'object' ? actionStateRaw : {};
    const meta = getMeta(id);
    const data = (meta && meta.data) || {};

    switch (Number(id)) {
        case 1: {
            const raw = toArr(sub.moves);
            if (!raw.length) return fail('Make crossings to move Man, Wolf, Goat, and Cabbage to the right bank.');
            let man = false, wolf = false, goat = false, cabbage = false, step = 0;
            for (const item of raw) {
                step++;
                const p = toStr(item).trim().toUpperCase();
                if (p === 'NONE' || p === 'EMPTY') {}
                else if (p === 'WOLF') { if (wolf !== man) return fail(`Step ${step}: Wolf is on the opposite bank.`, step); wolf = !wolf; }
                else if (p === 'GOAT') { if (goat !== man) return fail(`Step ${step}: Goat is on the opposite bank.`, step); goat = !goat; }
                else if (p === 'CABBAGE') { if (cabbage !== man) return fail(`Step ${step}: Cabbage is on the opposite bank.`, step); cabbage = !cabbage; }
                else return fail('Invalid passenger: ' + p, step);
                man = !man;
                if (wolf === goat && wolf !== man) return fail(`Step ${step}: Wolf ate the Goat while unattended!`, step);
                if (goat === cabbage && goat !== man) return fail(`Step ${step}: Goat ate the Cabbage while unattended!`, step);
            }
            if (!(man && wolf && goat && cabbage)) return fail('Not all passengers reached the right bank safely.', step);
            return ok(step === 7, step, step === 7 ? 'Optimal 7-crossing river transfer achieved!' : `All crossed safely in ${step} trips (optimal is 7).`);
        }
        case 2: {
            const a = toInt(sub.partA), b = toInt(sub.partB);
            if (a !== 11) return fail(a === 4 ? 'Hint: Gloves are left- or right-handed (not socks!). All 10 left-hand gloves can fail to match.' : 'Part (a) is incorrect. Count worst-case same-hand gloves first.');
            if (b !== 19) return fail('Part (b) is incorrect. An adversary can give all 10 black, all 6 brown, and 2 left gray gloves before the 19th forces a gray pair.');
            return ok(true, 2, 'Exact worst-case adversary bounds verified: 11 and 19 gloves.');
        }
        case 3: {
            const ops = toArr(sub.ops);
            let rects = 1, tris = 0;
            for (const o of ops) {
                const op = (o && typeof o === 'object' ? toStr(o.op) : toStr(o)).toLowerCase();
                if (op === 'diag') { if (rects < 1) return fail('No rectangle left for diagonal split.'); rects--; tris += 2; }
                else if (op === 'hsplit') { if (rects < 1) return fail('No rectangle left for horizontal split.'); rects++; }
                else if (op === 'alt') { if (tris < 1) return fail('No right triangle left for altitude split.'); tris++; }
                else return fail('Invalid cut operation: ' + op);
            }
            if (rects !== 0 || tris !== 7) return fail(`Currently ${rects} rectangle(s) and ${tris} right triangle(s); target is 0 and 7.`, ops.length);
            if (toStr(sub.allValuesChoice).toUpperCase() !== 'ALL_GT_1') return fail('Check which integers n > 1 admit a right-triangle dissection.');
            if (toStr(sub.methodChoice).toUpperCase() !== 'ALTITUDE') return fail('Select the geometric cut that splits any right triangle into two right triangles.');
            return ok(ops.length === 6, ops.length, 'Rectangle dissected into 7 right triangles and incremental rule verified!');
        }
        case 4: {
            const raw = toArr(sub.sampleMoves);
            if (!raw.length) return fail('Complete at least one 4-trip cycle ferrying 1 soldier across while returning both boys.');
            let sL = 25, bL = 2, sR = 0, bR = 0, boatR = false, achieved = false, step = 0;
            for (const item of raw) {
                step++;
                const mv = toStr(item).trim().toUpperCase();
                if (mv === 'BB') { if (!boatR) { if (bL < 2) return fail('Fewer than 2 boys on Left bank.', step); bL -= 2; bR += 2; } else { if (bR < 2) return fail('Fewer than 2 boys on Right bank.', step); bR -= 2; bL += 2; } }
                else if (mv === 'B') { if (!boatR) { if (bL < 1) return fail('No boy on Left bank.', step); bL--; bR++; } else { if (bR < 1) return fail('No boy on Right bank.', step); bR--; bL++; } }
                else if (mv === 'S') { if (!boatR) { if (sL < 1) return fail('No soldier on Left bank.', step); sL--; sR++; } else { if (sR < 1) return fail('No soldier on Right bank.', step); sR--; sL++; } }
                else return fail('Invalid boat load: ' + mv, step);
                boatR = !boatR;
                if (sR >= 1 && bL === 2 && !boatR) achieved = true;
            }
            if (!achieved) return fail('Complete a full cycle so at least 1 soldier is across and both boys + boat are back on the left bank.', step);
            if (toInt(sub.totalTrips) !== 100) return fail('Each soldier costs 4 crossings—recalculate total crossings for 25 soldiers.');
            if (toStr(sub.formulaChoice).toUpperCase() !== '4N') return fail('Select the general crossing count formula for n soldiers.');
            return ok(step === 4, step, 'Decrease-by-one cycle verified: 4 crossings per soldier -> 100 crossings total.');
        }
        case 5: {
            if (toBool(sub.possible, true)) return fail('Row swaps keep row sets intact and column swaps keep column sets intact. Check row 2 carefully!');
            const pair = toIntArr(sub.swappedPair);
            if (pair.length !== 2) return fail('Select the 2 numbers on the target table that broke the row/column invariant.');
            const a = Math.min(pair[0], pair[1]), b = Math.max(pair[0], pair[1]);
            if (a !== 5 || b !== 15) return fail('Compare {5,6,7,8} and {13,14,15,16} in the target table to spot the swapped pair.');
            return ok(true, 1, 'Invariant break proven: 5 and 15 traded rows/columns, making transformation impossible.');
        }
        case 6: {
            if (toInt(sub.period) !== 8) return fail('Check the count period: Thumb(1) returns to Thumb(9) moving the same direction.');
            if (toStr(sub.finger).trim().toUpperCase() !== 'INDEX') return fail('Compute 1000 mod 8 = 0, matching the 8th count in the cycle!');
            return ok(true, 1, 'Exact! Period 8 and 1000 mod 8 = 0 lands on the Index finger.');
        }
        case 7: {
            const raw = toArr(sub.trips);
            if (!raw.length) return fail('Send travelers across the bridge with the flashlight.');
            const times = [1, 2, 5, 10], onR = [false, false, false, false];
            let lampR = false, total = 0, step = 0;
            for (const item of raw) {
                step++;
                const g = toIntArr(item);
                if (!g.length || g.length > 2) return fail(`Step ${step}: 1 or 2 people must carry the flashlight.`, step);
                if (g.length === 2 && g[0] === g[1]) return fail(`Step ${step}: Duplicate traveler selected.`, step);
                let mx = 0;
                for (const idx of g) {
                    if (idx < 0 || idx > 3) return fail('Invalid traveler index: ' + idx, step);
                    if (onR[idx] !== lampR) return fail(`Step ${step}: Traveler ${times[idx]}m is not on the flashlight side.`, step);
                    mx = Math.max(mx, times[idx]);
                }
                for (const idx of g) onR[idx] = !onR[idx];
                lampR = !lampR;
                total += mx;
            }
            if (onR.some((v) => !v)) return fail('Not all 4 travelers reached the far side yet.', step);
            if (total > 17) return fail(`All crossed, but it took ${total} minutes. You must cross in 17 minutes or less!`, step);
            return ok(total === 17, step, `Bridge crossed in ${total} minutes (optimal minimum is 17 min)!`);
        }
        case 8: {
            const merges = toArr(sub.sandboxMerges);
            const p = [0,1,2,3,4,5,6,7];
            const find = (x) => (p[x] === x ? x : (p[x] = find(p[x])));
            for (const m of merges) {
                const pair = toIntArr(m);
                if (pair.length !== 2 || pair[0] < 0 || pair[0] >= 8 || pair[1] < 0 || pair[1] >= 8) return fail('Invalid merge pair.');
                const ra = find(pair[0]), rb = find(pair[1]);
                if (ra !== rb) p[rb] = ra;
            }
            const comps = new Set(p.map(find)).size;
            if (comps !== 1) return fail(`Connect all 8 sandbox shards into 1 unified section (currently ${comps}).`, merges.length);
            if (toInt(sub.answer) !== 499) return fail('Each move reduces 500 sections by 1 until 1 section remains.');
            if (toStr(sub.invariantChoice).toUpperCase() !== 'MINUS_ONE') return fail('Select the correct section-count invariant.');
            return ok(merges.length === 7, merges.length, 'Union-Find assembly complete! 500 sections require exactly 499 merges.');
        }
        case 9: {
            if (toInt(sub.pairSum) !== 20) return fail('Check the sum of symmetric mirror pairs like 1 + 19 or 2 + 18.');
            if (toInt(sub.sum) !== 1000) return fail('45 mirror pairs * 20 + 10 diagonal 10s = ?');
            return ok(true, 1, 'Gauss pairing mastered! Total sum = 1000.');
        }
        case 10: {
            const minW = toInt(sub.minWeighings), acc = toInt(sub.accusedCoin);
            const cands = toIntArr(act.candidates), w = toArr(act.weighings);
            if (minW !== 2) return fail(`Minimum weighings in the worst case is NOT ${minW}. Use 3-way scale branching!`, w.length);
            if (!w.length) return fail('Run weighings on the balance scale to uniquely isolate the fake coin.');
            if (w.length > 2) return fail(`You used ${w.length} weighings. Reset and isolate the fake in at most 2 weighings!`, w.length);
            if (cands.length !== 1) return fail(`Not yet uniquely proven! Surviving candidates: [${cands.join(', ')}].`, w.length);
            if (acc !== cands[0]) return fail(`Your weighings proved Coin #${cands[0]} is fake, not Coin #${acc}.`, w.length);
            return ok(true, w.length, `Optimal 2-weighing ternary decision tree! Coin #${acc} uniquely proven fake.`);
        }
        case 11: {
            const minW = toInt(sub.minWeighings), acc = toInt(sub.accusedStack);
            const cands = toIntArr(act.candidates), w = toArr(act.weighings);
            if (minW !== 1) return fail('With an analytical scale giving exact weight, you can solve this in fewer weighings!', w.length);
            if (!w.length) return fail('Weigh a sample on the analytical scale first.');
            if (w.length > 1) return fail(`You used ${w.length} weighings. Reset and solve in exactly 1 weighing!`, w.length);
            if (cands.length !== 1) return fail(`Sample counts had collisions! Surviving stacks: [${cands.join(', ')}].`, w.length);
            if (acc !== cands[0]) return fail(`Your weighing isolated Stack #${cands[0]}, not Stack #${acc}.`, w.length);
            return ok(true, 1, `Single-weighing weighted sample! Stack #${acc} uniquely identified.`);
        }
        case 12: {
            if (toBool(sub.possible, true)) return fail('Try tiling from the top-left corner—every domino avoids a 2x2 square only by forcing a staircase!');
            if (toStr(sub.reasonChoice).toUpperCase() !== 'FORCED_STAIRCASE') return fail('Select the true contradiction proof.');
            return ok(true, 1, 'Contradiction verified: forced diagonal staircase traps the final domino into a 2x2 square.');
        }
        case 13: {
            const ans = toInt(sub.answer), grid = toArr(sub.grid);
            const exp = [[1,1,1,1,1],[1,2,3,4,5],[1,3,0,4,9],[1,4,4,8,17]];
            if (grid.length !== 4) return fail('Fill out the 4x5 DP intersection grid.');
            for (let r = 0; r < 4; r++) {
                const row = toIntArr(grid[r]);
                if (row.length !== 5) return fail(`Incomplete DP table row ${r + 1}.`);
                for (let c = 0; c < 5; c++) {
                    if (r === 2 && c === 2) continue;
                    if (row[c] !== exp[r][c]) return fail(`DP cell (${r + 1},${c + 1}) has ${row[c]}, expected sum of above + left.`);
                }
            }
            if (ans !== 17) return fail('Intersection B has a different path total—check the bottom-right DP cell.');
            return ok(true, 1, '2D Dynamic Programming complete: 17 shortest paths to B!');
        }
        case 14: {
            const hCut = new Array(7).fill(false), vCut = new Array(7).fill(false);
            let hC = 0, vC = 0;
            for (const h of toIntArr(sub.hCuts)) if (h >= 0 && h < 7 && !hCut[h]) { hCut[h] = true; hC++; }
            for (const v of toIntArr(sub.vCuts)) if (v >= 0 && v < 7 && !vCut[v]) { vCut[v] = true; vC++; }
            for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) {
                const col = ((r >> 1) + (c >> 1)) & 1;
                if (c < 7 && !vCut[c] && col === (((r >> 1) + ((c + 1) >> 1)) & 1)) return fail(`Horizontal same-color pair at row ${r + 1}, cols ${c + 1}-${c + 2} needs a vertical cut.`, hC + vC);
                if (r < 7 && !hCut[r] && col === ((((r + 1) >> 1) + (c >> 1)) & 1)) return fail(`Vertical same-color pair at col ${c + 1}, rows ${r + 1}-${r + 2} needs a horizontal cut.`, hC + vC);
            }
            const pieces = (hC + 1) * (vC + 1);
            if (toInt(sub.minPieces) !== 25 || pieces !== 25) return fail(`Your cuts produce ${pieces} pieces; minimum possible is 25 (4 horizontal + 4 vertical cuts).`, hC + vC);
            return ok(true, hC + vC, 'Exact 25-piece chessboard dissection verified!');
        }
        case 15: {
            if (toBool(sub.partA, true)) return fail('Part (a) fails at n = 1: test a 3x3 board with right trominoes!');
            if (toBool(sub.partB, true)) return fail('Part (b) fails: check if 5^(2n) is divisible by 3.');
            if (!toBool(sub.partC, false)) return fail('Part (c) IS possible: every 6^n x 6^n board partitions into 2x3 blocks!');
            if (toStr(sub.reasonB).toUpperCase() !== 'NOT_DIV_3') return fail('Select why 5^n x 5^n cannot be tiled by 3-square trominoes.');
            const tiles = toArr(sub.blockTiles);
            if (tiles.length !== 2) return fail('Tile the 2x3 building block with 2 right L-trominoes.');
            const cov = [[false,false,false],[false,false,false]];
            for (let t = 0; t < 2; t++) {
                const cells = toArr(tiles[t]);
                if (cells.length !== 3) return fail('Each tromino must cover exactly 3 cells.');
                let minR = 99, maxR = -1, minC = 99, maxC = -1;
                for (const cell of cells) {
                    const rc = toIntArr(cell);
                    if (rc.length !== 2 || rc[0] < 0 || rc[0] >= 2 || rc[1] < 0 || rc[1] >= 3) return fail('Tromino cell out of 2x3 bounds.');
                    if (cov[rc[0]][rc[1]]) return fail(`Trominoes overlap at (${rc[0]},${rc[1]}).`);
                    cov[rc[0]][rc[1]] = true;
                    minR = Math.min(minR, rc[0]); maxR = Math.max(maxR, rc[0]);
                    minC = Math.min(minC, rc[1]); maxC = Math.max(maxC, rc[1]);
                }
                if (maxR - minR !== 1 || maxC - minC !== 1) return fail(`Tromino #${t + 1} must be an L-shaped right tromino (2x2 bounding box).`);
            }
            return ok(true, 2, 'Tromino divisibility bounds and 2x3 L-block verified!');
        }
        case 16: {
            const rounds = toArr(sub.rounds);
            if (!rounds.length) return fail('Cook all 3 pancakes on both sides in the skillet.');
            const cooked = [[false,false],[false,false],[false,false]];
            let step = 0;
            for (const rObj of rounds) {
                step++;
                const slots = toArr(rObj);
                if (!slots.length || slots.length > 2) return fail(`Minute ${step}: skillet holds 1 or 2 pancakes.`, step);
                let prevId = -1;
                for (const slot of slots) {
                    const pid = toInt(slot && slot.id), side = toInt(slot && slot.side);
                    if (pid < 0 || pid > 2 || (side !== 0 && side !== 1)) return fail(`Minute ${step}: invalid pancake or side.`, step);
                    if (pid === prevId) return fail(`Minute ${step}: cannot fry the same pancake twice simultaneously.`, step);
                    prevId = pid;
                    cooked[pid][side] = true;
                }
            }
            for (let p = 0; p < 3; p++) if (!cooked[p][0] || !cooked[p][1]) return fail(`Pancake #${p + 1} is not cooked on both sides yet!`, step);
            if (step > 3) return fail(`Cooked in ${step} minutes—interleave them to finish in 3 minutes!`, step);
            if (toInt(sub.timeN1) !== 2) return fail('A single pancake (n = 1) has 2 sides and takes 2 minutes!', step);
            if (toStr(sub.formulaChoice).toUpperCase() !== 'N') return fail('Select the optimal frying time formula for any n > 1.', step);
            return ok(true, step, 'Optimal 3-minute skillet schedule and n > 1 rule verified!');
        }
        case 17: {
            if (toInt(sub.formula8N1) !== 8) return fail('Edge case n = 1 for 8-direction moves: the king cannot stay on its starting cell -> 8 squares!');
            if (toStr(sub.formula8Choice).toUpperCase() !== '(2N+1)^2') return fail('Check the 8-direction reachable square formula for n >= 2.');
            if (toStr(sub.formula4Choice).toUpperCase() !== '(N+1)^2') return fail('Check the 4-direction Manhattan parity diamond formula.');
            if (toInt(sub.test8N5) !== 121 || toInt(sub.test4N5) !== 36) return fail('Evaluate both formulas at n = 5: 11^2 = 121 and 6^2 = 36.');
            return ok(true, 1, 'King reach parity formulas and n = 1 edge case verified!');
        }
        case 18: {
            if (toBool(sub.possible, true)) return fail('Check the checkerboard color of opposite corners!');
            if (toInt(sub.movesNeeded) !== 63) return fail('Visiting 64 squares requires 63 orthogonal moves.');
            if (toStr(sub.reasonChoice).toUpperCase() !== 'SAME_COLOR_ODD_MOVES') return fail('Select the coloring parity contradiction.');
            return ok(true, 1, 'Parity proof verified: opposite corners share a color, impossible in 63 (odd) moves!');
        }
        case 19: {
            if (toInt(sub.pages) !== 562) return fail('1-digit: 9, 2-digit: 180, remaining 1389 digits / 3 = 463 three-digit pages.');
            return ok(true, 1, 'Exact page count verified: 562 pages!');
        }
        case 20: {
            const tri = data.triangle || [[5],[12,8],[9,7,11],[4,6,10,8],[8,15,3,7,14],[2,5,6,4,9,13]];
            const cols = toIntArr(sub.pathCols);
            if (cols.length !== tri.length) return fail(`Trace a complete ${tri.length}-row path from apex to base.`);
            if (cols[0] !== 0) return fail('Path must start at the apex (row 1, col 1).');
            let sum = tri[0][0];
            for (let r = 1; r < tri.length; r++) {
                if (cols[r] !== cols[r - 1] && cols[r] !== cols[r - 1] + 1) return fail(`Invalid jump at row ${r + 1}. Choose directly below-left or below-right.`);
                sum += tri[r][cols[r]];
            }
            const opt = (meta && meta.solutionTrace && meta.solutionTrace.maxSum) || 59;
            if (sum < opt) return fail(`Your path sums to ${sum}, but the DP maximum is ${opt}!`, tri.length - 1);
            return ok(true, tri.length - 1, `Optimal triangle DP sum achieved: ${sum}!`);
        }
        case 21: {
            const ops = toArr(sub.ops);
            let cnt = 1;
            for (const o of ops) {
                const op = toStr(o && o.op).toLowerCase();
                if (op === 'quarter') cnt += 3;
                else if (op === 'lborder') {
                    const k = toInt(o && o.k, 0);
                    if (k < 2 || k > 6) return fail('L-Border parameter k must be between 2 and 6.');
                    cnt += (2 * k - 1);
                } else return fail('Unknown dissection operation: ' + op);
            }
            if (cnt !== 9) return fail(`Your dissection currently produces ${cnt} squares, target is 9.`, ops.length);
            const imp = toIntArr(sub.impossible).sort((a, b) => a - b);
            if (imp.length !== 3 || imp[0] !== 2 || imp[1] !== 3 || imp[2] !== 5) return fail('Check which values n > 1 cannot cover all 4 right-angle corners cleanly.');
            return ok(true, ops.length, '9-square dissection and impossible set {2, 3, 5} verified!');
        }
        case 22: {
            const order = toIntArr(sub.order), teams = data.teams || ['Alpha','Bravo','Cobalt','Delta','Echo','Flare'], win = data.winMatrix || [];
            if (order.length !== 6 || new Set(order).size !== 6 || order.some((x) => x < 0 || x >= 6)) return fail('Arrange all 6 teams into a single chain, each appearing once.');
            for (let i = 0; i < 5; i++) {
                if (!win[order[i]] || !win[order[i]][order[i + 1]]) return fail(`${teams[order[i]]} did NOT beat ${teams[order[i + 1]]}! Fix that link.`);
            }
            if (!toBool(sub.alwaysPossible, false)) return fail('By decrease-by-one insertion, a valid chain ALWAYS exists for any no-tie tournament!');
            return ok(true, 1, 'Valid tournament Hamiltonian path constructed and existence rule confirmed!');
        }
        case 23: {
            const arr = (data.initialCheckers || ['W','R','W','W','R','W','R','R','W','R']).slice();
            const swaps = toArr(sub.swaps);
            for (let i = 0; i < swaps.length; i++) {
                const pair = toIntArr(swaps[i]);
                if (pair.length !== 2 || pair[0] < 0 || pair[0] >= arr.length || pair[1] < 0 || pair[1] >= arr.length || pair[0] === pair[1]) return fail(`Invalid swap at step ${i + 1}.`, i);
                const t = arr[pair[0]]; arr[pair[0]] = arr[pair[1]]; arr[pair[1]] = t;
            }
            for (let i = 0; i < 5; i++) if (arr[i] !== 'R') return fail('All Red checkers must precede all White checkers.', swaps.length);
            for (let i = 5; i < 10; i++) if (arr[i] !== 'W') return fail('All Red checkers must precede all White checkers.', swaps.length);
            if (swaps.length > 3) return fail(`Partitioned in ${swaps.length} swaps—reset and solve in the minimum 3 swaps!`, swaps.length);
            return ok(true, swaps.length, 'Optimal 3-swap Hoare two-pointer partition achieved!');
        }
        case 24: {
            if (toInt(sub.knightN2) !== 1 || toInt(sub.knightGt2) !== 2) return fail('Knight needs 1 color on 2x2 and 2 colors for n > 2.');
            if (toStr(sub.bishopChoice).toUpperCase() !== 'N') return fail('Bishop threatens a main diagonal of n squares -> minimum n colors.');
            if (toInt(sub.king) !== 4) return fail('King threatens every 2x2 block -> minimum 4 colors.');
            if (toStr(sub.rookChoice).toUpperCase() !== 'N') return fail('Rook needs n colors (Latin square).');
            const rb = toArr(sub.rookBoard);
            if (rb.length !== 4) return fail('Complete the 4x4 Rook Latin-Square coloring board using 4 colors.');
            const board = [];
            for (let r = 0; r < 4; r++) {
                const row = toIntArr(rb[r]);
                if (row.length !== 4 || new Set(row).size !== 4 || row.some((x) => x < 0 || x > 3)) return fail(`Rook conflict or missing color in row ${r + 1}.`);
                board.push(row);
            }
            for (let c = 0; c < 4; c++) {
                if (new Set([board[0][c], board[1][c], board[2][c], board[3][c]]).size !== 4) return fail(`Rook conflict in column ${c + 1}.`);
            }
            return ok(true, 16, 'All 4 piece formulas and 4x4 Latin square verified!');
        }
        case 25: {
            if (toStr(sub.tieRule).toUpperCase() !== 'DEATH_FIRST') return fail('If A died the same year B was born, death occurs BEFORE birth.');
            if (toInt(sub.maxAlive) !== 6 || toInt(sub.startYear) !== 1916 || toInt(sub.endYear) !== 1934) return fail('Sweep the open intervals carefully: count hits peak 6 from 1916 to 1934.');
            return ok(true, 1, 'Sweep-line peak verified: 6 scientists alive during (1916, 1934)!');
        }
        case 26: {
            if (toInt(sub.rank) !== 598) return fail('Total words = 720. Count words after TURING (U***** and TURN**) and subtract from 720.');
            return ok(true, 1, 'Exact lexicographic rank: TURING is #598 of 720!');
        }
        case 27: {
            let cyc = toIntArr(sub.cycle);
            if (cyc.length === 21 && cyc[0] === cyc[20]) cyc = cyc.slice(0, 20);
            if (cyc.length !== 20) return fail(`Visit all 20 cities (currently ${cyc.length}) and close the loop back to start.`, cyc.length);
            const adj = new Set((data.edges || []).map(([u, v]) => `${Math.min(u, v)}-${Math.max(u, v)}`));
            const seen = new Set();
            for (let i = 0; i < 20; i++) {
                const u = cyc[i], v = cyc[(i + 1) % 20];
                if (u < 0 || u >= 20 || seen.has(u)) return fail(`City ${u + 1} is invalid or visited more than once.`, cyc.length);
                seen.add(u);
                if (!adj.has(`${Math.min(u, v)}-${Math.max(u, v)}`)) return fail(`No edge connects city ${u + 1} to city ${v + 1}.`, cyc.length);
            }
            return ok(true, 20, 'Hamiltonian circuit complete across all 20 Icosian cities!');
        }
        case 28: {
            const checkTrace = (graph, path, label) => {
                const edges = graph.edges || [];
                if (path.length !== edges.length + 1) return `${label} must traverse all ${edges.length} edges (currently ${Math.max(0, path.length - 1)}).`;
                const edgeIdx = new Map();
                edges.forEach(([a, b], i) => edgeIdx.set(`${Math.min(a, b)}-${Math.max(a, b)}`, i));
                const used = new Array(edges.length).fill(false);
                for (let i = 0; i < path.length - 1; i++) {
                    const u = path[i], v = path[i + 1];
                    if (u < 0 || u >= graph.vertexCount || v < 0 || v >= graph.vertexCount) return `${label}: vertex out of range.`;
                    const idx = edgeIdx.get(`${Math.min(u, v)}-${Math.max(u, v)}`);
                    if (idx === undefined) return `${label}: no edge between vertices ${u + 1} and ${v + 1}.`;
                    if (used[idx]) return `${label}: edge ${u + 1}-${v + 1} traced more than once.`;
                    used[idx] = true;
                }
                return null;
            };
            const pA = toIntArr(sub.pathA), pB = toIntArr(sub.pathB);
            const errA = checkTrace(data.graphA || {}, pA, 'Figure (a)');
            if (errA) return fail(errA);
            const errB = checkTrace(data.graphB || {}, pB, 'Figure (b)');
            if (errB) return fail(errB);
            if (toBool(sub.cPossible, true)) return fail('Figure (c) has more than 2 odd-degree vertices—it cannot be traced in one stroke!');
            if (toInt(sub.cOddCount) !== 4) return fail('Count every vertex in Figure (c) with an odd number of incident edges (there are 4 along the mast).');
            return ok(true, pA.length + pB.length - 2, 'Both Euler traces completed (20 & 21 edges) and Figure (c) proven untraceable!');
        }
        case 29: {
            if (toInt(sub.magicSum) !== 15 || toInt(sub.centerValue) !== 5) return fail('Magic sum must be 15 and the center digit must be 5.');
            const raw = toArr(sub.squares);
            if (raw.length !== 8) return fail(`Store all 8 distinct 3x3 magic squares in the vault (currently ${raw.length}/8).`);
            const seenSig = new Set();
            for (let i = 0; i < 8; i++) {
                const sq = toIntArr(raw[i]);
                const valid = sq.length === 9 && new Set(sq).size === 9 && sq.every((v) => v >= 1 && v <= 9)
                    && [0,1,2].every((r) => sq[r*3]+sq[r*3+1]+sq[r*3+2] === 15)
                    && [0,1,2].every((c) => sq[c]+sq[c+3]+sq[c+6] === 15)
                    && sq[0]+sq[4]+sq[8] === 15 && sq[2]+sq[4]+sq[6] === 15;
                if (!valid) return fail(`Square #${i + 1} is not a valid 3x3 magic square of digits 1..9.`);
                const sig = sq.join('');
                if (seenSig.has(sig)) return fail(`Duplicate magic square detected at slot #${i + 1}.`);
                seenSig.add(sig);
            }
            return ok(true, 8, 'All 8 D4-symmetric order-3 magic squares forged!');
        }
        case 30: {
            const cuts = toArr(sub.cuts);
            if (!cuts.length) return fail('Perform simultaneous cuts to reduce the 100-unit stick into 100 unit pieces.');
            const sticks = new Map([[100, 1]]);
            let step = 0;
            for (const round of cuts) {
                step++;
                const entries = toArr(round);
                if (!entries.length) return fail(`Cut #${step} did not slice any stick.`, step);
                const toSub = new Map(), toAdd = new Map();
                for (const e of entries) {
                    const len = toInt(e && e.len, 0), qty = toInt(e && e.qty, 0), leftLen = toInt(e && e.leftLen, 0);
                    if (len <= 1 || qty <= 0 || leftLen < 1 || leftLen >= len) return fail(`Invalid cut parameter at step ${step}.`, step);
                    const prev = toSub.get(len) || 0;
                    if (prev + qty > (sticks.get(len) || 0)) return fail(`Step ${step}: not enough sticks of length ${len}.`, step);
                    toSub.set(len, prev + qty);
                    toAdd.set(leftLen, (toAdd.get(leftLen) || 0) + qty);
                    toAdd.set(len - leftLen, (toAdd.get(len - leftLen) || 0) + qty);
                }
                for (const [len, q] of toSub.entries()) {
                    const rem = (sticks.get(len) || 0) - q;
                    if (rem <= 0) sticks.delete(len); else sticks.set(len, rem);
                }
                for (const [len, q] of toAdd.entries()) sticks.set(len, (sticks.get(len) || 0) + q);
            }
            if (sticks.size !== 1 || sticks.get(1) !== 100) return fail(`All pieces must reach length 1 (currently ${sticks.get(1) || 0} unit pieces).`, step);
            if (step > 7) return fail(`Cut into 100 pieces in ${step} cuts—halve simultaneously to finish in 7 cuts!`, step);
            if (toStr(sub.formulaChoice).toUpperCase() !== 'CEIL_LOG2_N') return fail('Select the general simultaneous-cutting formula for length n.', step);
            return ok(true, step, 'Optimal 7-cut simultaneous binary halving achieved!');
        }
        default:
            return fail('Unknown puzzle #' + id);
    }
}

function getSolution(id) {
    const meta = getMeta(id);
    if (!meta) return null;
    return Object.assign({}, meta.solutionTrace || {}, {
        puzzleId: meta.id,
        title: meta.title,
        strategy: meta.strategy,
        complexity: meta.complexity,
        explanation: meta.solutionExplanation
    });
}

module.exports = {
    getMeta,
    getAllMetas,
    toSummary,
    toDetail,
    startActionState,
    sanitizeActionState,
    handleAction,
    validate,
    getSolution
};
