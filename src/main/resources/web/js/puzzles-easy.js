/**
 * AlgoVerse Interactive Renderers — Easy Puzzles #1 to #10 (Levitin pp. 32–34).
 */
(function (global) {
    'use strict';

    const P = global.AlgoPuzzles;

    // #1 Wolf, Goat, and Cabbage
    P.register(1, function (ctx) {
        const ui = P.renderHeader(ctx.mount, ctx.puzzle);
        let state = ctx.savedState && Array.isArray(ctx.savedState.moves)
            ? JSON.parse(JSON.stringify(ctx.savedState))
            : { left: ['WOLF', 'GOAT', 'CABBAGE'], right: [], boatRight: false, moves: [], selected: 'NONE' };

        const ICONS = { WOLF: '🐺 Wolf', GOAT: '🐐 Goat', CABBAGE: '🥬 Cabbage', NONE: '🚣 Row Alone' };

        function isSafe(bank, hasFarmer) {
            if (hasFarmer) return true;
            if (bank.includes('WOLF') && bank.includes('GOAT')) return false;
            if (bank.includes('GOAT') && bank.includes('CABBAGE')) return false;
            return true;
        }

        function render() {
            const boatBank = state.boatRight ? state.right : state.left;
            if (state.selected !== 'NONE' && !boatBank.includes(state.selected)) {
                state.selected = 'NONE';
            }
            const leftDanger = !isSafe(state.left, !state.boatRight);
            const rightDanger = !isSafe(state.right, state.boatRight);

            ui.body.innerHTML = `
                <div class="river-scene">
                    <div class="bank-box" style="${leftDanger ? 'border-color:var(--danger);' : ''}">
                        <strong>West Bank ${!state.boatRight ? '🧑‍🌾 [Boat]' : ''}</strong>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px;">
                            ${state.left.map(x => `<button type="button" class="token-btn ${!state.boatRight && state.selected === x ? 'selected' : ''}" data-pick="${x}" ${state.boatRight ? 'disabled' : ''}>${ICONS[x]}</button>`).join('') || '<span class="subtitle">Empty</span>'}
                        </div>
                        ${leftDanger ? '<small style="color:var(--danger);">Danger unattended!</small>' : ''}
                    </div>
                    <div class="river-channel">
                        <span class="mono" style="font-size:0.78rem;">Boat: ${state.boatRight ? 'East ->' : '<- West'}</span>
                        <button type="button" class="token-btn ${state.selected === 'NONE' ? 'selected' : ''}" data-pick="NONE">${ICONS.NONE}</button>
                        <button type="button" class="btn btn-primary btn-sm" id="p1-row-btn">Cross River &harr;</button>
                        <button type="button" class="btn btn-sm" id="p1-undo-btn" ${state.moves.length === 0 ? 'disabled' : ''}>Undo</button>
                    </div>
                    <div class="bank-box" style="${rightDanger ? 'border-color:var(--danger);' : ''}">
                        <strong>East Bank ${state.boatRight ? '🧑‍🌾 [Boat]' : ''}</strong>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px;">
                            ${state.right.map(x => `<button type="button" class="token-btn ${state.boatRight && state.selected === x ? 'selected' : ''}" data-pick="${x}" ${!state.boatRight ? 'disabled' : ''}>${ICONS[x]}</button>`).join('') || '<span class="subtitle">Empty</span>'}
                        </div>
                        ${rightDanger ? '<small style="color:var(--danger);">Danger unattended!</small>' : ''}
                    </div>
                </div>
                <div style="margin-top:10px;font-size:0.82rem;" class="mono">
                    Crossings (${state.moves.length}): ${state.moves.length ? state.moves.join(' -> ') : 'None yet'}
                </div>
            `;

            ui.body.querySelectorAll('[data-pick]').forEach(b => {
                b.onclick = () => {
                    state.selected = b.getAttribute('data-pick');
                    render();
                };
            });
            ui.body.querySelector('#p1-row-btn').onclick = () => {
                const cargo = state.selected || 'NONE';
                if (cargo !== 'NONE') {
                    const src = state.boatRight ? state.right : state.left;
                    const dst = state.boatRight ? state.left : state.right;
                    const idx = src.indexOf(cargo);
                    if (idx === -1) return;
                    src.splice(idx, 1);
                    dst.push(cargo);
                }
                state.boatRight = !state.boatRight;
                state.moves.push(cargo);
                state.selected = 'NONE';
                if (ctx.onChange) ctx.onChange(state.moves.length);
                render();
            };
            ui.body.querySelector('#p1-undo-btn').onclick = () => {
                if (!state.moves.length) return;
                const last = state.moves.pop();
                state.boatRight = !state.boatRight;
                if (last !== 'NONE') {
                    const curSide = state.boatRight ? state.right : state.left;
                    const otherSide = state.boatRight ? state.left : state.right;
                    const idx = otherSide.indexOf(last);
                    if (idx !== -1) otherSide.splice(idx, 1);
                    curSide.push(last);
                }
                if (ctx.onChange) ctx.onChange(state.moves.length);
                render();
            };
        }

        render();
        P.attachSubmitBar(ui, ctx, () => ({ moves: state.moves }), () => {
            state = { left: ['WOLF', 'GOAT', 'CABBAGE'], right: [], boatRight: false, moves: [], selected: 'NONE' };
            render();
        });
        return {
            getState: () => state,
            setState: (s) => { if (s) { state = s; render(); } },
            getMoves: () => state.moves.length
        };
    });

    // #2 Glove Selection (Adversarial Action)
    P.register(2, function (ctx) {
        const ui = P.renderHeader(ctx.mount, ctx.puzzle);
        let act = ctx.actionState || {};
        let answers = ctx.savedState || { partA: '', partB: '' };

        function render() {
            const drawn = act.drawn || [];
            ui.body.innerHTML = `
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:12px;">
                    <div class="stat-tile" style="text-align:left;">
                        <strong>Adversarial Dark Drawer Sandbox</strong>
                        <p class="subtitle" style="margin:6px 0;">Test worst-case draws against the adversary:</p>
                        <div class="mono" style="font-size:0.8rem;">
                            Left remaining: Black ${act.remBlackL ?? 5} · Brown ${act.remBrownL ?? 3} · Gray ${act.remGrayL ?? 2}<br>
                            Right remaining: Black ${act.remBlackR ?? 5} · Brown ${act.remBrownR ?? 3} · Gray ${act.remGrayR ?? 2}
                        </div>
                        <div style="display:flex;gap:8px;margin-top:10px;">
                            <button type="button" class="btn btn-primary btn-sm" id="p2-draw-btn">Draw Worst-Case Glove</button>
                            <button type="button" class="btn btn-sm" id="p2-reset-drawer">Empty Bag</button>
                        </div>
                        <div class="mono" style="margin-top:8px;font-size:0.78rem;max-height:74px;overflow:auto;">
                            Drawn (${drawn.length}): ${drawn.join(', ') || 'None'}
                        </div>
                    </div>
                    <div class="form-stack">
                        <div class="form-row">
                            <label>(a) Minimum gloves to guarantee at least ONE matching pair:</label>
                            <input type="number" id="p2-a" class="input" min="1" max="20" value="${P.esc(answers.partA)}" placeholder="Worst-case bound (a)">
                        </div>
                        <div class="form-row">
                            <label>(b) Minimum gloves to guarantee a matching pair of EACH color:</label>
                            <input type="number" id="p2-b" class="input" min="1" max="20" value="${P.esc(answers.partB)}" placeholder="Worst-case bound (b)">
                        </div>
                    </div>
                </div>
            `;
            ui.body.querySelector('#p2-a').oninput = (e) => { answers.partA = e.target.value; };
            ui.body.querySelector('#p2-b').oninput = (e) => { answers.partB = e.target.value; };
            ui.body.querySelector('#p2-draw-btn').onclick = async () => {
                try {
                    act = await ctx.onAction({ action: 'draw' });
                    if (ctx.onChange) ctx.onChange((act.drawn || []).length);
                    render();
                } catch (e) { P.setFeedback(ui, e.message, true); }
            };
            ui.body.querySelector('#p2-reset-drawer').onclick = async () => {
                act = await ctx.onAction({ action: 'reset' });
                render();
            };
        }
        render();
        P.attachSubmitBar(ui, ctx, () => ({
            partA: parseInt(answers.partA, 10),
            partB: parseInt(answers.partB, 10)
        }), async () => {
            act = await ctx.onAction({ action: 'reset' });
            answers = { partA: '', partB: '' };
            render();
        });
        return { getState: () => answers, setState: (s) => { if (s) { answers = s; render(); } }, getMoves: () => (act.drawn || []).length };
    });

    // #3 Rectangle Dissection
    P.register(3, function (ctx) {
        const ui = P.renderHeader(ctx.mount, ctx.puzzle);
        let state = ctx.savedState && Array.isArray(ctx.savedState.ops)
            ? JSON.parse(JSON.stringify(ctx.savedState))
            : { ops: [], allValuesChoice: '', methodChoice: '' };

        function tally() {
            let rects = 1, tris = 0;
            for (const op of state.ops) {
                if (op === 'diag') { rects--; tris += 2; }
                else if (op === 'hsplit') { rects++; }
                else if (op === 'alt') { tris++; }
            }
            return { rects, tris };
        }

        function render() {
            const { rects, tris } = tally();
            ui.body.innerHTML = `
                <div style="display:flex;gap:12px;flex-wrap:wrap;align-items:center;">
                    <div class="stat-tile"><div class="val">${rects}</div><div class="lbl">Rectangles (Target: 0)</div></div>
                    <div class="stat-tile"><div class="val">${tris}</div><div class="lbl">Right Triangles (Target: 7)</div></div>
                    <div class="stat-tile"><div class="val">${state.ops.length}</div><div class="lbl">Operations</div></div>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;margin:12px 0;">
                    <button type="button" class="btn btn-sm" id="p3-diag" ${rects < 1 ? 'disabled' : ''}>Diagonal Cut (-1 Rect, +2 Tris)</button>
                    <button type="button" class="btn btn-sm" id="p3-hsplit" ${rects < 1 ? 'disabled' : ''}>Split Rectangle (+1 Rect)</button>
                    <button type="button" class="btn btn-sm" id="p3-alt" ${tris < 1 ? 'disabled' : ''}>Altitude Cut (+1 Tri)</button>
                    <button type="button" class="btn btn-sm" id="p3-undo" ${!state.ops.length ? 'disabled' : ''}>Undo</button>
                </div>
                <div class="mono" style="font-size:0.8rem;margin-bottom:10px;">Cut Sequence: ${state.ops.join(' -> ') || 'None'}</div>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:10px;">
                    <div class="form-row">
                        <label>For which integer values n &gt; 1 is dissection into n right triangles possible?</label>
                        <select id="p3-vals">
                            <option value="">-- Choose --</option>
                            <option value="EVEN_ONLY" ${state.allValuesChoice === 'EVEN_ONLY' ? 'selected' : ''}>Even n &gt; 1 only</option>
                            <option value="ALL_GT_1" ${state.allValuesChoice === 'ALL_GT_1' ? 'selected' : ''}>All integers n &gt; 1</option>
                            <option value="POWERS_OF_2" ${state.allValuesChoice === 'POWERS_OF_2' ? 'selected' : ''}>Powers of 2 only</option>
                        </select>
                    </div>
                    <div class="form-row">
                        <label>Key cut splitting any right triangle into 2 smaller right triangles:</label>
                        <select id="p3-method">
                            <option value="">-- Choose --</option>
                            <option value="MEDIAN" ${state.methodChoice === 'MEDIAN' ? 'selected' : ''}>Median from acute angle</option>
                            <option value="ALTITUDE" ${state.methodChoice === 'ALTITUDE' ? 'selected' : ''}>Altitude to hypotenuse from right angle</option>
                            <option value="BISECTOR" ${state.methodChoice === 'BISECTOR' ? 'selected' : ''}>Perpendicular bisector of leg</option>
                        </select>
                    </div>
                </div>
            `;
            const push = (op) => { state.ops.push(op); if (ctx.onChange) ctx.onChange(state.ops.length); render(); };
            ui.body.querySelector('#p3-diag').onclick = () => push('diag');
            ui.body.querySelector('#p3-hsplit').onclick = () => push('hsplit');
            ui.body.querySelector('#p3-alt').onclick = () => push('alt');
            ui.body.querySelector('#p3-undo').onclick = () => { state.ops.pop(); render(); };
            ui.body.querySelector('#p3-vals').onchange = (e) => { state.allValuesChoice = e.target.value; };
            ui.body.querySelector('#p3-method').onchange = (e) => { state.methodChoice = e.target.value; };
        }
        render();
        P.attachSubmitBar(ui, ctx, () => state, () => {
            state = { ops: [], allValuesChoice: '', methodChoice: '' };
            render();
        });
        return { getState: () => state, setState: (s) => { if (s) { state = s; render(); } }, getMoves: () => state.ops.length };
    });

    // #4 Ferrying Soldiers
    P.register(4, function (ctx) {
        const ui = P.renderHeader(ctx.mount, ctx.puzzle);
        let state = ctx.savedState && Array.isArray(ctx.savedState.sampleMoves)
            ? JSON.parse(JSON.stringify(ctx.savedState))
            : { sampleMoves: [], totalTrips: '', formulaChoice: '' };

        function sim() {
            let sL = 25, bL = 2, sR = 0, bR = 0, boatR = false;
            for (const mv of state.sampleMoves) {
                if (mv === 'BB') { if (!boatR) { bL -= 2; bR += 2; } else { bR -= 2; bL += 2; } }
                else if (mv === 'B') { if (!boatR) { bL--; bR++; } else { bR--; bL++; } }
                else if (mv === 'S') { if (!boatR) { sL--; sR++; } else { sR--; sL++; } }
                boatR = !boatR;
            }
            return { sL, bL, sR, bR, boatR };
        }

        function render() {
            const st = sim();
            const canBB = st.boatR ? st.bR >= 2 : st.bL >= 2;
            const canB = st.boatR ? st.bR >= 1 : st.bL >= 1;
            const canS = st.boatR ? st.sR >= 1 : st.sL >= 1;
            ui.body.innerHTML = `
                <div class="river-scene">
                    <div class="bank-box">
                        <strong>Left Bank ${!st.boatR ? '⛵ [Boat]' : ''}</strong>
                        <div class="mono" style="margin-top:6px;">🪖 Soldiers: ${st.sL} · 🧒 Boys: ${st.bL}</div>
                    </div>
                    <div class="river-channel">
                        <span class="mono" style="font-size:0.78rem;">Crossings: ${state.sampleMoves.length}</span>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;justify-content:center;">
                            <button type="button" class="btn btn-sm" id="p4-bb" ${!canBB ? 'disabled' : ''}>2 Boys (BB)</button>
                            <button type="button" class="btn btn-sm" id="p4-b" ${!canB ? 'disabled' : ''}>1 Boy (B)</button>
                            <button type="button" class="btn btn-sm" id="p4-s" ${!canS ? 'disabled' : ''}>1 Soldier (S)</button>
                            <button type="button" class="btn btn-sm" id="p4-undo" ${!state.sampleMoves.length ? 'disabled' : ''}>Undo</button>
                        </div>
                    </div>
                    <div class="bank-box">
                        <strong>Right Bank ${st.boatR ? '⛵ [Boat]' : ''}</strong>
                        <div class="mono" style="margin-top:6px;">🪖 Soldiers: ${st.sR} · 🧒 Boys: ${st.bR}</div>
                    </div>
                </div>
                <div class="mono" style="font-size:0.8rem;margin:8px 0;">Cycle Moves: ${state.sampleMoves.join(' -> ') || 'Complete a 4-trip cycle moving 1 soldier across & returning both boys + boat.'}</div>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:10px;">
                    <div class="form-row">
                        <label>Total boat crossings to ferry all 25 soldiers across:</label>
                        <input type="number" id="p4-total" class="input" value="${P.esc(state.totalTrips)}" placeholder="e.g. 100">
                    </div>
                    <div class="form-row">
                        <label>General formula for n soldiers:</label>
                        <select id="p4-formula">
                            <option value="">-- Choose --</option>
                            <option value="2N+1" ${state.formulaChoice === '2N+1' ? 'selected' : ''}>2n + 1 crossings</option>
                            <option value="3N" ${state.formulaChoice === '3N' ? 'selected' : ''}>3n crossings</option>
                            <option value="4N" ${state.formulaChoice === '4N' ? 'selected' : ''}>4n crossings</option>
                            <option value="4N-1" ${state.formulaChoice === '4N-1' ? 'selected' : ''}>4n - 1 crossings</option>
                        </select>
                    </div>
                </div>
            `;
            const push = (m) => { state.sampleMoves.push(m); if (ctx.onChange) ctx.onChange(state.sampleMoves.length); render(); };
            ui.body.querySelector('#p4-bb').onclick = () => push('BB');
            ui.body.querySelector('#p4-b').onclick = () => push('B');
            ui.body.querySelector('#p4-s').onclick = () => push('S');
            ui.body.querySelector('#p4-undo').onclick = () => { state.sampleMoves.pop(); render(); };
            ui.body.querySelector('#p4-total').oninput = (e) => { state.totalTrips = e.target.value; };
            ui.body.querySelector('#p4-formula').onchange = (e) => { state.formulaChoice = e.target.value; };
        }
        render();
        P.attachSubmitBar(ui, ctx, () => ({
            sampleMoves: state.sampleMoves,
            totalTrips: parseInt(state.totalTrips, 10),
            formulaChoice: state.formulaChoice
        }), () => { state = { sampleMoves: [], totalTrips: '', formulaChoice: '' }; render(); });
        return { getState: () => state, setState: (s) => { if (s) { state = s; render(); } }, getMoves: () => state.sampleMoves.length };
    });

    // #5 Row-Column Exchanges
    P.register(5, function (ctx) {
        const ui = P.renderHeader(ctx.mount, ctx.puzzle);
        const initT = (ctx.data && ctx.data.initialTable) || [[1,2,3,4],[5,6,7,8],[9,10,11,12],[13,14,15,16]];
        const targT = (ctx.data && ctx.data.targetTable) || [[12,10,11,9],[16,14,5,13],[8,6,7,15],[4,2,3,1]];
        let state = ctx.savedState && ctx.savedState.sandbox
            ? JSON.parse(JSON.stringify(ctx.savedState))
            : { sandbox: initT.map(r => r.slice()), possible: 'false', picked: [] };

        function render() {
            const tableHtml = (tbl, interactive) => tbl.map((row, r) => row.map((v, c) => {
                const sel = !interactive && state.picked.includes(v);
                return `<div class="board-cell light ${sel ? 'active' : ''}" ${!interactive ? `data-val="${v}" style="cursor:pointer;"` : ''}>${v}</div>`;
            }).join('')).join('');

            ui.body.innerHTML = `
                <div style="display:flex;gap:18px;flex-wrap:wrap;justify-content:center;">
                    <div>
                        <strong style="display:block;margin-bottom:6px;">Sandbox (Swap rows/cols on Initial)</strong>
                        <div class="board-grid" style="grid-template-columns:repeat(4,48px);">${tableHtml(state.sandbox, true)}</div>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px;">
                            <button type="button" class="btn btn-sm" id="p5-r01">Swap R1&harr;R2</button>
                            <button type="button" class="btn btn-sm" id="p5-r23">Swap R3&harr;R4</button>
                            <button type="button" class="btn btn-sm" id="p5-c02">Swap C1&harr;C3</button>
                        </div>
                    </div>
                    <div>
                        <strong style="display:block;margin-bottom:6px;">Target Table (Click the 2 invariant-breaking numbers)</strong>
                        <div class="board-grid" style="grid-template-columns:repeat(4,48px);">${tableHtml(targT, false)}</div>
                        <div class="mono" style="margin-top:6px;font-size:0.8rem;">Selected Pair: [${state.picked.join(', ')}]</div>
                    </div>
                </div>
                <div class="form-row" style="margin-top:12px;max-width:340px;">
                    <label>Is transforming Initial to Target possible using only row/col swaps?</label>
                    <select id="p5-poss">
                        <option value="false" ${state.possible === 'false' ? 'selected' : ''}>No — Impossible (breaks invariant)</option>
                        <option value="true" ${state.possible === 'true' ? 'selected' : ''}>Yes — Possible</option>
                    </select>
                </div>
            `;
            ui.body.querySelector('#p5-r01').onclick = () => { const t = state.sandbox[0]; state.sandbox[0] = state.sandbox[1]; state.sandbox[1] = t; render(); };
            ui.body.querySelector('#p5-r23').onclick = () => { const t = state.sandbox[2]; state.sandbox[2] = state.sandbox[3]; state.sandbox[3] = t; render(); };
            ui.body.querySelector('#p5-c02').onclick = () => { state.sandbox.forEach(r => { const t = r[0]; r[0] = r[2]; r[2] = t; }); render(); };
            ui.body.querySelectorAll('[data-val]').forEach(cell => {
                cell.onclick = () => {
                    const v = parseInt(cell.getAttribute('data-val'), 10);
                    const idx = state.picked.indexOf(v);
                    if (idx >= 0) state.picked.splice(idx, 1);
                    else {
                        if (state.picked.length >= 2) state.picked.shift();
                        state.picked.push(v);
                    }
                    render();
                };
            });
            ui.body.querySelector('#p5-poss').onchange = (e) => { state.possible = e.target.value; };
        }
        render();
        P.attachSubmitBar(ui, ctx, () => ({
            possible: state.possible === 'true',
            swappedPair: state.picked
        }), () => {
            state = { sandbox: initT.map(r => r.slice()), possible: 'false', picked: [] };
            render();
        });
        return { getState: () => state, setState: (s) => { if (s) { state = s; render(); } }, getMoves: () => state.picked.length };
    });

    // #6 Counting on Fingers
    P.register(6, function (ctx) {
        const ui = P.renderHeader(ctx.mount, ctx.puzzle);
        let state = ctx.savedState || { count: 1, period: '', finger: '' };
        const seq = ['THUMB', 'INDEX', 'MIDDLE', 'RING', 'PINKY', 'RING', 'MIDDLE', 'INDEX'];

        function render() {
            const activeFinger = seq[(state.count - 1) % 8];
            const fingers = [
                { id: 'THUMB', label: '1 · Thumb' },
                { id: 'INDEX', label: '2,8 · Index' },
                { id: 'MIDDLE', label: '3,7 · Middle' },
                { id: 'RING', label: '4,6 · Ring' },
                { id: 'PINKY', label: '5 · Pinky' }
            ];
            ui.body.innerHTML = `
                <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:center;margin:10px 0;">
                    ${fingers.map(f => `<div class="token-btn ${activeFinger === f.id ? 'selected' : ''}" style="min-width:105px;text-align:center;">
                        <div>${f.label}</div>
                        ${activeFinger === f.id ? `<div class="mono" style="font-weight:800;margin-top:4px;">Count = ${state.count}</div>` : ''}
                    </div>`).join('')}
                </div>
                <div style="display:flex;gap:8px;justify-content:center;margin-bottom:12px;">
                    <button type="button" class="btn btn-sm" id="p6-next">+1 Count</button>
                    <button type="button" class="btn btn-sm" id="p6-skip8">+8 (1 Cycle)</button>
                </div>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:10px;">
                    <div class="form-row">
                        <label>Cycle repeat period:</label>
                        <input type="number" id="p6-period" class="input" value="${P.esc(state.period)}" placeholder="e.g. 8">
                    </div>
                    <div class="form-row">
                        <label>Finger at count 1000:</label>
                        <select id="p6-finger">
                            <option value="">-- Choose Finger --</option>
                            <option value="THUMB" ${state.finger === 'THUMB' ? 'selected' : ''}>Thumb</option>
                            <option value="INDEX" ${state.finger === 'INDEX' ? 'selected' : ''}>Index</option>
                            <option value="MIDDLE" ${state.finger === 'MIDDLE' ? 'selected' : ''}>Middle</option>
                            <option value="RING" ${state.finger === 'RING' ? 'selected' : ''}>Ring</option>
                            <option value="PINKY" ${state.finger === 'PINKY' ? 'selected' : ''}>Pinky</option>
                        </select>
                    </div>
                </div>
            `;
            ui.body.querySelector('#p6-next').onclick = () => { state.count++; render(); };
            ui.body.querySelector('#p6-skip8').onclick = () => { state.count += 8; render(); };
            ui.body.querySelector('#p6-period').oninput = (e) => { state.period = e.target.value; };
            ui.body.querySelector('#p6-finger').onchange = (e) => { state.finger = e.target.value; };
        }
        render();
        P.attachSubmitBar(ui, ctx, () => ({
            period: parseInt(state.period, 10),
            finger: state.finger
        }), () => { state = { count: 1, period: '', finger: '' }; render(); });
        return { getState: () => state, setState: (s) => { if (s) { state = s; render(); } }, getMoves: () => state.count };
    });

    // #7 Bridge Crossing at Night
    P.register(7, function (ctx) {
        const ui = P.renderHeader(ctx.mount, ctx.puzzle);
        const times = (ctx.data && ctx.data.personTimes) || [1, 2, 5, 10];
        let state = ctx.savedState && Array.isArray(ctx.savedState.trips)
            ? JSON.parse(JSON.stringify(ctx.savedState))
            : { left: [0, 1, 2, 3], right: [], torchRight: false, trips: [], picked: [] };

        function totalMinutes() {
            return state.trips.reduce((acc, grp) => acc + Math.max(...grp.map(i => times[i])), 0);
        }

        function render() {
            const mins = totalMinutes();
            const src = state.torchRight ? state.right : state.left;
            state.picked = state.picked.filter(i => src.includes(i));
            ui.body.innerHTML = `
                <div class="river-scene">
                    <div class="bank-box">
                        <strong>Start Side ${!state.torchRight ? '🔦 [Flashlight]' : ''}</strong>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px;">
                            ${state.left.map(i => `<button type="button" class="token-btn ${!state.torchRight && state.picked.includes(i) ? 'selected' : ''}" data-p="${i}" ${state.torchRight ? 'disabled' : ''}>P${i + 1} (${times[i]}m)</button>`).join('') || '<span class="subtitle">All crossed!</span>'}
                        </div>
                    </div>
                    <div class="river-channel">
                        <div class="mono" style="font-weight:700;color:${mins > 17 ? 'var(--danger)' : 'var(--accent)'};">${mins} / 17 min</div>
                        <button type="button" class="btn btn-primary btn-sm" id="p7-cross" ${!state.picked.length ? 'disabled' : ''}>Cross Bridge (${state.picked.length}/2)</button>
                        <button type="button" class="btn btn-sm" id="p7-undo" ${!state.trips.length ? 'disabled' : ''}>Undo</button>
                    </div>
                    <div class="bank-box">
                        <strong>Far Side ${state.torchRight ? '🔦 [Flashlight]' : ''}</strong>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px;">
                            ${state.right.map(i => `<button type="button" class="token-btn ${state.torchRight && state.picked.includes(i) ? 'selected' : ''}" data-p="${i}" ${!state.torchRight ? 'disabled' : ''}>P${i + 1} (${times[i]}m)</button>`).join('') || '<span class="subtitle">None yet</span>'}
                        </div>
                    </div>
                </div>
                <div class="mono" style="font-size:0.8rem;margin-top:8px;">
                    Trips: ${state.trips.map(t => '[' + t.map(i => times[i] + 'm').join('+') + ']').join(' -> ') || 'Select 1 or 2 travelers on the flashlight side.'}
                </div>
            `;
            ui.body.querySelectorAll('[data-p]').forEach(b => {
                b.onclick = () => {
                    const idx = parseInt(b.getAttribute('data-p'), 10);
                    const pos = state.picked.indexOf(idx);
                    if (pos >= 0) state.picked.splice(pos, 1);
                    else if (state.picked.length < 2) state.picked.push(idx);
                    render();
                };
            });
            ui.body.querySelector('#p7-cross').onclick = () => {
                if (!state.picked.length) return;
                const grp = state.picked.slice().sort((a, b) => a - b);
                const from = state.torchRight ? state.right : state.left;
                const to = state.torchRight ? state.left : state.right;
                grp.forEach(x => { from.splice(from.indexOf(x), 1); to.push(x); });
                to.sort((a, b) => a - b);
                state.torchRight = !state.torchRight;
                state.trips.push(grp);
                state.picked = [];
                if (ctx.onChange) ctx.onChange(state.trips.length);
                render();
            };
            ui.body.querySelector('#p7-undo').onclick = () => {
                if (!state.trips.length) return;
                const grp = state.trips.pop();
                const cur = state.torchRight ? state.right : state.left;
                const prev = state.torchRight ? state.left : state.right;
                grp.forEach(x => { cur.splice(cur.indexOf(x), 1); prev.push(x); });
                prev.sort((a, b) => a - b);
                state.torchRight = !state.torchRight;
                render();
            };
        }
        render();
        P.attachSubmitBar(ui, ctx, () => ({ trips: state.trips }), () => {
            state = { left: [0, 1, 2, 3], right: [], torchRight: false, trips: [], picked: [] };
            render();
        });
        return { getState: () => state, setState: (s) => { if (s) { state = s; render(); } }, getMoves: () => state.trips.length };
    });

    // #8 Jigsaw Puzzle Assembly (8-shard DSU sandbox)
    P.register(8, function (ctx) {
        const ui = P.renderHeader(ctx.mount, ctx.puzzle);
        let state = ctx.savedState && Array.isArray(ctx.savedState.sandboxMerges)
            ? JSON.parse(JSON.stringify(ctx.savedState))
            : { sandboxMerges: [], selectedShard: null, answer: '', invariantChoice: '' };

        function computeComponents() {
            const p = [0, 1, 2, 3, 4, 5, 6, 7];
            const find = x => p[x] === x ? x : (p[x] = find(p[x]));
            state.sandboxMerges.forEach(([a, b]) => {
                const ra = find(a), rb = find(b);
                if (ra !== rb) p[rb] = ra;
            });
            const roots = p.map(find);
            const count = new Set(roots).size;
            return { roots, count };
        }

        function render() {
            const { roots, count } = computeComponents();
            ui.body.innerHTML = `
                <div style="margin-bottom:10px;">
                    <strong>8-Shard Union-Find Sandbox</strong> — Merge all 8 shards into 1 unified section (Remaining: <span class="mono">${count}</span>)
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:12px;">
                    ${roots.map((r, i) => `<button type="button" class="token-btn ${state.selectedShard === i ? 'selected' : ''}" data-s="${i}">Shard ${i + 1} (G${r + 1})</button>`).join('')}
                </div>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:10px;">
                    <div class="form-row">
                        <label>Exact number of moves for a 500-piece jigsaw puzzle:</label>
                        <input type="number" id="p8-ans" class="input" value="${P.esc(state.answer)}" placeholder="e.g. 499">
                    </div>
                    <div class="form-row">
                        <label>How does each valid merge change the number of connected sections k?</label>
                        <select id="p8-inv">
                            <option value="">-- Choose Invariant --</option>
                            <option value="MINUS_ONE" ${state.invariantChoice === 'MINUS_ONE' ? 'selected' : ''}>Decreases k by exactly 1 (k -> k - 1)</option>
                            <option value="MINUS_TWO" ${state.invariantChoice === 'MINUS_TWO' ? 'selected' : ''}>Decreases k by 2</option>
                            <option value="HALVES" ${state.invariantChoice === 'HALVES' ? 'selected' : ''}>Halves k each step</option>
                        </select>
                    </div>
                </div>
            `;
            ui.body.querySelectorAll('[data-s]').forEach(btn => {
                btn.onclick = () => {
                    const idx = parseInt(btn.getAttribute('data-s'), 10);
                    if (state.selectedShard === null) state.selectedShard = idx;
                    else {
                        if (state.selectedShard !== idx) {
                            state.sandboxMerges.push([state.selectedShard, idx]);
                            if (ctx.onChange) ctx.onChange(state.sandboxMerges.length);
                        }
                        state.selectedShard = null;
                    }
                    render();
                };
            });
            ui.body.querySelector('#p8-ans').oninput = (e) => { state.answer = e.target.value; };
            ui.body.querySelector('#p8-inv').onchange = (e) => { state.invariantChoice = e.target.value; };
        }
        render();
        P.attachSubmitBar(ui, ctx, () => ({
            sandboxMerges: state.sandboxMerges,
            answer: parseInt(state.answer, 10),
            invariantChoice: state.invariantChoice
        }), () => { state = { sandboxMerges: [], selectedShard: null, answer: '', invariantChoice: '' }; render(); });
        return { getState: () => state, setState: (s) => { if (s) { state = s; render(); } }, getMoves: () => state.sandboxMerges.length };
    });

    // #9 Mental Arithmetic
    P.register(9, function (ctx) {
        const ui = P.renderHeader(ctx.mount, ctx.puzzle);
        let state = ctx.savedState || { r: 0, c: 0, pairSum: '', sum: '' };

        function render() {
            const mr = 9 - state.r, mc = 9 - state.c;
            const cells = [];
            for (let r = 0; r < 10; r++) {
                for (let c = 0; c < 10; c++) {
                    const val = r + c + 1;
                    const isPick = (r === state.r && c === state.c);
                    const isMirror = (r === mr && c === mc);
                    cells.push(`<div class="board-cell ${isPick ? 'active' : (isMirror ? 'conflict' : ((r + c) % 2 ? 'dark' : 'light'))}" data-rc="${r},${c}" style="cursor:pointer;font-size:0.78rem;">${val}</div>`);
                }
            }
            ui.body.innerHTML = `
                <div style="display:flex;gap:16px;flex-wrap:wrap;align-items:flex-start;">
                    <div>
                        <div class="board-grid" style="grid-template-columns:repeat(10,minmax(26px,34px));gap:2px;">${cells.join('')}</div>
                        <div class="mono" style="font-size:0.8rem;margin-top:6px;">Mirror Pair: ${state.r + state.c + 1} + ${mr + mc + 1} = ${(state.r + state.c + 1) + (mr + mc + 1)}</div>
                    </div>
                    <div class="form-stack" style="flex:1;min-width:210px;">
                        <div class="form-row">
                            <label>Sum of any symmetric mirror pair (e.g. 1 + 19):</label>
                            <input type="number" id="p9-pair" class="input" value="${P.esc(state.pairSum)}" placeholder="e.g. 20">
                        </div>
                        <div class="form-row">
                            <label>Grand total sum of all 100 entries:</label>
                            <input type="number" id="p9-sum" class="input" value="${P.esc(state.sum)}" placeholder="Total sum">
                        </div>
                    </div>
                </div>
            `;
            ui.body.querySelectorAll('[data-rc]').forEach(el => {
                el.onclick = () => {
                    const [r, c] = el.getAttribute('data-rc').split(',').map(Number);
                    state.r = r; state.c = c;
                    render();
                };
            });
            ui.body.querySelector('#p9-pair').oninput = (e) => { state.pairSum = e.target.value; };
            ui.body.querySelector('#p9-sum').oninput = (e) => { state.sum = e.target.value; };
        }
        render();
        P.attachSubmitBar(ui, ctx, () => ({
            pairSum: parseInt(state.pairSum, 10),
            sum: parseInt(state.sum, 10)
        }), () => { state = { r: 0, c: 0, pairSum: '', sum: '' }; render(); });
        return { getState: () => state, setState: (s) => { if (s) { state = s; render(); } }, getMoves: () => 0 };
    });

    // #10 Eight Coins (Adversarial Balance Scale)
    P.register(10, function (ctx) {
        const ui = P.renderHeader(ctx.mount, ctx.puzzle);
        let act = ctx.actionState || { candidates: [1, 2, 3, 4, 5, 6, 7, 8], weighings: [] };
        let state = ctx.savedState && statePanValid(ctx.savedState)
            ? JSON.parse(JSON.stringify(ctx.savedState))
            : { left: [], right: [], activePan: 'left', minWeighings: '', accusedCoin: '' };

        function statePanValid(s) { return Array.isArray(s.left) && Array.isArray(s.right); }

        function render() {
            const weighings = act.weighings || [];
            const cands = act.candidates || [1, 2, 3, 4, 5, 6, 7, 8];
            const out = act.lastOutcome || 'READY';
            const tiltCls = out === 'LEFT_LIGHTER' ? 'tilt-right' : (out === 'RIGHT_LIGHTER' ? 'tilt-left' : '');
            const bench = [1, 2, 3, 4, 5, 6, 7, 8].filter(c => !state.left.includes(c) && !state.right.includes(c));

            ui.body.innerHTML = `
                <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-bottom:8px;">
                    <span class="badge">Weighings: ${weighings.length}</span>
                    <span class="badge ${cands.length === 1 ? 'solved' : 'medium'}">Candidates: [${cands.join(', ')}]</span>
                    <span class="mono" style="font-size:0.8rem;">Outcome: ${out}</span>
                </div>
                <div class="scale-beam ${tiltCls}">
                    <div class="pan-box" data-pan="left" style="cursor:pointer;border-color:${state.activePan === 'left' ? 'var(--accent)' : 'var(--border-subtle)'};">
                        <strong>Left Pan (${state.left.length}) ${state.activePan === 'left' ? '[Active]' : ''}</strong>
                        <div style="display:flex;gap:4px;flex-wrap:wrap;margin-top:6px;">
                            ${state.left.map(c => `<button type="button" class="token-btn selected" data-rm="left-${c}">#${c} &times;</button>`).join('') || '<span class="subtitle">Empty</span>'}
                        </div>
                    </div>
                    <div style="display:flex;flex-direction:column;gap:6px;align-items:center;">
                        <button type="button" class="btn btn-primary btn-sm" id="p10-weigh">Weigh Pans</button>
                        <button type="button" class="btn btn-sm" id="p10-reset-scale">Reset Scale</button>
                    </div>
                    <div class="pan-box" data-pan="right" style="cursor:pointer;border-color:${state.activePan === 'right' ? 'var(--accent)' : 'var(--border-subtle)'};">
                        <strong>Right Pan (${state.right.length}) ${state.activePan === 'right' ? '[Active]' : ''}</strong>
                        <div style="display:flex;gap:4px;flex-wrap:wrap;margin-top:6px;">
                            ${state.right.map(c => `<button type="button" class="token-btn selected" data-rm="right-${c}">#${c} &times;</button>`).join('') || '<span class="subtitle">Empty</span>'}
                        </div>
                    </div>
                </div>
                <div style="margin:8px 0;">
                    <span style="font-size:0.82rem;color:var(--ink-secondary);">Click coins to add to the active pan (${state.activePan}): </span>
                    ${bench.map(c => `<button type="button" class="token-btn" data-add="${c}">Coin #${c}</button>`).join(' ')}
                </div>
                <div class="mono" style="font-size:0.78rem;margin:6px 0;">
                    ${weighings.map(w => `#${w.step}: [${w.left.join(',')}] vs [${w.right.join(',')}] -> ${w.outcome}`).join(' | ')}
                </div>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:10px;margin-top:8px;">
                    <div class="form-row">
                        <label>Minimum worst-case weighings required:</label>
                        <input type="number" id="p10-min" class="input" value="${P.esc(state.minWeighings)}" placeholder="e.g. 2">
                    </div>
                    <div class="form-row">
                        <label>Proven Lighter Coin (#1..8):</label>
                        <input type="number" id="p10-accuse" class="input" min="1" max="8" value="${P.esc(state.accusedCoin)}" placeholder="1-8">
                    </div>
                </div>
            `;
            ui.body.querySelectorAll('[data-pan]').forEach(el => {
                el.onclick = (e) => {
                    if (e.target.closest('button')) return;
                    state.activePan = el.getAttribute('data-pan');
                    render();
                };
            });
            ui.body.querySelectorAll('[data-add]').forEach(b => {
                b.onclick = () => {
                    const c = parseInt(b.getAttribute('data-add'), 10);
                    state[state.activePan].push(c);
                    render();
                };
            });
            ui.body.querySelectorAll('[data-rm]').forEach(b => {
                b.onclick = () => {
                    const [pan, num] = b.getAttribute('data-rm').split('-');
                    state[pan] = state[pan].filter(x => x !== Number(num));
                    render();
                };
            });
            ui.body.querySelector('#p10-weigh').onclick = async () => {
                try {
                    act = await ctx.onAction({ action: 'weigh', left: state.left, right: state.right });
                    state.left = []; state.right = [];
                    if (act.candidates && act.candidates.length === 1) state.accusedCoin = String(act.candidates[0]);
                    if (ctx.onChange) ctx.onChange((act.weighings || []).length);
                    render();
                } catch (e) { P.setFeedback(ui, e.message, true); }
            };
            ui.body.querySelector('#p10-reset-scale').onclick = async () => {
                act = await ctx.onAction({ action: 'reset' });
                state.left = []; state.right = []; state.accusedCoin = '';
                render();
            };
            ui.body.querySelector('#p10-min').oninput = (e) => { state.minWeighings = e.target.value; };
            ui.body.querySelector('#p10-accuse').oninput = (e) => { state.accusedCoin = e.target.value; };
        }
        render();
        P.attachSubmitBar(ui, ctx, () => ({
            minWeighings: parseInt(state.minWeighings, 10),
            accusedCoin: parseInt(state.accusedCoin, 10)
        }), async () => {
            act = await ctx.onAction({ action: 'reset' });
            state = { left: [], right: [], activePan: 'left', minWeighings: '', accusedCoin: '' };
            render();
        });
        return { getState: () => state, setState: (s) => { if (s) { state = s; render(); } }, getMoves: () => (act.weighings || []).length };
    });
})(window);
