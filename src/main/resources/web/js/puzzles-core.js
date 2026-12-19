/**
 * AlgoVerse Puzzle Renderer Registry & Shared UI Helpers.
 * Each puzzle #1..#30 registers an interactive renderer(ctx) -> { getState(), setState(s), getMoves(), destroy?() }.
 */
(function (global) {
    'use strict';

    const renderers = new Map();

    function register(id, fn) {
        renderers.set(Number(id), fn);
    }

    function esc(s) {
        return global.AlgoUI ? global.AlgoUI.esc(s) : String(s ?? '');
    }

    function showStrategyTags() {
        const app = global.AlgoApp;
        if (app && app.state && app.state.user && app.state.user.settings) {
            return app.state.user.settings.showStrategyTags !== false;
        }
        return true;
    }

    function renderHeader(mount, puzzle) {
        const diffCls = (puzzle.difficulty || 'EASY').toLowerCase();
        const tagHtml = showStrategyTags()
            ? `<span class="badge">${esc(puzzle.strategy)} · ${esc(puzzle.complexity)}</span>`
            : '';
        mount.innerHTML = `
            <div class="puzzle-prompt-box">
                <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:8px;">
                    <span class="badge ${diffCls}">${esc(puzzle.difficulty)}</span>
                    <span class="badge">Levitin #${puzzle.id} · p. ${puzzle.bookPage}</span>
                    ${tagHtml}
                </div>
                <p style="margin:0 0 6px;line-height:1.5;">${esc(puzzle.statement)}</p>
                <div style="font-size:0.86rem;color:var(--accent);font-weight:600;">Objective: ${esc(puzzle.objective)}</div>
            </div>
            <div class="puzzle-stage-body"></div>
            <div class="puzzle-feedback hidden" style="padding:10px 14px;border-radius:10px;font-size:0.86rem;font-weight:600;"></div>
            <div class="puzzle-submit-row" style="display:flex;gap:10px;flex-wrap:wrap;align-items:center;margin-top:6px;"></div>
        `;
        return {
            body: mount.querySelector('.puzzle-stage-body'),
            feedback: mount.querySelector('.puzzle-feedback'),
            submitRow: mount.querySelector('.puzzle-submit-row')
        };
    }

    function setFeedback(ui, msg, isError) {
        if (!ui || !ui.feedback) return;
        if (!msg) {
            ui.feedback.classList.add('hidden');
            ui.feedback.textContent = '';
            return;
        }
        ui.feedback.classList.remove('hidden');
        ui.feedback.style.background = isError ? 'var(--danger-soft)' : 'var(--success-soft)';
        ui.feedback.style.color = isError ? 'var(--danger)' : 'var(--success)';
        ui.feedback.style.border = '1px solid ' + (isError ? 'var(--danger)' : 'var(--success)');
        ui.feedback.textContent = msg;
    }

    function attachSubmitBar(ui, ctx, buildSubmission, onReset) {
        ui.submitRow.innerHTML = '';
        const submitBtn = document.createElement('button');
        submitBtn.type = 'button';
        submitBtn.className = 'btn btn-primary';
        submitBtn.id = 'puzzle-submit-solution-btn';
        submitBtn.textContent = 'Submit Solution';

        if (onReset) {
            const rst = document.createElement('button');
            rst.type = 'button';
            rst.className = 'btn';
            rst.textContent = 'Reset Puzzle';
            rst.onclick = () => {
                setFeedback(ui, '', false);
                onReset();
            };
            ui.submitRow.appendChild(rst);
        }

        submitBtn.onclick = async () => {
            setFeedback(ui, '', false);
            let sub;
            try {
                sub = buildSubmission();
            } catch (e) {
                setFeedback(ui, e.message || 'Check your inputs.', true);
                if (global.AlgoAudio) global.AlgoAudio.playError();
                return;
            }
            submitBtn.disabled = true;
            submitBtn.textContent = 'Verifying...';
            try {
                const res = await ctx.onSubmit(sub);
                if (res && res.correct === false) {
                    setFeedback(ui, res.feedback || 'Not quite right — adjust your strategy.', true);
                    if (global.AlgoAudio) global.AlgoAudio.playError();
                }
            } catch (err) {
                setFeedback(ui, err.message || 'Submission failed.', true);
                if (global.AlgoAudio) global.AlgoAudio.playError();
            } finally {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Submit Solution';
            }
        };
        ui.submitRow.appendChild(submitBtn);
    }

    function mount(ctx) {
        const fn = renderers.get(Number(ctx.puzzle.id));
        if (!fn) {
            ctx.mount.innerHTML = '<div class="puzzle-prompt-box">Renderer not found for Puzzle #' + ctx.puzzle.id + '</div>';
            return { getState: () => ({}), setState: () => {}, getMoves: () => 0 };
        }
        return fn(ctx);
    }

    function el(tag, cls, text) {
        const n = document.createElement(tag);
        if (cls) n.className = cls;
        if (text !== undefined) n.textContent = text;
        return n;
    }

    global.AlgoPuzzles = {
        register,
        mount,
        renderHeader,
        setFeedback,
        attachSubmitBar,
        esc,
        el
    };
})(window);
