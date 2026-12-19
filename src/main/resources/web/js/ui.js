/**
 * AlgoVerse UI Controller:
 * - Theme & accessibility settings applicator
 * - Top HUD (Profile hover+tap menu, expandable Playing Limit & Scoreboard popovers)
 * - Slide navigation with 3D warp streaks
 * - 8 Futuristic SVG Avatars
 * - 3-second countdown overlay
 * - Full-screen compliment celebration + canvas confetti
 * - Modal system & Public Profile inspector
 */
(function (global) {
    'use strict';

    const AVATARS = [
        { id: 'orb-1', name: 'Aether Pilot', bg: '#0ea5e9', svg: '<svg viewBox="0 0 64 64"><circle cx="32" cy="32" r="30" fill="#0ea5e9" opacity="0.22"/><circle cx="32" cy="32" r="22" fill="none" stroke="currentColor" stroke-width="2.5"/><path d="M20 34a12 12 0 0 1 24 0v6H20z" fill="currentColor" opacity="0.25"/><rect x="21" y="25" width="22" height="11" rx="5.5" fill="currentColor"/><circle cx="28" cy="30" r="1.8" fill="#fff"/><circle cx="36" cy="30" r="1.8" fill="#fff"/></svg>' },
        { id: 'orb-2', name: 'Nebula Core', bg: '#f97316', svg: '<svg viewBox="0 0 64 64"><polygon points="32,6 56,20 56,44 32,58 8,44 8,20" fill="currentColor" opacity="0.2" stroke="currentColor" stroke-width="2.5"/><circle cx="32" cy="32" r="9" fill="currentColor"/><ellipse cx="32" cy="32" rx="22" ry="8" fill="none" stroke="currentColor" stroke-width="2" transform="rotate(-25 32 32)"/></svg>' },
        { id: 'orb-3', name: 'Binary Nova', bg: '#8b5cf6', svg: '<svg viewBox="0 0 64 64"><circle cx="24" cy="30" r="11" fill="currentColor" opacity="0.8"/><circle cx="42" cy="36" r="8" fill="none" stroke="currentColor" stroke-width="2.5"/><path d="M12 48 Q32 14 52 48" fill="none" stroke="currentColor" stroke-width="2.2"/></svg>' },
        { id: 'orb-4', name: 'Quantum Node', bg: '#10b981', svg: '<svg viewBox="0 0 64 64"><circle cx="32" cy="14" r="5" fill="currentColor"/><circle cx="16" cy="46" r="5" fill="currentColor"/><circle cx="48" cy="46" r="5" fill="currentColor"/><path d="M32 14 L16 46 L48 46 Z" fill="none" stroke="currentColor" stroke-width="2.5"/><circle cx="32" cy="34" r="6" fill="currentColor" opacity="0.35"/></svg>' },
        { id: 'orb-5', name: 'Solaris Crest', bg: '#f59e0b', svg: '<svg viewBox="0 0 64 64"><circle cx="32" cy="32" r="12" fill="currentColor"/><path d="M32 8v8M32 48v8M8 32h8M48 32h8M15 15l6 6M43 43l6 6M49 15l-6 6M21 43l-6 6" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>' },
        { id: 'orb-6', name: 'Cyber Sentinel', bg: '#06b6d4', svg: '<svg viewBox="0 0 64 64"><path d="M32 8 L52 16 V34 C52 45 43 53 32 57 C21 53 12 45 12 34 V16 Z" fill="currentColor" opacity="0.2" stroke="currentColor" stroke-width="2.5"/><path d="M22 30h20M26 38h12" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>' },
        { id: 'orb-7', name: 'Sakura Pulsar', bg: '#ec4899', svg: '<svg viewBox="0 0 64 64"><circle cx="32" cy="32" r="6" fill="currentColor"/><ellipse cx="32" cy="32" rx="22" ry="9" fill="none" stroke="currentColor" stroke-width="2" transform="rotate(30 32 32)"/><ellipse cx="32" cy="32" rx="22" ry="9" fill="none" stroke="currentColor" stroke-width="2" transform="rotate(-30 32 32)"/><ellipse cx="32" cy="32" rx="22" ry="9" fill="none" stroke="currentColor" stroke-width="2" transform="rotate(90 32 32)"/></svg>' },
        { id: 'orb-8', name: 'Deep Graph', bg: '#6366f1', svg: '<svg viewBox="0 0 64 64"><rect x="14" y="14" width="14" height="14" rx="3" fill="currentColor"/><rect x="36" y="14" width="14" height="14" rx="3" fill="currentColor" opacity="0.55"/><rect x="14" y="36" width="14" height="14" rx="3" fill="currentColor" opacity="0.55"/><rect x="36" y="36" width="14" height="14" rx="3" fill="currentColor"/><path d="M28 21h8M21 28v8M43 28v8M28 43h8" stroke="currentColor" stroke-width="2.5"/></svg>' }
    ];

    const COMPLIMENTS = [
        { title: 'HYPER-OPTIMAL!', sub: 'Your algorithmic intuition locked straight onto the invariant.' },
        { title: 'ORBITAL PRECISION!', sub: 'Complexity crushed with aerospace efficiency.' },
        { title: 'QUANTUM LEAP!', sub: 'Zero wasted states — pure O(1) clarity!' },
        { title: 'NEXUS ARCHITECT!', sub: 'Levitin himself would salute that deduction.' },
        { title: 'STELLAR SOLVE!', sub: 'Fast execution, crisp reasoning, stellar telemetry!' }
    ];

    function esc(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function avatarSvg(avatarId) {
        if (typeof avatarId === 'string' && (
            avatarId.startsWith('data:image/png;base64,') ||
            avatarId.startsWith('data:image/jpeg;base64,') ||
            avatarId.startsWith('data:image/webp;base64,')
        )) {
            return `<img src="${esc(avatarId)}" alt="Operative Avatar">`;
        }
        const found = AVATARS.find(a => a.id === avatarId) || AVATARS[0];
        return found.svg;
    }

    function formatMs(ms) {
        const s = Math.max(0, Math.floor((ms || 0) / 1000));
        const m = Math.floor(s / 60);
        const rem = s % 60;
        return (m < 10 ? '0' : '') + m + ':' + (rem < 10 ? '0' : '') + rem;
    }

    function formatDate(iso) {
        if (!iso) return 'Today';
        try {
            const d = new Date(iso);
            if (isNaN(d.getTime())) return String(iso).slice(0, 10);
            return d.toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });
        } catch (e) {
            return String(iso).slice(0, 10);
        }
    }

    function showToast(message, type) {
        const stack = document.getElementById('toast-stack');
        if (!stack) return;
        const t = document.createElement('div');
        t.className = 'toast' + (type ? ' ' + type : '');
        t.textContent = message;
        stack.appendChild(t);
        setTimeout(() => {
            t.style.opacity = '0';
            t.style.transform = 'translateX(20px)';
            t.style.transition = 'all 0.25s ease';
            setTimeout(() => t.remove(), 260);
        }, 3200);
    }

    let currentSlide = 'slide-auth';
    function showSlide(slideId, skipWarp) {
        const slides = document.querySelectorAll('.slide');
        slides.forEach(s => s.classList.remove('active'));
        const target = document.getElementById(slideId);
        if (target) {
            target.classList.add('active');
            target.scrollTop = 0;
            currentSlide = slideId;
        }
        const isAuth = slideId === 'slide-auth';
        document.body.classList.toggle('no-hud', isAuth);

        const dock = document.getElementById('friends-dock-tab');
        if (dock) {
            dock.style.display = (!isAuth && slideId !== 'slide-play' && slideId !== 'slide-mp-play' && slideId !== 'slide-friends')
                ? 'flex' : 'none';
        }
        closeAllPopovers();
        if (!skipWarp && global.AlgoScene3D) {
            global.AlgoScene3D.triggerWarp();
        }
    }

    function closeAllPopovers() {
        document.querySelectorAll('.hud-popover').forEach(p => p.classList.add('hidden'));
        document.querySelectorAll('.hud-btn').forEach(b => b.classList.remove('active'));
        const profWrap = document.getElementById('profile-menu-wrap');
        if (profWrap) profWrap.classList.remove('open');
    }

    function applySettings(s) {
        const cfg = Object.assign({
            theme: 'aether',
            colorMode: 'light',
            compactHud: false,
            glowEnabled: true,
            highContrast: false,
            reducedMotion: false
        }, s || {});
        document.documentElement.setAttribute('data-theme', cfg.theme || 'aether');
        document.documentElement.setAttribute('data-mode', cfg.colorMode === 'dark' ? 'dark' : 'light');
        document.body.classList.toggle('compact-hud', !!cfg.compactHud);
        document.body.classList.toggle('no-glow', cfg.glowEnabled === false);
        document.body.classList.toggle('high-contrast', !!cfg.highContrast);
        document.body.classList.toggle('reduced-motion', !!cfg.reducedMotion);

        if (global.AlgoAudio) global.AlgoAudio.configure(cfg);
        if (global.AlgoScene3D) global.AlgoScene3D.configure(cfg);

        const eq = document.getElementById('hud-eq-bars');
        if (eq) eq.classList.toggle('paused', !!cfg.muted || cfg.musicEnabled === false);
    }

    function runCountdown(onComplete) {
        const overlay = document.getElementById('countdown-overlay');
        const numEl = document.getElementById('countdown-number');
        const subEl = document.getElementById('countdown-sub');
        if (!overlay || !numEl) {
            if (onComplete) onComplete();
            return;
        }
        overlay.classList.remove('hidden');
        let n = 3;
        const step = () => {
            if (n > 0) {
                numEl.textContent = String(n);
                if (subEl) subEl.textContent = 'INITIALIZING NEURAL LINK...';
                if (global.AlgoAudio) global.AlgoAudio.playCountdownTick(false);
                n--;
                setTimeout(step, 920);
            } else {
                numEl.textContent = 'GO!';
                if (subEl) subEl.textContent = 'TIMER ACTIVE';
                if (global.AlgoAudio) global.AlgoAudio.playCountdownTick(true);
                setTimeout(() => {
                    overlay.classList.add('hidden');
                    if (onComplete) onComplete();
                }, 480);
            }
        };
        step();
    }

    function showComplimentOverlay(payload, onContinue) {
        const overlay = document.getElementById('compliment-overlay');
        const titleEl = document.getElementById('compliment-title');
        const subEl = document.getElementById('compliment-sub');
        const statsEl = document.getElementById('compliment-stats');
        const btn = document.getElementById('compliment-continue-btn');
        if (!overlay) {
            if (onContinue) onContinue();
            return;
        }
        const opts = (typeof payload === 'string') ? { statsHtml: payload } : (payload || {});
        const pick = COMPLIMENTS[Math.floor(Math.random() * COMPLIMENTS.length)];
        if (titleEl) titleEl.textContent = opts.title || pick.title;
        if (subEl) subEl.textContent = opts.sub || pick.sub;
        if (statsEl) {
            statsEl.innerHTML = opts.statsHtml || '';
            statsEl.classList.add('hidden');
        }
        if (btn) btn.classList.add('hidden');
        overlay.classList.remove('hidden');
        launchConfetti();

        let revealed = false;
        const revealStats = () => {
            if (revealed) return;
            revealed = true;
            if (statsEl) statsEl.classList.remove('hidden');
            if (btn) {
                btn.classList.remove('hidden');
                btn.focus();
            }
        };
        const revealTimer = setTimeout(revealStats, 2000);
        overlay.onclick = (e) => {
            if (e.target !== btn) {
                clearTimeout(revealTimer);
                revealStats();
            }
        };

        let done = false;
        const finish = (e) => {
            if (e && e.stopPropagation) e.stopPropagation();
            if (done) return;
            done = true;
            clearTimeout(revealTimer);
            overlay.onclick = null;
            overlay.classList.add('hidden');
            if (onContinue) onContinue();
        };
        if (btn) btn.onclick = finish;
    }

    function launchConfetti() {
        const canvas = document.getElementById('confetti-canvas');
        if (!canvas) return;
        const c = canvas.getContext('2d');
        canvas.width = window.innerWidth;
        canvas.height = window.innerHeight;
        const colors = ['#0284c7', '#f97316', '#10b981', '#8b5cf6', '#ec4899', '#f59e0b'];
        const pieces = [];
        for (let i = 0; i < 110; i++) {
            pieces.push({
                x: Math.random() * canvas.width,
                y: -20 - Math.random() * canvas.height * 0.4,
                vx: (Math.random() - 0.5) * 6,
                vy: 3 + Math.random() * 5.5,
                w: 7 + Math.random() * 7,
                h: 4 + Math.random() * 5,
                rot: Math.random() * Math.PI,
                vr: (Math.random() - 0.5) * 0.25,
                color: colors[i % colors.length]
            });
        }
        let frames = 0;
        const anim = () => {
            if (frames > 170) {
                c.clearRect(0, 0, canvas.width, canvas.height);
                return;
            }
            frames++;
            c.clearRect(0, 0, canvas.width, canvas.height);
            pieces.forEach(p => {
                p.x += p.vx;
                p.y += p.vy;
                p.rot += p.vr;
                c.save();
                c.translate(p.x, p.y);
                c.rotate(p.rot);
                c.fillStyle = p.color;
                c.globalAlpha = Math.max(0, 1 - frames / 170);
                c.fillRect(-p.w / 2, -p.h / 2, p.w, p.h);
                c.restore();
            });
            requestAnimationFrame(anim);
        };
        requestAnimationFrame(anim);
    }

    function openModal(title, bodyHtml, wide) {
        const bd = document.getElementById('modal-backdrop');
        const box = document.getElementById('modal-box');
        const titleEl = document.getElementById('modal-title');
        const bodyEl = document.getElementById('modal-body');
        if (!bd || !box || !titleEl || !bodyEl) return;
        titleEl.textContent = title || '';
        bodyEl.innerHTML = bodyHtml || '';
        box.classList.toggle('wide', !!wide);
        bd.classList.remove('hidden');
    }

    function closeModal() {
        const bd = document.getElementById('modal-backdrop');
        if (bd) bd.classList.add('hidden');
    }

    async function openPublicProfile(idOrUsername) {
        try {
            const res = await global.AlgoApi.getPublicProfile(idOrUsername);
            const u = res.profile || res;
            const linked = (u.publicLinkedAccounts || []).map(a =>
                `<span class="badge">${esc(a.provider.toUpperCase())}: ${esc(a.handle)}</span>`
            ).join(' ');
            const badges = (u.badges || []).map(b => `<span class="badge solved">${esc(b)}</span>`).join(' ');
            const recent = (u.recentHistory || []).slice(0, 8).map(s =>
                `<div class="row-item"><span>#${s.puzzleId} ${esc(s.puzzleTitle)} <small class="badge">${esc(s.mode || 'SOLO')}</small></span><span class="mono">${formatMs(s.timeMs)} · ${s.score} pts</span></div>`
            ).join('') || '<div class="subtitle">No solves recorded yet.</div>';

            const fStatus = u.friendshipStatus || 'NONE';
            let friendBtn = '';
            if (fStatus === 'FRIEND') {
                friendBtn = `<button class="btn btn-sm" disabled>Friends</button>`;
            } else if (fStatus === 'OUTGOING') {
                friendBtn = `<button class="btn btn-sm" disabled>Request Pending</button>`;
            } else if (fStatus === 'INCOMING') {
                friendBtn = `<button class="btn btn-primary btn-sm" id="modal-accept-friend-btn">Accept Request</button>`;
            } else if (fStatus === 'NONE') {
                friendBtn = `<button class="btn btn-primary btn-sm" id="modal-add-friend-btn">Send Friend Request</button>`;
            }

            openModal('Operative Profile · ' + u.username, `
                <div class="profile-banner" style="padding:14px;background:var(--bg-elevated);border-radius:12px;">
                    <div class="avatar-lg">${avatarSvg(u.avatarId)}</div>
                    <div style="flex:1;min-width:180px;">
                        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                            <h3 style="margin:0;">${esc(u.username)}</h3>
                            <span class="badge">${esc(u.rankTitle || 'Cadet')} · LVL ${u.level || 1}</span>
                            ${u.online ? `<span class="badge solved">ONLINE</span>` : ''}
                            ${u.globalRank > 0 ? `<span class="badge medium">Global Rank #${u.globalRank}</span>` : ''}
                        </div>
                        <p style="margin:6px 0;color:var(--ink-secondary);font-size:0.86rem;">${esc(u.bio || 'Exploring algorithmic puzzles in deep space.')}</p>
                        <div style="font-size:0.78rem;color:var(--ink-muted);" class="mono">ID: ${esc(u.id)} · Joined ${formatDate(u.createdAt)} · XP: ${u.xp || 0} · Score: ${u.totalScore || 0} · Solved: ${u.solvedCount || 0}/30 · Rooms Won: ${u.roomsWon || 0}/${u.roomsPlayed || 0} · Streak: ${u.currentStreak || 0}</div>
                    </div>
                    <div>${friendBtn}</div>
                </div>
                <div style="margin-top:14px;">
                    <strong>Public Linked Accounts</strong>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:6px;">${linked || '<span class="subtitle">No public linked accounts.</span>'}</div>
                </div>
                <div style="margin-top:12px;">
                    <strong>Earned Badges</strong>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:6px;">${badges || '<span class="subtitle">No badges unlocked yet.</span>'}</div>
                </div>
                <div style="margin-top:12px;">
                    <strong>Recent Solve Telemetry</strong>
                    <div class="list-stack" style="margin-top:6px;">${recent}</div>
                </div>
            `, true);

            const addBtn = document.getElementById('modal-add-friend-btn');
            if (addBtn) {
                addBtn.onclick = async () => {
                    try {
                        await global.AlgoApi.sendFriendRequest(u.username);
                        addBtn.textContent = 'Request Pending';
                        addBtn.disabled = true;
                        showToast('Friend request sent to ' + u.username, 'success');
                    } catch (e) {
                        showToast(e.message, 'error');
                    }
                };
            }
            const accBtn = document.getElementById('modal-accept-friend-btn');
            if (accBtn) {
                accBtn.onclick = async () => {
                    try {
                        await global.AlgoApi.respondFriendRequest(u.id, true);
                        accBtn.textContent = 'Friends';
                        accBtn.disabled = true;
                        showToast('You are now friends with ' + u.username, 'success');
                    } catch (e) {
                        showToast(e.message, 'error');
                    }
                };
            }
        } catch (err) {
            showToast(err.message || 'Could not load profile', 'error');
        }
    }

    function initHudMenus() {
        const profWrap = document.getElementById('profile-menu-wrap');
        const profTrigger = document.getElementById('profile-trigger-btn');
        let hoverCloseTimer = null;

        if (profWrap && profTrigger) {
            profWrap.addEventListener('mouseenter', () => {
                if (hoverCloseTimer) clearTimeout(hoverCloseTimer);
                profWrap.classList.add('open');
            });
            profWrap.addEventListener('mouseleave', () => {
                hoverCloseTimer = setTimeout(() => profWrap.classList.remove('open'), 180);
            });
            profTrigger.addEventListener('click', (e) => {
                e.stopPropagation();
                const wasOpen = profWrap.classList.contains('open');
                closeAllPopovers();
                if (!wasOpen) profWrap.classList.add('open');
            });
        }

        const setupPopover = (btnId, popId, onOpen) => {
            const btn = document.getElementById(btnId);
            const pop = document.getElementById(popId);
            if (!btn || !pop) return;
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const wasHidden = pop.classList.contains('hidden');
                closeAllPopovers();
                if (wasHidden) {
                    pop.classList.remove('hidden');
                    btn.classList.add('active');
                    if (onOpen) onOpen();
                }
            });
        };

        setupPopover('btn-hud-limits', 'popover-limits', () => {
            if (global.AlgoApp && global.AlgoApp.refreshLimitsPopover) {
                global.AlgoApp.refreshLimitsPopover();
            }
        });
        setupPopover('btn-hud-scoreboard', 'popover-scoreboard', () => {
            if (global.AlgoApp && global.AlgoApp.refreshScoreboardPopover) {
                global.AlgoApp.refreshScoreboardPopover();
            }
        });

        document.addEventListener('click', (e) => {
            if (e.target && e.target.closest && (e.target.closest('.hud-expand-wrap') || e.target.closest('.profile-menu-wrap'))) {
                return;
            }
            closeAllPopovers();
        });

        const modalClose = document.getElementById('modal-close-btn');
        const modalBackdrop = document.getElementById('modal-backdrop');
        if (modalClose) modalClose.onclick = closeModal;
        if (modalBackdrop) {
            modalBackdrop.addEventListener('click', (e) => {
                if (e.target === modalBackdrop) closeModal();
            });
        }
    }

    function bindTiltCards() {
        document.addEventListener('pointermove', (e) => {
            if (document.body.classList.contains('reduced-motion')) return;
            const user = global.AlgoApp && global.AlgoApp.state && global.AlgoApp.state.user;
            if (user && user.settings && user.settings.cardTiltEnabled === false) return;
            const card = e.target && e.target.closest ? e.target.closest('.tilt-card') : null;
            if (!card) return;
            const r = card.getBoundingClientRect();
            const px = (e.clientX - r.left) / Math.max(1, r.width) - 0.5;
            const py = (e.clientY - r.top) / Math.max(1, r.height) - 0.5;
            card.style.transform = `perspective(700px) rotateX(${(-py * 7).toFixed(2)}deg) rotateY(${(px * 8).toFixed(2)}deg) translateY(-2px)`;
        });
        document.addEventListener('pointerout', (e) => {
            const card = e.target && e.target.closest ? e.target.closest('.tilt-card') : null;
            if (card && !card.contains(e.relatedTarget)) {
                card.style.transform = '';
            }
        });
    }

    global.AlgoUI = {
        AVATARS,
        esc,
        avatarSvg,
        formatMs,
        formatDate,
        showToast,
        showSlide,
        getCurrentSlide: () => currentSlide,
        closeAllPopovers,
        applySettings,
        runCountdown,
        showComplimentOverlay,
        launchConfetti,
        openModal,
        closeModal,
        openPublicProfile,
        initHudMenus,
        bindTiltCards
    };
})(window);
