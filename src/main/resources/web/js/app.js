/**
 * AlgoVerse Main Application Controller (`window.AlgoApp`).
 * Manages authentication, HUD state, Playing Limit & Scoreboard expandable popovers,
 * Solo puzzle catalog (3D Grid & 3D Orbital Carousel), Briefing, Solo Active Play (3s countdown,
 * adaptive slow-time hint nudge, save/resume, compliment + relative speed stats overlay),
 * Settings & 3D Themes, Simulated Linked Accounts, Profile, Friends, Leaderboards, and DSA Telemetry.
 */
(function (global) {
    'use strict';

    const Api = global.AlgoApi;
    const UI = global.AlgoUI;
    const Audio = global.AlgoAudio;
    const Scene3D = global.AlgoScene3D;

    const THEMES = [
        { id: 'aether', name: 'Aether NASA-Punk (Default)', desc: 'Sleek aerospace frost & plasma cyan nebula', colors: ['#eef3fa', '#0284c7', '#ea580c'] },
        { id: 'helios', name: 'Helios Solar Array', desc: 'Warm orbital gold & solar flare amber', colors: ['#fdf6ea', '#d97706', '#e11d48'] },
        { id: 'cryo', name: 'Cryo Deep Orbit', desc: 'Glacial ice & hyper-cobalt telemetry', colors: ['#eef6fb', '#0284c7', '#4f46e5'] },
        { id: 'hyperion', name: 'Hyperion Quantum', desc: 'Ultraviolet starlight & photon magenta', colors: ['#f5f0fd', '#7c3aed', '#db2777'] },
        { id: 'sakura', name: 'Sakura Pulsar', desc: 'Rose nebula bloom & orbital violet', colors: ['#fef2f6', '#db2777', '#7c3aed'] },
        { id: 'obsidian', name: 'Obsidian Terminal', desc: 'Clean jade & emerald aerospace HUD', colors: ['#f0f5f3', '#059669', '#0891b2'] }
    ];

    const BADGE_INFO = {
        first_launch: 'First Launch (1+ Solved)',
        explorer_10: 'Constellation Explorer (10+ Solved)',
        grandmaster_30: 'Grandmaster 30/30',
        room_champion: 'Competitive Room Winner',
        social_link: 'Linked External Account',
        streak_3: '3-Day Solve Streak',
        purist: 'No-Hint Purist Solve',
        easy_clear: 'Easy Sector Clear (#1–10)',
        medium_clear: 'Medium Sector Clear (#11–20)',
        hard_clear: 'Hard Sector Clear (#21–30)'
    };

    const state = {
        user: null,
        puzzles: [],
        diffFilter: 'ALL',
        searchQuery: '',
        soloView: 'grid',
        carouselIdx: 0,
        activeBriefingId: null,
        soloRun: null,
        soloTimerHandle: null
    };

    let authMode = 'login';

    document.addEventListener('DOMContentLoaded', async () => {
        Scene3D.init();
        UI.initHudMenus();
        UI.bindTiltCards();
        global.AlgoMP.init();
        bindStaticEvents();
        Audio.playTrack('default');

        if (Api.getToken()) {
            try {
                const res = await Api.me();
                setUser(res.user);
                await enterHub();
                return;
            } catch (e) {
                Api.clearToken();
            }
        }
        UI.applySettings({ theme: 'aether', colorMode: 'light' });
        UI.showSlide('slide-auth', true);
    });

    function bindStaticEvents() {
        const tLogin = document.getElementById('auth-tab-login');
        const tReg = document.getElementById('auth-tab-register');
        const submitBtn = document.getElementById('auth-submit-btn');
        tLogin.onclick = () => {
            authMode = 'login';
            tLogin.classList.add('active'); tReg.classList.remove('active');
            submitBtn.textContent = 'Launch Into Nexus';
        };
        tReg.onclick = () => {
            authMode = 'register';
            tReg.classList.add('active'); tLogin.classList.remove('active');
            submitBtn.textContent = 'Create Permanent Account & Launch';
        };
        document.getElementById('auth-form').onsubmit = handleAuthSubmit;

        document.getElementById('btn-logout').onclick = async () => {
            global.AlgoMP.cleanupConnection();
            try { await Api.logout(); } catch (e) {}
            Api.clearToken();
            state.user = null;
            Audio.playTrack('default');
            UI.applySettings({ theme: 'aether', colorMode: 'light' });
            UI.showSlide('slide-auth');
        };

        document.getElementById('btn-hud-home').onclick = () => {
            stopSoloTimer();
            global.AlgoMP.cleanupConnection();
            enterHub();
        };

        document.querySelectorAll('.dropdown-item[data-nav]').forEach(btn => {
            btn.onclick = () => openNavSlide(btn.getAttribute('data-nav'));
        });

        document.querySelectorAll('[data-back]').forEach(btn => {
            btn.onclick = () => {
                const dest = btn.getAttribute('data-back');
                if (dest === 'slide-hub') enterHub();
                else if (dest === 'slide-solo') openSoloSlide();
                else UI.showSlide(dest);
                Audio.playTrack('default');
            };
        });

        document.getElementById('friends-dock-tab').onclick = () => openNavSlide('slide-friends');
        document.getElementById('hub-open-friends-btn').onclick = () => openNavSlide('slide-friends');
        document.getElementById('hub-open-leaderboard-btn').onclick = () => openNavSlide('slide-leaderboard');
        document.getElementById('btn-choose-solo').onclick = openSoloSlide;
        document.getElementById('btn-choose-mp').onclick = () => global.AlgoMP.openHub(state.puzzles);

        // Solo catalog controls
        document.getElementById('solo-diff-chips').querySelectorAll('.chip').forEach(ch => {
            ch.onclick = () => {
                document.getElementById('solo-diff-chips').querySelectorAll('.chip').forEach(x => x.classList.remove('active'));
                ch.classList.add('active');
                state.diffFilter = ch.getAttribute('data-diff');
                renderSoloCatalog();
            };
        });
        document.getElementById('solo-search-input').oninput = (e) => {
            state.searchQuery = e.target.value.trim().toLowerCase();
            renderSoloCatalog();
        };
        document.getElementById('solo-view-grid-btn').onclick = () => {
            state.soloView = 'grid';
            document.getElementById('solo-view-grid-btn').classList.add('active');
            document.getElementById('solo-view-carousel-btn').classList.remove('active');
            renderSoloCatalog();
        };
        document.getElementById('solo-view-carousel-btn').onclick = () => {
            state.soloView = 'carousel';
            document.getElementById('solo-view-carousel-btn').classList.add('active');
            document.getElementById('solo-view-grid-btn').classList.remove('active');
            renderSoloCatalog();
        };
        document.getElementById('carousel-prev-btn').onclick = () => rotateCarousel(-1);
        document.getElementById('carousel-next-btn').onclick = () => rotateCarousel(1);

        // Solo Play buttons
        document.getElementById('solo-save-exit-btn').onclick = saveAndExitSolo;
        document.getElementById('solo-hint-btn').onclick = requestSoloHint;
        document.getElementById('solo-nudge-open-btn').onclick = requestSoloHint;
        document.getElementById('dsa-refresh-btn').onclick = renderDsaSlide;
    }

    async function handleAuthSubmit(e) {
        e.preventDefault();
        const errEl = document.getElementById('auth-error');
        errEl.textContent = '';
        const username = document.getElementById('auth-username').value.trim();
        const password = document.getElementById('auth-password').value;
        const persist = document.getElementById('auth-remember').checked;
        try {
            const res = authMode === 'register'
                ? await Api.register(username, password)
                : await Api.login(username, password);
            Api.setToken(res.token, persist);
            setUser(res.user);
            await enterHub();
            UI.showToast('Welcome aboard, ' + res.user.username + '!', 'success');
        } catch (err) {
            errEl.textContent = err.message || 'Authentication failed.';
            Audio.playError();
        }
    }

    function setUser(u) {
        state.user = u;
        if (!u) return;
        UI.applySettings(u.settings);

        document.getElementById('hud-avatar-ring').innerHTML = UI.avatarSvg(u.avatarId);
        document.getElementById('hud-lvl-chip').textContent = 'L' + (u.level || 1);
        document.getElementById('hud-username').textContent = u.username;
        document.getElementById('hud-xp-text').textContent = (u.xp || 0) + ' XP · ' + (u.credits || 0) + ' CR';

        const limText = u.dailyLimit < 0 ? '∞' : `${u.attemptsLeftToday}/${u.dailyLimit}`;
        document.getElementById('hud-limits-pill').textContent = limText;
        document.getElementById('hud-score-pill').textContent = u.globalRank > 0 ? '#' + u.globalRank : '#-';
    }

    async function refreshMe() {
        try {
            const res = await Api.me();
            setUser(res.user);
        } catch (e) {}
    }

    async function enterHub() {
        Audio.playTrack('default');
        UI.showSlide('slide-hub');
        try {
            const [meRes, pzRes] = await Promise.all([Api.me(), Api.listPuzzles()]);
            setUser(meRes.user);
            state.puzzles = pzRes.puzzles || [];
            const u = meRes.user;
            const strip = document.getElementById('hub-stats-strip');
            strip.innerHTML = `
                <div class="stat-tile"><div class="val">${u.solvedCount || 0}/30</div><div class="lbl">Puzzles Conquered</div></div>
                <div class="stat-tile"><div class="val">${u.totalScore || 0}</div><div class="lbl">Total Score</div></div>
                <div class="stat-tile"><div class="val">${u.xp || 0} XP</div><div class="lbl">Level ${u.level || 1} · ${UI.esc(u.rankTitle)}</div></div>
                <div class="stat-tile"><div class="val">${u.dailyLimit < 0 ? '∞' : u.attemptsLeftToday}</div><div class="lbl">Daily Attempts Left</div></div>
            `;
        } catch (e) {}
    }

    // --- Top-Right Expandable Popovers ---
    async function refreshLimitsPopover() {
        const body = document.getElementById('popover-limits-body');
        if (!body || !state.user) return;
        const u = state.user;
        body.innerHTML = '<div class="subtitle">Loading plan telemetry...</div>';
        try {
            const res = await Api.getPlans();
            const plans = res.plans || [];
            const resetHrs = Math.max(0, Math.floor((u.resetInMs || 0) / 3600000));
            const resetMin = Math.max(0, Math.floor(((u.resetInMs || 0) % 3600000) / 60000));
            body.innerHTML = `
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                    <strong>Daily Playing Limit</strong>
                    <span class="badge medium">SIMULATED CREDITS</span>
                </div>
                <div class="stat-tile" style="text-align:left;padding:10px;margin-bottom:10px;">
                    <div>Plan: <strong>${UI.esc(u.planDisplayName)}</strong></div>
                    <div class="mono" style="font-size:0.82rem;margin-top:4px;">
                        Remaining Today: <strong>${u.dailyLimit < 0 ? 'Unlimited' : `${u.attemptsLeftToday} / ${u.dailyLimit}`}</strong> · Resets in ${resetHrs}h ${resetMin}m<br>
                        Cosmic Credits: <strong>${u.credits} CR</strong>
                    </div>
                </div>
                <div style="margin-bottom:10px;">
                    <small style="color:var(--ink-secondary);display:block;margin-bottom:4px;">Simulated Demo Credit Top-Up (No real money):</small>
                    <div style="display:flex;gap:6px;">
                        <button type="button" class="btn btn-sm lim-topup" data-amt="100">+100 CR</button>
                        <button type="button" class="btn btn-sm lim-topup" data-amt="250">+250 CR</button>
                        <button type="button" class="btn btn-sm lim-topup" data-amt="500">+500 CR</button>
                    </div>
                </div>
                <strong style="font-size:0.84rem;">Upgrade Attempt Plan (Simulated):</strong>
                <div class="list-stack" style="margin-top:6px;">
                    ${plans.map(pl => {
                        const owned = pl.id === u.planTier;
                        return `<div class="row-item" style="padding:8px;">
                            <div><strong>${UI.esc(pl.displayName)}</strong><div class="subtitle">${pl.dailyLimit < 0 ? 'Unlimited' : pl.dailyLimit + '/day'} · ${pl.creditCost} CR</div></div>
                            <button type="button" class="btn btn-sm ${owned ? '' : 'btn-primary'} lim-buy" data-tier="${UI.esc(pl.id)}" ${owned ? 'disabled' : ''}>${owned ? 'Active' : 'Upgrade'}</button>
                        </div>`;
                    }).join('')}
                </div>
            `;
            body.querySelectorAll('.lim-topup').forEach(b => {
                b.onclick = async () => {
                    try {
                        const r = await Api.demoTopup(Number(b.getAttribute('data-amt')));
                        setUser(r.user);
                        UI.showToast('Added demo Cosmic Credits!', 'success');
                        refreshLimitsPopover();
                    } catch (e) { UI.showToast(e.message, 'error'); }
                };
            });
            body.querySelectorAll('.lim-buy').forEach(b => {
                b.onclick = async () => {
                    try {
                        const r = await Api.purchasePlan(b.getAttribute('data-tier'));
                        setUser(r.user);
                        UI.showToast('Plan upgraded!', 'success');
                        refreshLimitsPopover();
                    } catch (e) { UI.showToast(e.message, 'error'); }
                };
            });
        } catch (e) {
            body.innerHTML = `<div class="subtitle">${UI.esc(e.message)}</div>`;
        }
    }

    async function refreshScoreboardPopover() {
        const body = document.getElementById('popover-scoreboard-body');
        if (!body) return;
        body.innerHTML = '<div class="subtitle">Loading leaderboard...</div>';
        try {
            const sb = await Api.getScoreboard();
            const top = (sb.global || []).slice(0, 5);
            const pers = (sb.personal || []).slice(0, 3);
            body.innerHTML = `
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                    <strong>Scoreboard Telemetry</strong>
                    <span class="badge">Rank ${sb.viewerRank > 0 ? '#' + sb.viewerRank : 'Unranked'} / ${sb.totalActivePlayers || 0}</span>
                </div>
                <strong style="font-size:0.8rem;">Recent Personal Bests</strong>
                <div class="list-stack" style="margin:4px 0 10px;">
                    ${pers.map(r => `<div class="row-item" style="padding:6px 8px;"><span>#${r.puzzleId} ${UI.esc(r.title)}</span><span class="mono">${r.attempts} att · ${r.bestTimeMs ? UI.formatMs(r.bestTimeMs) : '--'} · ${r.bestScore}pt</span></div>`).join('') || '<div class="subtitle">Play a puzzle to record telemetry.</div>'}
                </div>
                <strong style="font-size:0.8rem;">Top Global Operatives (Click to view profile)</strong>
                <div class="list-stack" style="margin:4px 0 10px;">
                    ${top.map(row => `<div class="row-item clickable sb-pop-user" data-uid="${UI.esc(row.userId)}" style="padding:6px 8px;"><span>#${row.rank} ${UI.esc(row.username)}</span><span class="mono">${row.totalScore} pts (${row.solvedCount}/30)</span></div>`).join('') || '<div class="subtitle">No active players yet.</div>'}
                </div>
                <button type="button" class="btn btn-primary btn-sm" id="sb-pop-full-btn" style="width:100%;">Open Full Scoreboard &amp; Puzzle Leaderboards</button>
            `;
            body.querySelectorAll('.sb-pop-user').forEach(el => {
                el.onclick = () => UI.openPublicProfile(el.getAttribute('data-uid'));
            });
            body.querySelector('#sb-pop-full-btn').onclick = () => openNavSlide('slide-leaderboard');
        } catch (e) {
            body.innerHTML = `<div class="subtitle">${UI.esc(e.message)}</div>`;
        }
    }

    // --- Solo Catalog & 3D Orbital Carousel ---
    async function openSoloSlide() {
        Audio.playTrack('default');
        UI.showSlide('slide-solo');
        try {
            const res = await Api.listPuzzles();
            state.puzzles = res.puzzles || [];
            renderSoloCatalog();
        } catch (e) { UI.showToast(e.message, 'error'); }
    }

    function filteredPuzzles() {
        return state.puzzles.filter(p => {
            if (state.diffFilter === 'EASY' && p.difficulty !== 'EASY') return false;
            if (state.diffFilter === 'MEDIUM' && p.difficulty !== 'MEDIUM') return false;
            if (state.diffFilter === 'HARD' && p.difficulty !== 'HARD') return false;
            if (state.diffFilter === 'SOLVED' && !p.solved) return false;
            if (state.diffFilter === 'SAVED' && !p.hasSavedGame) return false;
            if (state.searchQuery) {
                const hay = `#${p.id} ${p.title} ${p.strategy} ${p.complexity}`.toLowerCase();
                if (!hay.includes(state.searchQuery)) return false;
            }
            return true;
        });
    }

    function renderSoloCatalog() {
        const list = filteredPuzzles();
        const gridEl = document.getElementById('solo-puzzle-grid');
        const carWrap = document.getElementById('solo-carousel-wrap');
        gridEl.classList.toggle('hidden', state.soloView !== 'grid');
        carWrap.classList.toggle('hidden', state.soloView !== 'carousel');

        if (state.soloView === 'grid') {
            gridEl.innerHTML = list.map(p => `
                <article class="holo-panel puzzle-card tilt-card" data-pid="${p.id}">
                    <div class="puzzle-card-top">
                        <span class="puzzle-num">#${p.id}</span>
                        <div style="display:flex;gap:4px;">
                            <span class="badge ${p.difficulty.toLowerCase()}">${p.difficulty}</span>
                            ${p.hasSavedGame ? '<span class="badge progress">RESUME</span>' : (p.solved ? '<span class="badge solved">SOLVED</span>' : '')}
                        </div>
                    </div>
                    <h3>${UI.esc(p.title)}</h3>
                    <div class="puzzle-meta-line">${UI.esc(p.strategy)} · p.${p.bookPage}</div>
                    <div class="mono" style="font-size:0.76rem;color:var(--ink-secondary);margin-top:8px;">
                        ${p.bestScore ? `Best: ${p.bestScore} pts · ${UI.formatMs(p.bestTimeMs)}` : `Par ${p.parTimeSeconds}s · ${p.attempts} attempts`}
                    </div>
                </article>
            `).join('') || '<div class="subtitle">No puzzles match that filter.</div>';
            gridEl.querySelectorAll('[data-pid]').forEach(c => {
                c.onclick = () => openBriefing(Number(c.getAttribute('data-pid')));
            });
        } else {
            renderCarousel(list);
        }
    }

    function renderCarousel(list) {
        const ring = document.getElementById('solo-carousel-ring');
        if (!list.length) { ring.innerHTML = ''; return; }
        const slice = list.slice(0, 12);
        state.carouselIdx = ((state.carouselIdx % slice.length) + slice.length) % slice.length;
        const stepDeg = 360 / slice.length;
        const radius = Math.max(250, slice.length * 26);

        ring.innerHTML = slice.map((p, idx) => `
            <div class="holo-panel carousel-card" data-pid="${p.id}" style="transform: rotateY(${idx * stepDeg}deg) translateZ(${radius}px);">
                <div class="puzzle-card-top">
                    <span class="puzzle-num">#${p.id}</span>
                    <span class="badge ${p.difficulty.toLowerCase()}">${p.difficulty}</span>
                </div>
                <h4 style="margin:8px 0 4px;">${UI.esc(p.title)}</h4>
                <small class="subtitle">${UI.esc(p.strategy)}</small>
                <div style="margin-top:auto;"><button type="button" class="btn btn-primary btn-sm">Open Briefing</button></div>
            </div>
        `).join('');
        ring.style.transform = `rotateY(${-state.carouselIdx * stepDeg}deg)`;
        const active = slice[state.carouselIdx];
        document.getElementById('carousel-label').textContent = `#${active.id} · ${active.title}`;
        ring.querySelectorAll('[data-pid]').forEach(c => {
            c.onclick = () => openBriefing(Number(c.getAttribute('data-pid')));
        });
    }

    function rotateCarousel(delta) {
        state.carouselIdx += delta;
        renderCarousel(filteredPuzzles());
    }

    // --- Puzzle Briefing ---
    async function openBriefing(puzzleId) {
        state.activeBriefingId = puzzleId;
        Audio.playTrack('default');
        UI.showSlide('slide-briefing');
        try {
            const [detRes, lbRes] = await Promise.all([
                Api.getPuzzle(puzzleId),
                Api.getPuzzleLeaderboard(puzzleId)
            ]);
            const p = detRes.puzzle;
            const rec = p.record || {};
            document.getElementById('briefing-title').textContent = `#${p.id} · ${p.title}`;
            document.getElementById('briefing-meta').textContent =
                `Levitin p.${p.bookPage} · ${p.difficulty} · ${p.strategy} (${p.complexity}) · Track: ${p.musicTitle}`;
            document.getElementById('briefing-statement').textContent = p.statement;
            document.getElementById('briefing-tutorial').innerHTML =
                `<strong>Tutorial &amp; Controls:</strong><br>${UI.esc(p.tutorial)}<br><small class="subtitle">3 free hints included per run; hints #4 &amp; #5 use Cosmic Credits (30 / 60 CR).</small>`;

            const actions = document.getElementById('briefing-actions');
            const btns = [];
            if (p.hasSavedGame) {
                btns.push(`<button type="button" class="btn btn-accent2" id="brief-resume-btn">Resume Saved Game (${UI.formatMs(p.savedElapsedMs)})</button>`);
            }
            if (rec.solved) {
                btns.push(`<button type="button" class="btn btn-primary" id="brief-replay-btn">Replay Game (Uses 1 Daily Limit)</button>`);
            } else {
                btns.push(`<button type="button" class="btn btn-primary" id="brief-start-btn">Start New Game (Uses 1 Daily Limit)</button>`);
            }
            actions.innerHTML = btns.join('');
            const bindLaunch = (id, mode) => {
                const el = document.getElementById(id);
                if (el) el.onclick = () => launchSoloGame(puzzleId, mode);
            };
            bindLaunch('brief-resume-btn', 'resume');
            bindLaunch('brief-start-btn', 'new');
            bindLaunch('brief-replay-btn', 'replay');

            const solBtn = document.getElementById('briefing-solution-btn');
            solBtn.onclick = () => showSolutionModal(puzzleId);

            document.getElementById('briefing-personal-stats').innerHTML = `
                <div class="row-item"><span>Status</span><strong>${rec.solved ? 'SOLVED' : (p.hasSavedGame ? 'IN PROGRESS' : 'UNSOLVED')}</strong></div>
                <div class="row-item"><span>Attempts</span><span class="mono">${rec.attempts || 0}</span></div>
                <div class="row-item"><span>Best Score</span><span class="mono">${rec.bestScore || 0} pts</span></div>
                <div class="row-item"><span>Best Time</span><span class="mono">${rec.bestTimeMs ? UI.formatMs(rec.bestTimeMs) : '--'}</span></div>
            `;

            const entries = (lbRes.entries || []).slice(0, 10);
            document.getElementById('briefing-leaderboard').innerHTML = entries.map(e => `
                <div class="row-item clickable brief-lb-row" data-uid="${UI.esc(e.userId)}">
                    <span>#${e.rank} ${UI.esc(e.username)}</span>
                    <span class="mono">${e.score} pts · ${UI.formatMs(e.bestTimeMs)}</span>
                </div>
            `).join('') || '<div class="subtitle">Be the first operative to set a record on this puzzle!</div>';
            document.querySelectorAll('.brief-lb-row').forEach(r => {
                r.onclick = () => UI.openPublicProfile(r.getAttribute('data-uid'));
            });
        } catch (err) {
            UI.showToast(err.message, 'error');
        }
    }

    async function showSolutionModal(puzzleId) {
        try {
            const s = await Api.getSolution(puzzleId);
            UI.openModal(`Algorithm Solution · #${s.puzzleId} ${s.title}`, `
                <span class="badge">${UI.esc(s.strategy)} · ${UI.esc(s.complexity)}</span>
                <p style="margin:10px 0;line-height:1.55;">${UI.esc(s.explanation)}</p>
                <div class="puzzle-prompt-box mono" style="font-size:0.78rem;max-height:260px;overflow:auto;white-space:pre-wrap;">${UI.esc(JSON.stringify(s, null, 2))}</div>
            `, true);
        } catch (err) {
            UI.showToast(err.message, 'error');
        }
    }

    // --- Solo Active Play ---
    function stopSoloTimer() {
        if (state.soloTimerHandle) {
            clearInterval(state.soloTimerHandle);
            state.soloTimerHandle = null;
        }
    }

    async function launchSoloGame(puzzleId, mode) {
        try {
            const run = await Api.startPuzzle(puzzleId, mode);
            setUser(run.user);
            const puzzle = run.puzzle;

            const startActivePlay = () => {
                UI.showSlide('slide-play');
                Audio.playTrack('puzzle-' + puzzle.id, puzzle.musicTitle);

                document.getElementById('solo-play-title').textContent = `#${puzzle.id} ${puzzle.title}`;
                const diffEl = document.getElementById('solo-play-diff');
                diffEl.textContent = puzzle.difficulty;
                diffEl.className = 'badge ' + puzzle.difficulty.toLowerCase();

                document.getElementById('solo-nudge-banner').classList.add('hidden');
                renderSoloHints(run.revealedHints || [], run.freeHintsRemaining);

                const baseMs = run.elapsedMs || 0;
                const startPerf = performance.now();
                let moves = run.moves || 0;
                let nudgeShown = false;
                const uSettings = (state.user && state.user.settings) || {};
                const nudgeThresholdSec = uSettings.hintNudgeSeconds > 0 ? uSettings.hintNudgeSeconds : puzzle.parTimeSeconds;

                const getElapsed = () => baseMs + Math.floor(performance.now() - startPerf);
                document.getElementById('solo-timer').textContent = UI.formatMs(baseMs);
                document.getElementById('solo-moves').textContent = 'Moves: ' + moves;

                stopSoloTimer();
                state.soloTimerHandle = setInterval(() => {
                    const elMs = getElapsed();
                    document.getElementById('solo-timer').textContent = UI.formatMs(elMs);
                    if (!nudgeShown && elMs >= nudgeThresholdSec * 1000) {
                        nudgeShown = true;
                        document.getElementById('solo-nudge-banner').classList.remove('hidden');
                    }
                }, 250);

                const mount = document.getElementById('solo-puzzle-mount');
                const instance = global.AlgoPuzzles.mount({
                    mount,
                    puzzle,
                    data: puzzle.data || {},
                    savedState: run.savedState,
                    actionState: run.actionState || {},
                    mode: 'solo',
                    onAction: (payload) => Api.puzzleAction(puzzle.id, payload),
                    onChange: (mv) => {
                        moves = mv;
                        document.getElementById('solo-moves').textContent = 'Moves: ' + moves;
                    },
                    onSubmit: async (submission) => {
                        const finalMs = getElapsed();
                        const res = await Api.submitPuzzle(puzzle.id, submission, finalMs);
                        if (res.correct) {
                            stopSoloTimer();
                            Audio.playSuccess();
                            setUser(res.user);
                            const statsHtml = `
                                <div class="row-item"><span>Time Taken</span><strong class="mono">${UI.formatMs(res.timeMs)}</strong></div>
                                <div class="row-item"><span>Relative Speed Percentile</span><strong class="mono">Faster than ${res.percentileFaster}% (Rank #${res.rankOnPuzzle}/${res.totalSolversOnPuzzle})</strong></div>
                                <div class="row-item"><span>Total Score Earned</span><strong class="mono">${res.score} pts (Speed +${res.speedBonus}${res.isNewSpeedRecord ? ', New Record +250!' : ''})</strong></div>
                                <div class="row-item"><span>Rewards Gained</span><strong class="mono">+${res.xpGained} XP · +${res.creditsGained} CR${res.leveledUp ? ` · LEVEL ${res.newLevel}!` : ''}</strong></div>
                            `;
                            UI.showComplimentOverlay({
                                title: res.compliment,
                                sub: res.feedback,
                                statsHtml
                            }, () => openBriefing(puzzle.id));
                        }
                        return res;
                    }
                });

                state.soloRun = { puzzle, instance, getElapsed, getMoves: () => instance.getMoves ? instance.getMoves() : moves };
            };

            UI.runCountdown(startActivePlay);
        } catch (err) {
            UI.showToast(err.message, 'error');
        }
    }

    async function saveAndExitSolo() {
        stopSoloTimer();
        const r = state.soloRun;
        if (r && r.instance) {
            try {
                await Api.savePuzzle(r.puzzle.id, r.instance.getState(), r.getElapsed(), r.getMoves());
                UI.showToast('Progress checkpoint saved! Resume anytime.', 'success');
            } catch (e) {}
        }
        openBriefing(r ? r.puzzle.id : state.activeBriefingId);
    }

    function renderSoloHints(items, freeRem) {
        const btn = document.getElementById('solo-hint-btn');
        if (btn) btn.textContent = freeRem > 0 ? `Hints (${freeRem} Free)` : 'Paid Hint (CR)';
        const drawer = document.getElementById('solo-hint-drawer');
        if (!drawer) return;
        if (!items || !items.length) { drawer.classList.add('hidden'); drawer.innerHTML = ''; return; }
        drawer.classList.remove('hidden');
        drawer.innerHTML = items.map(h => `
            <div class="hint-card">
                <strong>${h.isSolution ? 'Full Solution' : `Hint #${h.index + 1}`}:</strong>
                <span> ${UI.esc(h.text)}</span>
            </div>
        `).join('');
    }

    async function requestSoloHint() {
        const r = state.soloRun;
        if (!r) return;
        try {
            const res = await Api.useHint(r.puzzle.id, false);
            if (res.requiresPayment) {
                UI.openModal('Unlock Paid Hint', `
                    <p>Free hints (3/3) are exhausted for this run.</p>
                    <p>Unlock <strong>${res.isSolution ? 'Full Algorithm Solution' : 'Hint #4'}</strong> for <strong class="mono">${res.cost} CR</strong>? (Balance: <strong class="mono">${res.credits} CR</strong>)</p>
                    <button type="button" class="btn btn-primary" id="solo-confirm-paid-hint">Unlock for ${res.cost} CR</button>
                `);
                document.getElementById('solo-confirm-paid-hint').onclick = async () => {
                    try {
                        const paid = await Api.useHint(r.puzzle.id, true);
                        UI.closeModal();
                        Audio.playHint();
                        if (state.user) { state.user.credits = paid.credits; setUser(state.user); }
                        renderSoloHints(paid.revealedHints, paid.freeHintsRemaining);
                    } catch (err) { UI.showToast(err.message, 'error'); }
                };
                return;
            }
            Audio.playHint();
            renderSoloHints(res.revealedHints, res.freeHintsRemaining);
        } catch (err) { UI.showToast(err.message, 'error'); }
    }

    // --- Navigation to Account/Community Slides ---
    function openNavSlide(slideId) {
        stopSoloTimer();
        global.AlgoMP.cleanupConnection();
        Audio.playTrack('default');
        UI.showSlide(slideId);
        if (slideId === 'slide-settings') renderSettingsSlide();
        else if (slideId === 'slide-linked') renderLinkedSlide();
        else if (slideId === 'slide-profile') renderProfileSlide();
        else if (slideId === 'slide-friends') renderFriendsSlide();
        else if (slideId === 'slide-leaderboard') renderLeaderboardSlide();
        else if (slideId === 'slide-dsa') renderDsaSlide();
    }

    // --- Slide 9: Settings & 3D Themes ---
    function renderSettingsSlide() {
        const s = Object.assign({}, (state.user && state.user.settings) || {});
        const mount = document.getElementById('settings-mount');
        mount.innerHTML = `
            <div class="holo-panel panel-pad">
                <h4>3D Aerospace Themes &amp; Color Mode</h4>
                <div style="display:flex;gap:8px;margin:10px 0;">
                    <button type="button" class="btn btn-sm ${s.colorMode !== 'dark' ? 'btn-primary' : ''}" id="set-mode-light">Light Theme (NASA-Punk)</button>
                    <button type="button" class="btn btn-sm ${s.colorMode === 'dark' ? 'btn-primary' : ''}" id="set-mode-dark">Deep Space Dark</button>
                </div>
                <div class="theme-grid">
                    ${THEMES.map(t => `
                        <div class="theme-card ${s.theme === t.id ? 'active' : ''}" data-tid="${t.id}">
                            <div class="theme-swatches">${t.colors.map(c => `<span style="background:${c};"></span>`).join('')}</div>
                            <strong>${UI.esc(t.name)}</strong>
                            <div class="subtitle">${UI.esc(t.desc)}</div>
                        </div>
                    `).join('')}
                </div>
            </div>

            <div class="holo-panel panel-pad form-stack">
                <h4>Audio Synthesizer</h4>
                <label class="checkbox-row"><input type="checkbox" id="set-music" ${s.musicEnabled !== false ? 'checked' : ''}><span>Background Soundtrack (32 Tracks)</span></label>
                <label class="checkbox-row"><input type="checkbox" id="set-sfx" ${s.sfxEnabled !== false ? 'checked' : ''}><span>Button Click &amp; Game SFX</span></label>
                <label class="checkbox-row"><input type="checkbox" id="set-mute" ${s.muted ? 'checked' : ''}><span>Mute All Audio</span></label>
                <div class="form-row"><label>Master Volume: <span class="mono" id="lbl-mv">${Math.round((s.masterVolume ?? 0.8)*100)}%</span></label><input type="range" id="set-mv" min="0" max="1" step="0.05" value="${s.masterVolume ?? 0.8}"></div>
                <div class="form-row"><label>Music Volume: <span class="mono" id="lbl-musv">${Math.round((s.musicVolume ?? 0.45)*100)}%</span></label><input type="range" id="set-musv" min="0" max="1" step="0.05" value="${s.musicVolume ?? 0.45}"></div>
                <div class="form-row"><label>SFX Volume: <span class="mono" id="lbl-sfxv">${Math.round((s.sfxVolume ?? 0.75)*100)}%</span></label><input type="range" id="set-sfxv" min="0" max="1" step="0.05" value="${s.sfxVolume ?? 0.75}"></div>
            </div>

            <div class="holo-panel panel-pad form-stack">
                <h4>3D Graphics &amp; Sensitivity</h4>
                <div class="form-row"><label>Graphics Quality</label>
                    <select id="set-gfx">${['LOW','MEDIUM','HIGH','ULTRA'].map(q => `<option value="${q}" ${s.graphicsQuality === q ? 'selected' : ''}>${q}</option>`).join('')}</select>
                </div>
                <div class="form-row"><label>3D Orbit Sensitivity: <span class="mono" id="lbl-sens">${s.sensitivity ?? 1.0}</span></label><input type="range" id="set-sens" min="0.2" max="2.5" step="0.1" value="${s.sensitivity ?? 1.0}"></div>
                <div class="form-row"><label>Particle Density: <span class="mono" id="lbl-pd">${s.particleDensity ?? 1.0}</span></label><input type="range" id="set-pd" min="0.2" max="1.5" step="0.1" value="${s.particleDensity ?? 1.0}"></div>
                <label class="checkbox-row"><input type="checkbox" id="set-inv" ${s.invertOrbit ? 'checked' : ''}><span>Invert 3D Orbit Axis</span></label>
                <label class="checkbox-row"><input type="checkbox" id="set-glow" ${s.glowEnabled !== false ? 'checked' : ''}><span>Holographic Glow Bloom</span></label>
                <label class="checkbox-row"><input type="checkbox" id="set-tilt" ${s.cardTiltEnabled !== false ? 'checked' : ''}><span>3D Card Pointer Tilt</span></label>
                <label class="checkbox-row"><input type="checkbox" id="set-fps" ${s.showFps ? 'checked' : ''}><span>Show Live FPS Telemetry</span></label>
            </div>

            <div class="holo-panel panel-pad form-stack">
                <h4>Gameplay &amp; Accessibility</h4>
                <div class="form-row"><label>Slow-Time Hint Nudge Delay (sec, 0 = use Puzzle Par Time)</label><input type="number" id="set-nudge" class="input" min="0" max="600" value="${s.hintNudgeSeconds ?? 0}"></div>
                <label class="checkbox-row"><input type="checkbox" id="set-tags" ${s.showStrategyTags !== false ? 'checked' : ''}><span>Show DSA Strategy Tags During Play</span></label>
                <label class="checkbox-row"><input type="checkbox" id="set-hc" ${s.highContrast ? 'checked' : ''}><span>High Contrast Accessibility</span></label>
                <label class="checkbox-row"><input type="checkbox" id="set-compact" ${s.compactHud ? 'checked' : ''}><span>Compact Top HUD</span></label>
                <label class="checkbox-row"><input type="checkbox" id="set-rm" ${s.reducedMotion ? 'checked' : ''}><span>Reduced Motion</span></label>
            </div>
        `;

        const preview = () => {
            s.musicEnabled = document.getElementById('set-music').checked;
            s.sfxEnabled = document.getElementById('set-sfx').checked;
            s.muted = document.getElementById('set-mute').checked;
            s.masterVolume = Number(document.getElementById('set-mv').value);
            s.musicVolume = Number(document.getElementById('set-musv').value);
            s.sfxVolume = Number(document.getElementById('set-sfxv').value);
            s.graphicsQuality = document.getElementById('set-gfx').value;
            s.sensitivity = Number(document.getElementById('set-sens').value);
            s.particleDensity = Number(document.getElementById('set-pd').value);
            s.invertOrbit = document.getElementById('set-inv').checked;
            s.glowEnabled = document.getElementById('set-glow').checked;
            s.cardTiltEnabled = document.getElementById('set-tilt').checked;
            s.showFps = document.getElementById('set-fps').checked;
            s.hintNudgeSeconds = Number(document.getElementById('set-nudge').value) || 0;
            s.showStrategyTags = document.getElementById('set-tags').checked;
            s.highContrast = document.getElementById('set-hc').checked;
            s.compactHud = document.getElementById('set-compact').checked;
            s.reducedMotion = document.getElementById('set-rm').checked;

            document.getElementById('lbl-mv').textContent = Math.round(s.masterVolume * 100) + '%';
            document.getElementById('lbl-musv').textContent = Math.round(s.musicVolume * 100) + '%';
            document.getElementById('lbl-sfxv').textContent = Math.round(s.sfxVolume * 100) + '%';
            document.getElementById('lbl-sens').textContent = s.sensitivity;
            document.getElementById('lbl-pd').textContent = s.particleDensity;
            UI.applySettings(s);
        };

        mount.querySelectorAll('input, select').forEach(el => { el.onchange = preview; el.oninput = preview; });
        mount.querySelectorAll('.theme-card').forEach(c => {
            c.onclick = () => {
                s.theme = c.getAttribute('data-tid');
                mount.querySelectorAll('.theme-card').forEach(x => x.classList.remove('active'));
                c.classList.add('active');
                preview();
            };
        });
        const lightBtn = document.getElementById('set-mode-light');
        const darkBtn = document.getElementById('set-mode-dark');
        const syncModeButtons = () => {
            lightBtn.classList.toggle('btn-primary', s.colorMode !== 'dark');
            darkBtn.classList.toggle('btn-primary', s.colorMode === 'dark');
        };
        lightBtn.onclick = () => { s.colorMode = 'light'; syncModeButtons(); preview(); };
        darkBtn.onclick = () => { s.colorMode = 'dark'; syncModeButtons(); preview(); };

        const saveBtn = document.getElementById('settings-save-btn');
        saveBtn.onclick = async () => {
            preview();
            saveBtn.disabled = true;
            try {
                const res = await Api.updateSettings(s);
                setUser(res.user);
                Object.assign(s, (res.user && res.user.settings) || {});
                syncModeButtons();
                UI.showToast('Settings saved to permanent profile!', 'success');
            } catch (e) {
                UI.showToast(e.message, 'error');
            } finally {
                saveBtn.disabled = false;
            }
        };
    }

    // --- Slide 10: Simulated Linked Accounts ---
    function renderLinkedSlide() {
        const u = state.user;
        if (!u) return;
        const providers = [
            { id: 'google', name: 'Google Account' },
            { id: 'github', name: 'GitHub' },
            { id: 'linkedin', name: 'LinkedIn' },
            { id: 'x', name: 'X / Twitter' },
            { id: 'discord', name: 'Discord' },
            { id: 'instagram', name: 'Instagram' }
        ];
        const linkedMap = new Map((u.linkedAccounts || []).map(a => [a.provider, a]));
        document.getElementById('linked-mount').innerHTML = `
            <div class="holo-panel panel-pad">
                <h4>Connect Account (Simulated Local Binding)</h4>
                <p class="subtitle">Note: Account linking is locally simulated for academic showcase (no external OAuth credentials required). Linking your first account awards +25 XP!</p>
                <form id="link-form" class="form-stack" style="margin-top:10px;">
                    <div class="form-row"><label>Platform</label><select id="lnk-prov">${providers.map(p => `<option value="${p.id}">${p.name}</option>`).join('')}</select></div>
                    <div class="form-row"><label>Handle or Email</label><input type="text" id="lnk-handle" class="input" required placeholder="e.g. @euler_dev or name@gmail.com"></div>
                    <div class="form-row"><label>Profile URL (optional)</label><input type="text" id="lnk-url" class="input" placeholder="https://github.com/username"></div>
                    <label class="checkbox-row"><input type="checkbox" id="lnk-pub" checked><span>Display on Public Operative Profile</span></label>
                    <button type="submit" class="btn btn-primary">Link Account</button>
                </form>
            </div>
            <div class="holo-panel panel-pad">
                <h4>Linked Social Profiles</h4>
                <div class="list-stack" style="margin-top:10px;">
                    ${providers.map(p => {
                        const existing = linkedMap.get(p.id);
                        return `<div class="row-item">
                            <div><strong>${p.name}</strong><div class="subtitle">${existing ? `${UI.esc(existing.handle)} (${existing.isPublic ? 'Public' : 'Private'})` : 'Not linked'}</div></div>
                            ${existing ? `<button type="button" class="btn btn-sm btn-danger lnk-unlink" data-p="${p.id}">Unlink</button>` : '<span class="badge">Unlinked</span>'}
                        </div>`;
                    }).join('')}
                </div>
            </div>
        `;
        document.getElementById('link-form').onsubmit = async (e) => {
            e.preventDefault();
            try {
                const res = await Api.linkAccount(
                    document.getElementById('lnk-prov').value,
                    document.getElementById('lnk-handle').value.trim(),
                    document.getElementById('lnk-url').value.trim(),
                    document.getElementById('lnk-pub').checked
                );
                setUser(res.user);
                UI.showToast('Account linked!', 'success');
                renderLinkedSlide();
            } catch (err) { UI.showToast(err.message, 'error'); }
        };
        document.querySelectorAll('.lnk-unlink').forEach(b => {
            b.onclick = async () => {
                try {
                    const res = await Api.unlinkAccount(b.getAttribute('data-p'));
                    setUser(res.user);
                    UI.showToast('Account unlinked.', 'success');
                    renderLinkedSlide();
                } catch (err) { UI.showToast(err.message, 'error'); }
            };
        });
    }

    // --- Slide 11: Profile ---
    function renderProfileSlide() {
        const u = state.user;
        if (!u) return;
        const pct = u.nextLevelXp > u.currentLevelXp
            ? Math.min(100, Math.round(((u.xp - u.currentLevelXp) / (u.nextLevelXp - u.currentLevelXp)) * 100))
            : 100;
        const mastery = u.mastery || {};
        const badges = new Set(u.badges || []);

        document.getElementById('profile-mount').innerHTML = `
            <div class="holo-panel panel-pad profile-banner" style="margin-bottom:16px;">
                <div class="avatar-lg">${UI.avatarSvg(u.avatarId)}</div>
                <div style="flex:1;min-width:220px;">
                    <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                        <h3 style="margin:0;">${UI.esc(u.username)}</h3>
                        <span class="badge">${UI.esc(u.rankTitle)} · Level ${u.level}</span>
                        <span class="badge mono">ID: ${UI.esc(u.id)}</span>
                    </div>
                    <div class="subtitle" style="margin:4px 0;">Joined ${UI.formatDate(u.createdAt)} · Solved: ${u.solvedCount}/30 · Streak: ${u.currentStreak}d (Best ${u.bestStreak}d) · Rooms Won: ${u.roomsWon}/${u.roomsPlayed}</div>
                    <div class="xp-bar"><div class="xp-bar-fill" style="width:${pct}%;"></div></div>
                    <small class="mono">${u.xp} XP (${u.nextLevelXp - u.xp} XP to Level ${u.level + 1})</small>
                </div>
            </div>
            <div class="two-col">
                <div class="holo-panel panel-pad form-stack">
                    <h4>Customize Dossier &amp; Avatar</h4>
                    <div class="form-row"><label>Bio</label><textarea id="prof-bio" class="input" rows="3" maxlength="240">${UI.esc(u.bio || '')}</textarea></div>
                    <div class="form-row"><label>Showcase Pinned Puzzle (#1–30)</label>
                        <select id="prof-pin"><option value="0">None</option>${(state.puzzles || []).map(p => `<option value="${p.id}" ${u.pinnedPuzzleId === p.id ? 'selected' : ''}>#${p.id} ${UI.esc(p.title)}</option>`).join('')}</select>
                    </div>
                    <div>
                        <small style="color:var(--ink-secondary);">Select Cosmic Avatar:</small>
                        <div class="avatar-picker" style="margin-top:6px;">
                            ${UI.AVATARS.map(av => `<button type="button" class="avatar-opt ${u.avatarId === av.id ? 'active' : ''}" data-av="${av.id}" title="${av.name}">${av.svg}</button>`).join('')}
                        </div>
                    </div>
                    <div class="form-row"><label>Or Upload Custom Image (PNG/JPG/WebP &le; 140 KB)</label><input type="file" id="prof-file" accept="image/png,image/jpeg,image/webp" class="input"></div>
                    <button type="button" class="btn btn-primary" id="prof-save-btn">Save Profile</button>
                </div>

                <div class="holo-panel panel-pad">
                    <h4>8-Category DSA Mastery</h4>
                    <div class="list-stack" style="margin:10px 0 14px;">
                        ${Object.keys(mastery).map(k => {
                            const m = mastery[k];
                            return `<div class="mastery-bar-row"><span style="min-width:95px;text-transform:capitalize;">${k}</span><div class="mastery-track"><div class="mastery-fill" style="width:${m.percent}%;"></div></div><span class="mono">${m.solved}/${m.total}</span></div>`;
                        }).join('')}
                    </div>
                    <h4>Badges</h4>
                    <div class="badge-grid" style="margin-top:8px;">
                        ${Object.keys(BADGE_INFO).map(bk => `<span class="badge-pill ${badges.has(bk) ? '' : 'locked'}">${badges.has(bk) ? '★' : '○'} ${BADGE_INFO[bk]}</span>`).join('')}
                    </div>
                    <h4 style="margin-top:14px;">Recent Activity</h4>
                    <div class="list-stack" style="margin-top:6px;max-height:150px;overflow:auto;">
                        ${(u.activity || []).slice().reverse().slice(0, 10).map(a => `<div class="row-item" style="padding:6px 8px;font-size:0.8rem;">${UI.esc(a)}</div>`).join('')}
                    </div>
                </div>
            </div>
        `;

        let pendingAvatar = u.avatarId;
        document.querySelectorAll('[data-av]').forEach(b => {
            b.onclick = () => {
                pendingAvatar = b.getAttribute('data-av');
                document.querySelectorAll('[data-av]').forEach(x => x.classList.remove('active'));
                b.classList.add('active');
            };
        });
        document.getElementById('prof-file').onchange = (e) => {
            const f = e.target.files && e.target.files[0];
            if (!f) return;
            if (f.size > 140 * 1024) { UI.showToast('Image must be under 140 KB.', 'error'); return; }
            const rd = new FileReader();
            rd.onload = () => { pendingAvatar = rd.result; UI.showToast('Image staged — click Save Profile.', 'success'); };
            rd.readAsDataURL(f);
        };
        document.getElementById('prof-save-btn').onclick = async () => {
            try {
                const res = await Api.updateProfile({
                    bio: document.getElementById('prof-bio').value,
                    avatarId: pendingAvatar,
                    pinnedPuzzleId: Number(document.getElementById('prof-pin').value) || 0
                });
                setUser(res.user);
                UI.showToast('Profile saved!', 'success');
                renderProfileSlide();
            } catch (err) { UI.showToast(err.message, 'error'); }
        };
    }

    // --- Slide 12: Friends & Random Profile Search ---
    async function renderFriendsSlide() {
        const mount = document.getElementById('friends-mount');
        mount.innerHTML = '<div class="subtitle">Loading social graph...</div>';
        try {
            const [fr, dir] = await Promise.all([Api.getFriends(), Api.searchUsers('')]);
            const userRow = (u, rightHtml) => `
                <div class="row-item">
                    <div style="display:flex;align-items:center;gap:8px;">
                        <button type="button" class="btn btn-sm fr-prof" data-uid="${UI.esc(u.id)}">${UI.esc(u.username)}</button>
                        <small class="mono subtitle">${UI.esc(u.id)} · L${u.level} · ${u.solvedCount}/30</small>
                    </div>
                    <div style="display:flex;gap:6px;">${rightHtml}</div>
                </div>
            `;
            mount.innerHTML = `
                <div class="holo-panel panel-pad">
                    <h4>Add Friend &amp; Search Random Operatives</h4>
                    <div style="display:flex;gap:8px;margin:10px 0;">
                        <input type="text" id="fr-add-input" class="input" placeholder="Enter Friend ID (AV-10002) or Username">
                        <button type="button" class="btn btn-primary btn-sm" id="fr-send-btn">Send Request</button>
                    </div>
                    <div class="form-row" style="margin-top:12px;">
                        <label>Search Any Profile (Trie Prefix Search)</label>
                        <input type="search" id="fr-search-input" class="input" placeholder="Type callsign prefix...">
                    </div>
                    <div id="fr-search-results" class="list-stack" style="margin-top:10px;">
                        ${(dir.users || []).map(u => userRow(u, `<button type="button" class="btn btn-sm fr-prof" data-uid="${UI.esc(u.id)}">Open Profile</button>`)).join('')}
                    </div>
                </div>

                <div class="holo-panel panel-pad">
                    <h4>Incoming Requests (${(fr.incoming || []).length})</h4>
                    <div class="list-stack" style="margin:8px 0 14px;">
                        ${(fr.incoming || []).map(u => userRow(u, `<button type="button" class="btn btn-primary btn-sm fr-acc" data-uid="${UI.esc(u.id)}">Accept</button><button type="button" class="btn btn-sm fr-dec" data-uid="${UI.esc(u.id)}">Decline</button>`)).join('') || '<div class="subtitle">No pending requests.</div>'}
                    </div>
                    <h4>Friends (${(fr.friends || []).length})</h4>
                    <div class="list-stack" style="margin:8px 0 14px;">
                        ${(fr.friends || []).map(u => userRow(u, `<button type="button" class="btn btn-sm btn-danger fr-rm" data-uid="${UI.esc(u.id)}">Remove</button>`)).join('') || '<div class="subtitle">No friends added yet.</div>'}
                    </div>
                    <h4>Mutual Connections (BFS Distance 2)</h4>
                    <div class="list-stack" style="margin-top:8px;">
                        ${(fr.suggestions || []).map(u => userRow(u, `<button type="button" class="btn btn-sm fr-quick-req" data-un="${UI.esc(u.username)}">Add</button>`)).join('') || '<div class="subtitle">Suggestions appear as your friend graph grows.</div>'}
                    </div>
                </div>
            `;

            const bindProfileClicks = (scope) => {
                scope.querySelectorAll('.fr-prof').forEach(b => { b.onclick = () => UI.openPublicProfile(b.getAttribute('data-uid')); });
            };
            bindProfileClicks(mount);

            document.getElementById('fr-send-btn').onclick = async () => {
                const target = document.getElementById('fr-add-input').value.trim();
                if (!target) return;
                try {
                    await Api.sendFriendRequest(target);
                    UI.showToast('Friend request sent!', 'success');
                    renderFriendsSlide();
                } catch (e) { UI.showToast(e.message, 'error'); }
            };
            document.getElementById('fr-search-input').oninput = async (e) => {
                const res = await Api.searchUsers(e.target.value.trim());
                const box = document.getElementById('fr-search-results');
                box.innerHTML = (res.users || []).map(u => userRow(u, `<button type="button" class="btn btn-sm fr-prof" data-uid="${UI.esc(u.id)}">Open Profile</button>`)).join('') || '<div class="subtitle">No matching operatives.</div>';
                bindProfileClicks(box);
            };
            mount.querySelectorAll('.fr-acc').forEach(b => b.onclick = async () => { await Api.respondFriendRequest(b.getAttribute('data-uid'), true); renderFriendsSlide(); });
            mount.querySelectorAll('.fr-dec').forEach(b => b.onclick = async () => { await Api.respondFriendRequest(b.getAttribute('data-uid'), false); renderFriendsSlide(); });
            mount.querySelectorAll('.fr-rm').forEach(b => b.onclick = async () => { await Api.removeFriend(b.getAttribute('data-uid')); renderFriendsSlide(); });
            mount.querySelectorAll('.fr-quick-req').forEach(b => b.onclick = async () => { await Api.sendFriendRequest(b.getAttribute('data-un')); renderFriendsSlide(); });
        } catch (err) {
            mount.innerHTML = `<div class="subtitle" style="color:var(--danger);">${UI.esc(err.message)}</div>`;
        }
    }

    // --- Slide 13: Scoreboard & Leaderboards ---
    async function renderLeaderboardSlide() {
        const mount = document.getElementById('leaderboard-mount');
        mount.innerHTML = '<div class="subtitle">Loading AVL Leaderboard &amp; Puzzle telemetry...</div>';
        try {
            const [sb, pzRes] = await Promise.all([Api.getScoreboard(), state.puzzles.length ? Promise.resolve({ puzzles: state.puzzles }) : Api.listPuzzles()]);
            const pzList = pzRes.puzzles || [];
            mount.innerHTML = `
                <div class="holo-panel panel-pad">
                    <h4>Global Operative Ranking (All Active Players)</h4>
                    <div class="list-stack" style="margin:10px 0 18px;max-height:280px;overflow:auto;">
                        ${(sb.global || []).map(row => `
                            <div class="row-item clickable lb-prof" data-uid="${UI.esc(row.userId)}">
                                <span><strong>#${row.rank}</strong> ${UI.esc(row.username)} <span class="badge">L${row.level}</span></span>
                                <span class="mono">${row.totalScore} pts · ${row.solvedCount}/30 · ${row.xp} XP</span>
                            </div>
                        `).join('') || '<div class="subtitle">No operatives have completed a puzzle yet.</div>'}
                    </div>
                    <h4>Your Personal Puzzle Scoreboard</h4>
                    <div class="list-stack" style="margin-top:8px;max-height:240px;overflow:auto;">
                        ${(sb.personal || []).map(r => `
                            <div class="row-item">
                                <span>#${r.puzzleId} ${UI.esc(r.title)} <span class="badge ${r.solved ? 'solved' : 'progress'}">${r.solved ? 'SOLVED' : 'ATTEMPTED'}</span></span>
                                <span class="mono">${r.attempts} att · ${r.bestTimeMs ? UI.formatMs(r.bestTimeMs) : '--'} · ${r.bestScore} pts</span>
                            </div>
                        `).join('') || '<div class="subtitle">No personal records yet.</div>'}
                    </div>
                </div>

                <div class="holo-panel panel-pad">
                    <h4>Per-Puzzle Leaderboard</h4>
                    <select id="lb-puzzle-select" style="margin:10px 0;">
                        ${(pzList.length ? pzList : Array.from({ length: 30 }, (_, i) => ({ id: i + 1, title: 'Puzzle #' + (i + 1) }))).map(p => `<option value="${p.id}">#${p.id} · ${UI.esc(p.title)}</option>`).join('')}
                    </select>
                    <div id="lb-puzzle-entries" class="list-stack"></div>
                </div>
            `;
            mount.querySelectorAll('.lb-prof').forEach(r => { r.onclick = () => UI.openPublicProfile(r.getAttribute('data-uid')); });
            const sel = document.getElementById('lb-puzzle-select');
            const loadPuzzleLb = async () => {
                const res = await Api.getPuzzleLeaderboard(Number(sel.value));
                const box = document.getElementById('lb-puzzle-entries');
                box.innerHTML = (res.entries || []).map(e => `
                    <div class="row-item clickable lb-prof" data-uid="${UI.esc(e.userId)}">
                        <span><strong>#${e.rank}</strong> ${UI.esc(e.username)}</span>
                        <span class="mono">${e.score} pts · ${UI.formatMs(e.bestTimeMs)} · ${e.attempts} att</span>
                    </div>
                `).join('') || '<div class="subtitle">No solves yet on this puzzle.</div>';
                box.querySelectorAll('.lb-prof').forEach(r => { r.onclick = () => UI.openPublicProfile(r.getAttribute('data-uid')); });
            };
            sel.onchange = loadPuzzleLb;
            await loadPuzzleLb();
        } catch (err) {
            mount.innerHTML = `<div class="subtitle" style="color:var(--danger);">${UI.esc(err.message)}</div>`;
        }
    }

    // --- Slide 14: DSA Telemetry ---
    async function renderDsaSlide() {
        const mount = document.getElementById('dsa-mount');
        try {
            const m = await Api.getDsaMetrics();
            const cards = [
                { name: 'CustomHashMap<UserId, User>', val: `${m.usersMapSize} entries`, sub: `${m.usersMapBuckets} buckets · Load factor ${m.usersMapLoadFactor} · O(1) avg lookup` },
                { name: 'CustomAVLTree<ScoreKey, UserId>', val: `${m.avlSize} ranked`, sub: `Balanced height h = ${m.avlHeight} · O(log n) global rank queries` },
                { name: 'CustomTrie (Operative & Puzzle Index)', val: `${m.trieWords} keys`, sub: `O(L + k) prefix search for friend lookup & puzzle filter` },
                { name: 'CustomGraph<UserId> (Social Network)', val: `${m.friendGraphVertices}V / ${m.friendGraphEdges}E`, sub: `Undirected adjacency list + BFS distance-2 mutual suggestions` },
                { name: 'CustomQueue & CustomMaxHeap (Rooms)', val: `${m.activeRooms} rooms`, sub: `O(1) circular skip-queue rotation & O(1) peak leading player` },
                { name: 'CustomDisjointSet, Stack, MinHeap & MergeSort', val: `${m.puzzlesIndexed} puzzles`, sub: `Zero java.util collections used for core algorithms & leaderboards` }
            ];
            mount.innerHTML = cards.map(c => `
                <div class="holo-panel panel-pad">
                    <span class="badge">LIVE DSA STRUCTURE</span>
                    <h4 style="margin:8px 0 4px;">${c.name}</h4>
                    <div class="val mono" style="font-size:1.5rem;font-weight:800;color:var(--accent);margin:6px 0;">${c.val}</div>
                    <p class="subtitle">${c.sub}</p>
                </div>
            `).join('');
        } catch (err) {
            mount.innerHTML = `<div class="subtitle" style="color:var(--danger);">${UI.esc(err.message)}</div>`;
        }
    }

    global.AlgoApp = {
        state,
        refreshMe,
        refreshLimitsPopover,
        refreshScoreboardPopover,
        onUnauthorized: () => {
            stopSoloTimer();
            global.AlgoMP.cleanupConnection();
            Api.clearToken();
            UI.showSlide('slide-auth');
        }
    };
})(window);
