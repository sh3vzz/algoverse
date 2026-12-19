/**
 * AlgoVerse Multiplayer Competitive Room Controller (`window.AlgoMP`).
 * Handles Open non-friend rooms, Create/Join room, real-time SSE synchronization,
 * host-locked match start, 3s launch countdown, skip queue, heavy-penalty withdraw,
 * live leading operative sidebar, and end-of-match celebration podium.
 */
(function (global) {
    'use strict';

    const Api = global.AlgoApi;
    const UI = global.AlgoUI;

    let currentRoom = null;
    let sseSource = null;
    let timerInterval = null;
    let mountedPuzzleId = null;
    let mountedInstance = null;
    let announcedFirstWinner = null;
    let celebratedCompletedCode = null;
    let selectedCustomIds = [];
    let catalogCache = [];

    function init() {
        const refreshBtn = document.getElementById('mp-refresh-open-btn');
        if (refreshBtn) refreshBtn.onclick = loadOpenRooms;

        const joinBtn = document.getElementById('mp-join-btn');
        if (joinBtn) joinBtn.onclick = handleJoinByCode;

        const selMode = document.getElementById('mp-sel-mode');
        if (selMode) {
            selMode.onchange = () => {
                const wrap = document.getElementById('mp-custom-picker-wrap');
                if (wrap) wrap.classList.toggle('hidden', selMode.value !== 'CUSTOM');
                if (selMode.value === 'CUSTOM') renderCustomPicker();
            };
        }

        const createForm = document.getElementById('mp-create-form');
        if (createForm) createForm.onsubmit = handleCreateRoom;

        const copyBtn = document.getElementById('lobby-copy-code-btn');
        if (copyBtn) {
            copyBtn.onclick = () => {
                if (!currentRoom) return;
                if (navigator.clipboard && navigator.clipboard.writeText) {
                    navigator.clipboard.writeText(currentRoom.code).catch(() => {});
                }
                UI.showToast('Room code copied: ' + currentRoom.code, 'success');
            };
        }

        const readyBtn = document.getElementById('lobby-ready-btn');
        if (readyBtn) readyBtn.onclick = async () => {
            if (!currentRoom) return;
            try {
                const res = await Api.toggleReady(currentRoom.code);
                onRoomState(res.room);
            } catch (e) { UI.showToast(e.message, 'error'); }
        };

        const startBtn = document.getElementById('lobby-start-btn');
        if (startBtn) startBtn.onclick = async () => {
            if (!currentRoom) return;
            try {
                const res = await Api.startRoom(currentRoom.code);
                onRoomState(res.room);
            } catch (e) { UI.showToast(e.message, 'error'); }
        };

        const leaveBtn = document.getElementById('lobby-leave-btn');
        if (leaveBtn) leaveBtn.onclick = leaveRoom;

        const bindChat = (formId, inputId) => {
            const f = document.getElementById(formId);
            const inp = document.getElementById(inputId);
            if (!f || !inp) return;
            f.onsubmit = async (e) => {
                e.preventDefault();
                if (!currentRoom) return;
                const txt = inp.value.trim();
                if (!txt) return;
                inp.value = '';
                try {
                    const res = await Api.sendChat(currentRoom.code, txt);
                    onRoomState(res.room);
                } catch (err) { UI.showToast(err.message, 'error'); }
            };
        };
        bindChat('lobby-chat-form', 'lobby-chat-input');
        bindChat('mp-play-chat-form', 'mp-play-chat-input');

        const hintBtn = document.getElementById('mp-hint-btn');
        if (hintBtn) hintBtn.onclick = handleMpHint;

        const skipBtn = document.getElementById('mp-skip-btn');
        if (skipBtn) skipBtn.onclick = async () => {
            if (!currentRoom) return;
            try {
                const res = await Api.roomSkip(currentRoom.code);
                mountedPuzzleId = null;
                onRoomState(res.room);
                UI.showToast('Puzzle moved to end of your queue.', 'success');
            } catch (e) { UI.showToast(e.message, 'error'); }
        };

        const withdrawBtn = document.getElementById('mp-withdraw-btn');
        if (withdrawBtn) withdrawBtn.onclick = handleWithdrawClick;
    }

    async function openHub(puzzles) {
        if (puzzles && puzzles.length) catalogCache = puzzles;
        cleanupConnection();
        UI.showSlide('slide-mp-hub');
        if (global.AlgoAudio) global.AlgoAudio.playTrack('default');
        await loadOpenRooms();
        renderCustomPicker();
    }

    async function loadOpenRooms() {
        const list = document.getElementById('mp-open-rooms');
        if (!list) return;
        list.innerHTML = '<div class="subtitle">Scanning orbital channels...</div>';
        try {
            const res = await Api.getOpenRooms();
            const rooms = res.rooms || [];
            if (!rooms.length) {
                list.innerHTML = '<div class="subtitle">No open non-friend rooms right now. Create one or enter a room code!</div>';
                return;
            }
            list.innerHTML = rooms.map(r => `
                <div class="row-item">
                    <div>
                        <strong>${UI.esc(r.name)}</strong>
                        <span class="badge mono">${UI.esc(r.code)}</span>
                        <div class="subtitle">Host: ${UI.esc(r.creatorUsername)} · ${UI.esc(r.difficultyFilter)} · ${r.targetWinCount} puzzles · ${r.playerCount}/${r.maxPlayers} players</div>
                    </div>
                    <button type="button" class="btn btn-primary btn-sm mp-quick-join" data-code="${UI.esc(r.code)}">Join</button>
                </div>
            `).join('');
            list.querySelectorAll('.mp-quick-join').forEach(b => {
                b.onclick = () => joinRoomCode(b.getAttribute('data-code'));
            });
        } catch (e) {
            list.innerHTML = `<div class="subtitle" style="color:var(--danger);">${UI.esc(e.message)}</div>`;
        }
    }

    async function renderCustomPicker() {
        const box = document.getElementById('mp-custom-picker');
        if (!box) return;
        if (!catalogCache.length) {
            try {
                const res = await Api.listPuzzles();
                catalogCache = res.puzzles || [];
            } catch (e) { return; }
        }
        box.innerHTML = catalogCache.map(p => {
            const on = selectedCustomIds.includes(p.id);
            return `<button type="button" class="chip ${on ? 'active' : ''}" data-cpid="${p.id}">#${p.id} ${UI.esc(p.title)}</button>`;
        }).join('');
        box.querySelectorAll('[data-cpid]').forEach(ch => {
            ch.onclick = () => {
                const id = Number(ch.getAttribute('data-cpid'));
                const i = selectedCustomIds.indexOf(id);
                if (i >= 0) selectedCustomIds.splice(i, 1); else selectedCustomIds.push(id);
                renderCustomPicker();
            };
        });
    }

    async function handleCreateRoom(e) {
        e.preventDefault();
        const mode = document.getElementById('mp-sel-mode').value;
        const cfg = {
            name: document.getElementById('mp-room-name').value.trim(),
            puzzleSelectionMode: mode,
            difficultyFilter: document.getElementById('mp-diff-filter').value,
            targetWinCount: Number(document.getElementById('mp-win-count').value) || 3,
            maxPlayers: Number(document.getElementById('mp-max-players').value) || 4,
            validityMinutes: Number(document.getElementById('mp-validity-min').value) || 15,
            isPublic: document.getElementById('mp-public').checked,
            allowHints: document.getElementById('mp-allow-hints').checked
        };
        if (mode === 'CUSTOM') {
            cfg.puzzleIds = selectedCustomIds.slice();
            if (!cfg.puzzleIds.length) {
                UI.showToast('Pick at least 1 puzzle for Custom selection.', 'error');
                return;
            }
        }
        try {
            const res = await Api.createRoom(cfg);
            enterRoom(res.room);
        } catch (err) {
            UI.showToast(err.message, 'error');
        }
    }

    async function handleJoinByCode() {
        const inp = document.getElementById('mp-join-code');
        const code = (inp ? inp.value : '').trim().toUpperCase();
        if (!code) {
            UI.showToast('Enter a room code first.', 'error');
            return;
        }
        await joinRoomCode(code);
    }

    async function joinRoomCode(code) {
        try {
            const res = await Api.joinRoom(code);
            enterRoom(res.room);
        } catch (err) {
            UI.showToast(err.message, 'error');
        }
    }

    function enterRoom(room) {
        currentRoom = room;
        mountedPuzzleId = null;
        announcedFirstWinner = null;
        celebratedCompletedCode = null;
        connectSse(room.code);
        onRoomState(room);
    }

    function connectSse(code) {
        cleanupConnection(false);
        sseSource = Api.openRoomStream(code, onRoomState, () => {
            // Reconnect handled natively by EventSource while slide active
        });
        timerInterval = setInterval(updateRoomClock, 1000);
    }

    function cleanupConnection(clearRoomObj) {
        if (sseSource) {
            sseSource.close();
            sseSource = null;
        }
        if (timerInterval) {
            clearInterval(timerInterval);
            timerInterval = null;
        }
        if (clearRoomObj !== false) {
            currentRoom = null;
            mountedPuzzleId = null;
            mountedInstance = null;
        }
    }

    async function leaveRoom() {
        const code = currentRoom && currentRoom.code;
        cleanupConnection();
        if (code) {
            try { await Api.leaveRoom(code); } catch (e) {}
        }
        await openHub(catalogCache);
    }

    function updateRoomClock() {
        if (!currentRoom) return;
        const el = document.getElementById('mp-room-timer');
        if (!el) return;
        const rem = Math.max(0, (currentRoom.expiresAt || 0) - Date.now());
        el.textContent = UI.formatMs(rem);
    }

    function onRoomState(room) {
        if (!room) return;
        const prevStatus = currentRoom ? currentRoom.status : null;
        currentRoom = room;

        if (room.status === 'WAITING') {
            if (UI.getCurrentSlide() !== 'slide-mp-lobby') UI.showSlide('slide-mp-lobby');
            if (global.AlgoAudio) global.AlgoAudio.playTrack('default');
            renderLobby(room);
            return;
        }

        if (room.status === 'IN_PROGRESS') {
            const enterMatch = () => {
                if (UI.getCurrentSlide() !== 'slide-mp-play') UI.showSlide('slide-mp-play');
                if (global.AlgoAudio) global.AlgoAudio.playTrack('competitive', 'Competitive Arena · ' + room.name);
                renderActiveMatch(room);
            };
            if (prevStatus === 'WAITING' && room.countdownEndsAt && room.countdownEndsAt > Date.now() + 300) {
                UI.runCountdown(enterMatch);
            } else {
                enterMatch();
            }
            return;
        }

        if (room.status === 'COMPLETED' || room.status === 'EXPIRED') {
            renderActiveMatch(room);
            if (celebratedCompletedCode !== room.code) {
                celebratedCompletedCode = room.code;
                showCompletionModal(room);
                if (global.AlgoApp && global.AlgoApp.refreshMe) {
                    global.AlgoApp.refreshMe();
                }
            }
        }
    }

    function renderLobby(room) {
        const myId = global.AlgoApp && global.AlgoApp.state && global.AlgoApp.state.user ? global.AlgoApp.state.user.id : '';
        const isHost = room.creatorId === myId;
        document.getElementById('lobby-title').textContent = `${room.name} [${room.code}]`;
        document.getElementById('lobby-meta').textContent =
            `Host: ${room.creatorUsername} · ${room.puzzleSelectionMode} (${room.difficultyFilter}) · ${room.targetWinCount} puzzles to win · ${room.allowHints ? 'Hints Allowed' : 'No Hints'} · Joining locks on Start`;

        const startBtn = document.getElementById('lobby-start-btn');
        if (startBtn) {
            startBtn.classList.toggle('hidden', !isHost);
            startBtn.disabled = (room.players || []).length < 2;
        }

        const playersEl = document.getElementById('lobby-players');
        playersEl.innerHTML = (room.players || []).map(p => `
            <div class="row-item">
                <div style="display:flex;align-items:center;gap:10px;">
                    <span class="avatar-ring" style="width:32px;height:32px;">${UI.avatarSvg(p.avatarId)}</span>
                    <button type="button" class="btn btn-sm mp-prof-link" data-uid="${UI.esc(p.userId)}" style="padding:3px 9px;">${UI.esc(p.username)}</button>
                    <span class="badge">L${p.level}</span>
                    ${p.userId === room.creatorId ? '<span class="badge medium">HOST</span>' : ''}
                    <span class="badge ${p.ready ? 'solved' : ''}">${p.ready ? 'READY' : 'WAITING'}</span>
                </div>
                ${isHost && p.userId !== myId ? `<button type="button" class="btn btn-sm btn-danger mp-kick-btn" data-uid="${UI.esc(p.userId)}">Kick</button>` : ''}
            </div>
        `).join('');

        playersEl.querySelectorAll('.mp-prof-link').forEach(b => {
            b.onclick = () => UI.openPublicProfile(b.getAttribute('data-uid'));
        });
        playersEl.querySelectorAll('.mp-kick-btn').forEach(b => {
            b.onclick = async () => {
                try {
                    const res = await Api.kickPlayer(room.code, b.getAttribute('data-uid'));
                    onRoomState(res.room);
                } catch (e) { UI.showToast(e.message, 'error'); }
            };
        });

        const pzEl = document.getElementById('lobby-puzzles');
        pzEl.innerHTML = (room.puzzleIds || []).map((pid, idx) => {
            const meta = catalogCache.find(x => x.id === pid);
            return `<div class="row-item"><span>#${idx + 1}: Puzzle #${pid} ${meta ? '· ' + UI.esc(meta.title) : ''}</span><span class="badge ${meta ? meta.difficulty.toLowerCase() : ''}">${meta ? meta.difficulty : ''}</span></div>`;
        }).join('');

        renderChat('lobby-chat-box', room.chat);
    }

    function renderActiveMatch(room) {
        document.getElementById('mp-play-room-name').textContent = room.name;
        document.getElementById('mp-play-code').textContent = room.code;
        updateRoomClock();

        if (room.winnerUsername && announcedFirstWinner !== room.code + ':' + room.winnerUsername) {
            announcedFirstWinner = room.code + ':' + room.winnerUsername;
            UI.showToast('🏆 ' + room.winnerUsername + ' claimed 1st place!', 'success');
        }

        // Leader sidebar banner
        const leaderNameEl = document.getElementById('mp-leader-name');
        const leaderStatsEl = document.getElementById('mp-leader-stats');
        if (leaderNameEl) leaderNameEl.textContent = room.leaderUsername || 'Waiting...';
        if (leaderStatsEl) {
            leaderStatsEl.textContent = `${room.leaderSolvedCount || 0}/${room.targetWinCount} solved · ${room.leaderScore || 0} pts`;
        }

        // Standings list (clickable for public profiles)
        const stEl = document.getElementById('mp-standings-list');
        if (stEl) {
            stEl.innerHTML = (room.players || []).map(p => `
                <div class="row-item">
                    <button type="button" class="btn btn-sm mp-stand-prof" data-uid="${UI.esc(p.userId)}" style="padding:3px 8px;">${UI.esc(p.username)}</button>
                    <span class="mono" style="font-size:0.78rem;">${p.solvedCount}/${room.targetWinCount} · ${p.roomScore}pt · <span class="badge">${UI.esc(p.status)}</span></span>
                </div>
            `).join('');
            stEl.querySelectorAll('.mp-stand-prof').forEach(b => {
                b.onclick = () => UI.openPublicProfile(b.getAttribute('data-uid'));
            });
        }

        renderChat('mp-play-chat', room.chat);

        const self = room.self;
        if (!self) return;

        // Queue pills
        const qStrip = document.getElementById('mp-queue-strip');
        if (qStrip) {
            const solvedPills = (self.solvedIds || []).map(pid => `<span class="queue-pill solved">#${pid} ✓</span>`);
            const pendPills = (self.pendingQueue || []).map((pid, idx) => {
                const isSkipped = self.skippedIds && self.skippedIds[String(pid)] > 0;
                return `<span class="queue-pill ${idx === 0 ? 'active' : (isSkipped ? 'skipped' : '')}">#${pid}${idx === 0 ? ' (NOW)' : (isSkipped ? ' (Skipped)' : '')}</span>`;
            });
            qStrip.innerHTML = solvedPills.concat(pendPills).join('');
        }

        const hintBtn = document.getElementById('mp-hint-btn');
        const skipBtn = document.getElementById('mp-skip-btn');
        const withdrawBtn = document.getElementById('mp-withdraw-btn');
        const isPlaying = room.status === 'IN_PROGRESS' && self.status === 'PLAYING';
        if (hintBtn) {
            hintBtn.classList.toggle('hidden', !room.allowHints || !isPlaying);
            hintBtn.textContent = `Hint (${self.freeHintsRemaining ?? 3} Free)`;
        }
        if (skipBtn) skipBtn.disabled = !isPlaying;
        if (withdrawBtn) {
            withdrawBtn.disabled = !isPlaying;
            withdrawBtn.title = self.canWithdraw
                ? 'Withdraw with -250 XP & -50 CR penalty'
                : 'Skip an uncompleted puzzle first; withdraw unlocks once you reach skipped puzzles at the end.';
        }

        renderHintDrawer('mp-hint-drawer', self.revealedHints || []);

        const mountEl = document.getElementById('mp-puzzle-mount');
        if (!mountEl) return;

        if (self.status === 'FINISHED') {
            if (mountedPuzzleId !== 'FINISHED') {
                mountedPuzzleId = 'FINISHED';
                mountEl.innerHTML = `
                    <div style="text-align:center;padding:28px 12px;">
                        <span class="badge solved">ALL PUZZLES COMPLETED!</span>
                        <h3 style="margin:10px 0;">Finish Time: ${UI.formatMs(self.totalTimeMs)}</h3>
                        <p class="subtitle">${room.winnerUsername ? `1st Place Winner: <strong>${UI.esc(room.winnerUsername)}</strong>. ` : ''}Waiting for remaining operatives to conclude...</p>
                    </div>
                `;
            }
            return;
        }
        if (self.status === 'WITHDRAWN') {
            if (mountedPuzzleId !== 'WITHDRAWN') {
                mountedPuzzleId = 'WITHDRAWN';
                mountEl.innerHTML = `
                    <div style="text-align:center;padding:28px 12px;">
                        <span class="badge hard">WITHDRAWN FROM MATCH</span>
                        <p class="subtitle" style="margin-top:8px;">Penalty applied: ${self.xpDelta} XP, ${self.creditsDelta} CR.</p>
                    </div>
                `;
            }
            return;
        }

        const puzzle = self.activePuzzle;
        if (puzzle && mountedPuzzleId !== puzzle.id) {
            mountedPuzzleId = puzzle.id;
            mountedInstance = global.AlgoPuzzles.mount({
                mount: mountEl,
                puzzle,
                data: puzzle.data || {},
                savedState: null,
                actionState: self.actionState || {},
                mode: 'room',
                onAction: (payload) => Api.roomAction(room.code, payload),
                onSubmit: async (submission) => {
                    const res = await Api.roomSubmit(room.code, submission);
                    if (res.correct) {
                        if (global.AlgoAudio) global.AlgoAudio.playSuccess();
                        UI.showToast(`Solved! +${res.puzzleScore} pts (+${res.xpGained} XP)`, 'success');
                        mountedPuzzleId = null;
                        onRoomState(res.room);
                    }
                    return res;
                },
                onChange: () => {}
            });
        }
    }

    async function handleMpHint() {
        if (!currentRoom) return;
        try {
            const res = await Api.roomHint(currentRoom.code, false);
            if (res.requiresPayment) {
                const label = res.isSolution ? 'Full Algorithm Solution' : 'Strategy Hint #4';
                UI.openModal('Unlock Paid Hint', `
                    <p>You have used all 3 free hints on this puzzle.</p>
                    <p>Unlock <strong>${label}</strong> for <strong class="mono">${res.cost} CR</strong>? (Your balance: <strong class="mono">${res.credits} CR</strong>)</p>
                    <div style="display:flex;gap:8px;margin-top:12px;">
                        <button type="button" class="btn btn-primary" id="mp-confirm-paid-hint">Spend ${res.cost} CR</button>
                    </div>
                `);
                document.getElementById('mp-confirm-paid-hint').onclick = async () => {
                    try {
                        const paid = await Api.roomHint(currentRoom.code, true);
                        UI.closeModal();
                        if (global.AlgoAudio) global.AlgoAudio.playHint();
                        renderHintDrawer('mp-hint-drawer', paid.revealedHints || []);
                    } catch (err) { UI.showToast(err.message, 'error'); }
                };
                return;
            }
            if (global.AlgoAudio) global.AlgoAudio.playHint();
            renderHintDrawer('mp-hint-drawer', res.revealedHints || []);
        } catch (err) {
            UI.showToast(err.message, 'error');
        }
    }

    function handleWithdrawClick() {
        if (!currentRoom || !currentRoom.self) return;
        if (!currentRoom.self.canWithdraw) {
            UI.showToast('Skip any uncompleted puzzle to retry it at the end before Withdraw unlocks!', 'error');
            return;
        }
        UI.openModal('Confirm Match Withdrawal', `
            <div class="puzzle-prompt-box" style="border-color:var(--danger);">
                <strong>Heavy Penalty Warning:</strong>
                <p style="margin:6px 0 0;">Withdrawing forfeits this match and deducts up to <strong class="mono">-250 XP</strong>, <strong class="mono">-50 CR</strong>, resets your daily win streak, and lowers room standing.</p>
            </div>
            <div style="display:flex;gap:10px;margin-top:14px;">
                <button type="button" class="btn btn-danger" id="mp-confirm-withdraw-btn">Confirm Withdraw</button>
            </div>
        `);
        document.getElementById('mp-confirm-withdraw-btn').onclick = async () => {
            try {
                const res = await Api.roomWithdraw(currentRoom.code);
                UI.closeModal();
                onRoomState(res.room);
                if (global.AlgoApp && global.AlgoApp.refreshMe) global.AlgoApp.refreshMe();
            } catch (err) { UI.showToast(err.message, 'error'); }
        };
    }

    function showCompletionModal(room) {
        UI.launchConfetti();
        if (global.AlgoAudio) global.AlgoAudio.playSuccess();
        const rows = (room.players || []).slice().sort((a, b) => (a.placement || 99) - (b.placement || 99)).map(p => `
            <div class="row-item">
                <span><strong>#${p.placement || '-'}</strong> ${UI.esc(p.username)} <span class="badge">${UI.esc(p.status)}</span></span>
                <span class="mono">${p.solvedCount}/${room.targetWinCount} · ${p.roomScore} pts · ${p.totalTimeMs ? UI.formatMs(p.totalTimeMs) : '--'} (${p.xpDelta >= 0 ? '+' : ''}${p.xpDelta} XP)</span>
            </div>
        `).join('');
        UI.openModal('Match Concluded · ' + room.name, `
            <div style="text-align:center;margin-bottom:14px;">
                <span class="badge solved">CHAMPION PODIUM</span>
                <h2 style="margin:8px 0;">${room.winnerUsername ? '🏆 Winner: ' + UI.esc(room.winnerUsername) : 'Match Ended'}</h2>
                ${room.winnerTimeMs ? `<div class="mono subtitle">Winning Time: ${UI.formatMs(room.winnerTimeMs)}</div>` : ''}
            </div>
            <div class="list-stack">${rows}</div>
            <div style="display:flex;gap:10px;justify-content:center;flex-wrap:wrap;margin-top:16px;">
                <button type="button" class="btn btn-primary" id="mp-rematch-btn">Create Rematch Room</button>
                <button type="button" class="btn" id="mp-back-hub-btn">Return to Arena Hub</button>
            </div>
        `, true);
        document.getElementById('mp-rematch-btn').onclick = async () => {
            try {
                const res = await Api.rematchRoom(room.code);
                UI.closeModal();
                enterRoom(res.room);
            } catch (err) { UI.showToast(err.message, 'error'); }
        };
        document.getElementById('mp-back-hub-btn').onclick = () => {
            UI.closeModal();
            openHub(catalogCache);
        };
    }

    function renderHintDrawer(drawerId, items) {
        const el = document.getElementById(drawerId);
        if (!el) return;
        if (!items || !items.length) {
            el.classList.add('hidden');
            el.innerHTML = '';
            return;
        }
        el.classList.remove('hidden');
        el.innerHTML = items.map(h => `
            <div class="hint-card">
                <strong>${h.isSolution ? 'Full Algorithm Solution' : `Hint #${h.index + 1}`}:</strong>
                <span> ${UI.esc(h.text)}</span>
            </div>
        `).join('');
    }

    function renderChat(boxId, messages) {
        const el = document.getElementById(boxId);
        if (!el) return;
        el.innerHTML = (messages || []).map(m => `
            <div style="margin-bottom:4px;font-size:0.8rem;${m.system ? 'color:var(--accent);font-style:italic;' : ''}">
                <strong>${UI.esc(m.username)}:</strong> ${UI.esc(m.text)}
            </div>
        `).join('');
        el.scrollTop = el.scrollHeight;
    }

    global.AlgoMP = {
        init,
        openHub,
        cleanupConnection
    };
})(window);
