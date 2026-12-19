'use strict';

/**
 * AlgoVerse Vercel Serverless Backend (zero external npm dependencies).
 * Serves all REST API routes on `https://versealgo.vercel.app/api/*` backed by Upstash Redis.
 * The pure Java 17 + 12 custom DSA implementation remains intact in `src/main/java/` for IntelliJ/local use.
 */
const Store = require('./_store');
const Puzzles = require('./_puzzles');

const PLANS = [
    { id: 'CADET', displayName: 'Orbital Cadet', dailyLimit: 10, creditCost: 0, description: 'Standard 10 daily puzzle runs.' },
    { id: 'EXPLORER', displayName: 'Starlight Explorer', dailyLimit: 25, creditCost: 80, description: 'Expanded 25 daily puzzle runs.' },
    { id: 'VOYAGER', displayName: 'Nebula Voyager', dailyLimit: 60, creditCost: 180, description: 'High-capacity 60 daily puzzle runs.' },
    { id: 'QUANTUM', displayName: 'Quantum Unlimited', dailyLimit: -1, creditCost: 350, description: 'Unlimited daily puzzle runs.' }
];
const PLAN_MAP = new Map(PLANS.map((p, idx) => [p.id, { ...p, ord: idx }]));
const VALID_PROVIDERS = new Set(['google', 'github', 'linkedin', 'x', 'discord', 'instagram']);
const STRATEGY_KEYS = ['invariants', 'decrease', 'divide', 'dp', 'transform', 'graph', 'greedy', 'analysis'];
const VALID_THEMES = new Set(['aether', 'helios', 'cryo', 'hyperion', 'sakura', 'obsidian']);
const VALID_QUALITIES = new Set(['LOW', 'MEDIUM', 'HIGH', 'ULTRA']);
const USERNAME_RE = /^[A-Za-z0-9_-]{3,20}$/;

function defaultSettings() {
    return {
        masterVolume: 0.80, musicVolume: 0.45, sfxVolume: 0.75, muted: false, musicEnabled: true, sfxEnabled: true,
        sensitivity: 1.00, invertOrbit: false, zoomSensitivity: 1.00,
        graphicsQuality: 'HIGH', particleDensity: 1.00, glowEnabled: true, cardTiltEnabled: true, reducedMotion: false, showFps: false,
        theme: 'aether', colorMode: 'light',
        hintNudgeSeconds: 0, showStrategyTags: true, highContrast: false, compactHud: false
    };
}

function sanitizeSettings(m) {
    const d = defaultSettings();
    if (!m || typeof m !== 'object') return d;
    const clamp = (v, min, max, def) => {
        const n = Number(v);
        return Number.isFinite(n) ? Math.max(min, Math.min(max, n)) : def;
    };
    const bool = (v, def) => (typeof v === 'boolean' ? v : def);
    const th = String(m.theme || d.theme).trim().toLowerCase();
    const q = String(m.graphicsQuality || d.graphicsQuality).trim().toUpperCase();
    const cm = String(m.colorMode || d.colorMode).trim().toLowerCase();
    return {
        masterVolume: clamp(m.masterVolume, 0, 1, d.masterVolume),
        musicVolume: clamp(m.musicVolume, 0, 1, d.musicVolume),
        sfxVolume: clamp(m.sfxVolume, 0, 1, d.sfxVolume),
        muted: bool(m.muted, d.muted),
        musicEnabled: bool(m.musicEnabled, d.musicEnabled),
        sfxEnabled: bool(m.sfxEnabled, d.sfxEnabled),
        sensitivity: clamp(m.sensitivity, 0.25, 2.5, d.sensitivity),
        invertOrbit: bool(m.invertOrbit, d.invertOrbit),
        zoomSensitivity: clamp(m.zoomSensitivity, 0.25, 2.5, d.zoomSensitivity),
        graphicsQuality: VALID_QUALITIES.has(q) ? q : 'HIGH',
        particleDensity: clamp(m.particleDensity, 0.2, 1.5, d.particleDensity),
        glowEnabled: bool(m.glowEnabled, d.glowEnabled),
        cardTiltEnabled: bool(m.cardTiltEnabled, d.cardTiltEnabled),
        reducedMotion: bool(m.reducedMotion, d.reducedMotion),
        showFps: bool(m.showFps, d.showFps),
        theme: VALID_THEMES.has(th) ? th : 'aether',
        colorMode: cm === 'dark' ? 'dark' : 'light',
        hintNudgeSeconds: Math.max(0, Math.min(300, Math.trunc(Number(m.hintNudgeSeconds) || 0))),
        showStrategyTags: bool(m.showStrategyTags, d.showStrategyTags),
        highContrast: bool(m.highContrast, d.highContrast),
        compactHud: bool(m.compactHud, d.compactHud)
    };
}

function getPlan(tier) {
    return PLAN_MAP.get(String(tier || 'CADET').toUpperCase()) || PLAN_MAP.get('CADET');
}
function todayStr() {
    return new Date().toISOString().slice(0, 10);
}
function millisUntilMidnight() {
    const now = new Date();
    const next = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate() + 1));
    return Math.max(0, next.getTime() - now.getTime());
}
function getLevel(xp) {
    return 1 + Math.floor(Math.sqrt(Math.max(0, Number(xp) || 0) / 100));
}
function xpForLevel(lvl) {
    const l = Math.max(1, lvl) - 1;
    return l * l * 100;
}
function getRankTitle(lvl) {
    if (lvl >= 19) return 'Quantum Architect';
    if (lvl >= 14) return 'Flight Director';
    if (lvl >= 10) return 'Commander';
    if (lvl >= 7) return 'Pilot';
    if (lvl >= 5) return 'Astrogator';
    if (lvl >= 3) return 'Navigator';
    if (lvl >= 2) return 'Scout';
    return 'Cadet';
}
function normalizeUser(u) {
    u.bio = u.bio ?? 'Exploring algorithmic puzzles across deep space.';
    u.avatarId = u.avatarId || 'orb-1';
    u.xp = Number(u.xp) || 0;
    u.credits = typeof u.credits === 'number' ? u.credits : 150;
    u.planTier = getPlan(u.planTier).id;
    u.attemptsUsedToday = Number(u.attemptsUsedToday) || 0;
    u.lastAttemptDate = u.lastAttemptDate || todayStr();
    u.currentStreak = Number(u.currentStreak) || 0;
    u.bestStreak = Number(u.bestStreak) || 0;
    u.lastSolveDate = u.lastSolveDate || '';
    u.roomsPlayed = Number(u.roomsPlayed) || 0;
    u.roomsWon = Number(u.roomsWon) || 0;
    u.roomsWithdrawn = Number(u.roomsWithdrawn) || 0;
    u.pinnedPuzzleId = Number(u.pinnedPuzzleId) || 0;
    u.firstLinkRewarded = !!u.firstLinkRewarded;
    u.settings = sanitizeSettings(u.settings);
    u.linkedAccounts = u.linkedAccounts && typeof u.linkedAccounts === 'object' ? u.linkedAccounts : {};
    u.puzzleRecords = u.puzzleRecords && typeof u.puzzleRecords === 'object' ? u.puzzleRecords : {};
    u.savedGames = u.savedGames && typeof u.savedGames === 'object' ? u.savedGames : {};
    u.incomingRequests = Array.isArray(u.incomingRequests) ? u.incomingRequests : [];
    u.outgoingRequests = Array.isArray(u.outgoingRequests) ? u.outgoingRequests : [];
    u.history = Array.isArray(u.history) ? u.history : [];
    u.activity = Array.isArray(u.activity) ? u.activity : [];
    u.badges = Array.isArray(u.badges) ? u.badges : [];
    return u;
}
function pushActivity(u, msg) {
    u.activity.push(msg);
    if (u.activity.length > 30) u.activity.splice(0, u.activity.length - 30);
}
function syncDailyLimit(u) {
    const today = todayStr();
    if (u.lastAttemptDate !== today) {
        u.attemptsUsedToday = 0;
        u.lastAttemptDate = today;
    }
}
function getSolvedCount(u) {
    let c = 0;
    for (const k of Object.keys(u.puzzleRecords)) if (u.puzzleRecords[k] && u.puzzleRecords[k].solved) c++;
    return c;
}
function getTotalScore(u) {
    let sum = 0;
    for (const k of Object.keys(u.puzzleRecords)) sum += Number((u.puzzleRecords[k] && u.puzzleRecords[k].bestScore) || 0);
    return sum;
}
function getTotalAttempts(u) {
    let sum = 0;
    for (const k of Object.keys(u.puzzleRecords)) sum += Number((u.puzzleRecords[k] && u.puzzleRecords[k].attempts) || 0);
    return sum;
}
function hasPlayedAny(u) {
    return getTotalAttempts(u) > 0 || u.history.length > 0 || getSolvedCount(u) > 0;
}
function computeGlobalRank(store, target) {
    if (!hasPlayedAny(target)) return 0;
    const tScore = getTotalScore(target);
    let greater = 0;
    for (const raw of store.users) {
        const u = normalizeUser(raw);
        if (!hasPlayedAny(u) || u.id === target.id) continue;
        const sc = getTotalScore(u);
        if (sc > tScore || (sc === tScore && u.xp > target.xp) || (sc === tScore && u.xp === target.xp && u.id < target.id)) {
            greater++;
        }
    }
    return greater + 1;
}
function hasEdge(store, a, b) {
    return store.friendEdges.some(([x, y]) => (x === a && y === b) || (x === b && y === a));
}
function addEdge(store, a, b) {
    if (a === b || hasEdge(store, a, b)) return;
    store.friendEdges.push([a, b]);
}
function removeEdge(store, a, b) {
    store.friendEdges = store.friendEdges.filter(([x, y]) => !((x === a && y === b) || (x === b && y === a)));
}
function getNeighbors(store, uid) {
    const out = [];
    for (const [x, y] of store.friendEdges) {
        if (x === uid) out.push(y);
        else if (y === uid) out.push(x);
    }
    return out;
}
function findUser(store, q) {
    if (!q) return null;
    const t = String(q).trim();
    const up = t.toUpperCase(), lo = t.toLowerCase();
    for (const raw of store.users) {
        if (raw.id === up || raw.id === t || String(raw.username).toLowerCase() === lo) return normalizeUser(raw);
    }
    return null;
}
function computeMastery(u) {
    const counts = {};
    for (const k of STRATEGY_KEYS) counts[k] = { solved: 0, total: 0 };
    for (const meta of Puzzles.getAllMetas()) {
        if (!counts[meta.strategyKey]) continue;
        counts[meta.strategyKey].total++;
        const rec = u.puzzleRecords[String(meta.id)];
        if (rec && rec.solved) counts[meta.strategyKey].solved++;
    }
    const out = {};
    for (const k of STRATEGY_KEYS) {
        const { solved, total } = counts[k];
        out[k] = { solved, total, percent: total === 0 ? 0 : Math.round((solved * 100) / total) };
    }
    return out;
}
function addBadge(u, id) {
    if (u.badges.includes(id)) return false;
    u.badges.push(id);
    return true;
}
function evaluateBadges(u) {
    const newly = [];
    const solved = getSolvedCount(u);
    if (solved >= 1 && addBadge(u, 'first_launch')) newly.push('first_launch');
    if (solved >= 10 && addBadge(u, 'explorer_10')) newly.push('explorer_10');
    if (solved >= 30 && addBadge(u, 'grandmaster_30')) newly.push('grandmaster_30');
    if (u.roomsWon >= 1 && addBadge(u, 'room_champion')) newly.push('room_champion');
    if (Object.keys(u.linkedAccounts).length > 0 && addBadge(u, 'social_link')) newly.push('social_link');
    if (u.currentStreak >= 3 && addBadge(u, 'streak_3')) newly.push('streak_3');
    let easy = true, med = true, hard = true, purist = false;
    for (let id = 1; id <= 30; id++) {
        const rec = u.puzzleRecords[String(id)];
        const ok = !!(rec && rec.solved);
        if (ok && (rec.hintsUsedBest || 0) === 0) purist = true;
        if (id <= 10 && !ok) easy = false;
        else if (id <= 20 && !ok) med = false;
        else if (id <= 30 && !ok) hard = false;
    }
    if (purist && addBadge(u, 'purist')) newly.push('purist');
    if (easy && addBadge(u, 'easy_clear')) newly.push('easy_clear');
    if (med && addBadge(u, 'medium_clear')) newly.push('medium_clear');
    if (hard && addBadge(u, 'hard_clear')) newly.push('hard_clear');
    return newly;
}
function updateStreak(u) {
    const today = todayStr();
    const yest = new Date(Date.now() - 86400000).toISOString().slice(0, 10);
    if (u.lastSolveDate === today) {
        if (u.currentStreak === 0) u.currentStreak = 1;
    } else if (u.lastSolveDate === yest) {
        u.currentStreak += 1;
        u.lastSolveDate = today;
    } else {
        u.currentStreak = 1;
        u.lastSolveDate = today;
    }
    if (u.currentStreak > u.bestStreak) u.bestStreak = u.currentStreak;
}
function buildBaseProfile(store, u) {
    const lvl = getLevel(u.xp);
    return {
        id: u.id, username: u.username, bio: u.bio, avatarId: u.avatarId,
        xp: u.xp, level: lvl, rankTitle: getRankTitle(lvl),
        currentLevelXp: xpForLevel(lvl), nextLevelXp: xpForLevel(lvl + 1),
        createdAt: u.createdAt, lastSeenAt: u.lastSeenAt,
        online: (Date.now() - (u.lastSeenAt || 0)) < 120000,
        solvedCount: getSolvedCount(u), totalScore: getTotalScore(u),
        globalRank: computeGlobalRank(store, u),
        roomsPlayed: u.roomsPlayed, roomsWon: u.roomsWon, roomsWithdrawn: u.roomsWithdrawn,
        currentStreak: u.currentStreak, bestStreak: u.bestStreak,
        pinnedPuzzleId: u.pinnedPuzzleId, badges: u.badges, mastery: computeMastery(u)
    };
}
function toPrivateDto(store, u) {
    syncDailyLimit(u);
    const plan = getPlan(u.planTier);
    return {
        ...buildBaseProfile(store, u),
        credits: u.credits, planTier: plan.id, planDisplayName: plan.displayName,
        dailyLimit: plan.dailyLimit, attemptsUsedToday: u.attemptsUsedToday,
        attemptsLeftToday: plan.dailyLimit < 0 ? -1 : Math.max(0, plan.dailyLimit - u.attemptsUsedToday),
        resetInMs: millisUntilMidnight(),
        settings: u.settings,
        linkedAccounts: Object.values(u.linkedAccounts),
        savedGameIds: Object.keys(u.savedGames).map(Number),
        incomingRequestsCount: u.incomingRequests.length,
        outgoingRequestsCount: u.outgoingRequests.length,
        activity: u.activity
    };
}
function toPublicDto(store, target, viewer) {
    let status = 'NONE';
    if (viewer) {
        if (viewer.id === target.id) status = 'SELF';
        else if (hasEdge(store, viewer.id, target.id)) status = 'FRIEND';
        else if (viewer.outgoingRequests.includes(target.id)) status = 'OUTGOING';
        else if (viewer.incomingRequests.includes(target.id)) status = 'INCOMING';
    }
    return {
        ...buildBaseProfile(store, target),
        publicLinkedAccounts: Object.values(target.linkedAccounts).filter((a) => a && a.isPublic !== false),
        recentHistory: target.history.slice(-10).reverse(),
        friendshipStatus: status
    };
}
function compactUser(u, status) {
    return {
        id: u.id, username: u.username, avatarId: u.avatarId,
        level: getLevel(u.xp), rankTitle: getRankTitle(getLevel(u.xp)),
        xp: u.xp, solvedCount: getSolvedCount(u),
        online: (Date.now() - (u.lastSeenAt || 0)) < 120000,
        friendshipStatus: status
    };
}
function isValidAvatar(av) {
    if (/^orb-[1-8]$/.test(av)) return true;
    return av.length <= 155000 && (av.startsWith('data:image/png;base64,') || av.startsWith('data:image/jpeg;base64,') || av.startsWith('data:image/webp;base64,'));
}
function revealedHintItems(meta, indices) {
    return (indices || [])
        .filter((i) => i >= 0 && i < (meta.hints || []).length)
        .map((i) => ({ index: i, text: meta.hints[i], isSolution: i === 4 }));
}
function computeRelativeScore(store, player, meta, elapsedMs, optimal, freeH, paidH, solRev) {
    let otherSumSec = 0, otherBestMs = Infinity, otherCount = 0, fasterThan = 0, rank = 1;
    for (const raw of store.users) {
        if (raw.id === player.id) continue;
        const rec = raw.puzzleRecords && raw.puzzleRecords[String(meta.id)];
        if (rec && rec.solved && typeof rec.bestTimeMs === 'number' && rec.bestTimeMs > 0) {
            otherCount++;
            otherSumSec += rec.bestTimeMs / 1000;
            if (rec.bestTimeMs < otherBestMs) otherBestMs = rec.bestTimeMs;
            if (rec.bestTimeMs < elapsedMs) rank++;
            else fasterThan++;
        }
    }
    const userSec = Math.max(1, elapsedMs / 1000);
    const refAvgSec = otherCount > 0 ? otherSumSec / otherCount : meta.parTimeSeconds;
    const base = meta.difficulty === 'HARD' ? 1000 : (meta.difficulty === 'MEDIUM' ? 750 : 500);
    const speedRatio = Math.max(0.30, Math.min(2.50, refAvgSec / userSec));
    const speedBonus = Math.round(base * 0.60 * speedRatio);
    const isNewRecord = otherCount > 0 && elapsedMs < otherBestMs;
    const recordBonus = isNewRecord ? 250 : 0;
    const efficiencyBonus = optimal ? 150 : 0;
    const hintPenalty = freeH * 25 + paidH * 80;
    const score = solRev ? 100 : Math.max(100, base + speedBonus + recordBonus + efficiencyBonus - hintPenalty);
    const percentileFaster = otherCount === 0 ? 100 : Math.round((fasterThan * 100) / otherCount);
    return { score, baseScore: base, speedBonus, recordBonus, efficiencyBonus, hintPenalty, isNewRecord, rankOnPuzzle: rank, totalSolvers: otherCount + 1, percentileFaster };
}
function pickCompliment(c, optimal) {
    if (c.isNewRecord) return 'WARP-SPEED RECORD! New Fastest Solver!';
    if (c.percentileFaster >= 85 && optimal) return 'QUANTUM GENIUS! Blazingly Optimal!';
    if (c.percentileFaster >= 60) return 'STELLAR EXECUTION! Outpaced the Fleet!';
    if (optimal) return 'FLAWLESS ALGORITHM! Optimal Complexity!';
    return 'MISSION COMPLETE! Puzzle Conquered!';
}

// --- Room Helpers ---
function sysMsg(text) {
    return { id: 'SYS-' + Date.now() + '-' + Math.random().toString(36).slice(2, 6), userId: 'SYSTEM', username: 'Arena System', text, timestamp: Date.now(), system: true };
}
function pushChat(room, msg) {
    room.chat = Array.isArray(room.chat) ? room.chat : [];
    room.chat.push(msg);
    if (room.chat.length > 60) room.chat.splice(0, room.chat.length - 60);
}
function initRoomPuzzle(rp, startedAt) {
    const pid = rp.pendingQueue.length ? rp.pendingQueue[0] : null;
    rp.currentPuzzleFreeHints = 0;
    rp.currentPuzzlePaidHints = 0;
    rp.currentPuzzleRevealedHints = [];
    rp.currentPuzzleSolutionRevealed = false;
    rp.currentPuzzleStartedAt = startedAt;
    rp.currentPuzzleActionState = pid ? Puzzles.startActionState(pid) : {};
}
function canWithdraw(rp, roomStatus) {
    if (roomStatus !== 'IN_PROGRESS' || rp.status !== 'PLAYING' || !rp.pendingQueue.length) return false;
    const cur = rp.pendingQueue[0];
    if ((rp.skippedIds[String(cur)] || 0) >= 1) return true;
    if (rp.pendingQueue.length === 1 && Object.keys(rp.skippedIds).length > 0) return true;
    return rp.pendingQueue.every((pid) => (rp.skippedIds[String(pid)] || 0) >= 1);
}
function rankRoomPlayers(players) {
    return players.slice().sort((a, b) => {
        const sa = a.status === 'FINISHED' ? 0 : (a.status === 'PLAYING' ? 1 : 2);
        const sb = b.status === 'FINISHED' ? 0 : (b.status === 'PLAYING' ? 1 : 2);
        if (sa !== sb) return sa - sb;
        if (sa === 0 && a.totalTimeMs !== b.totalTimeMs) return a.totalTimeMs - b.totalTimeMs;
        if (sa !== 0 && a.solvedIds.length !== b.solvedIds.length) return b.solvedIds.length - a.solvedIds.length;
        if (a.roomScore !== b.roomScore) return b.roomScore - a.roomScore;
        return a.joinedAt - b.joinedAt;
    });
}
function finalizeRoom(store, room) {
    if (room.status === 'COMPLETED') return;
    room.status = 'COMPLETED';
    room.completedAt = Date.now();
    const ranked = rankRoomPlayers(room.players);
    ranked.forEach((rp, idx) => {
        rp.placement = idx + 1;
        if (rp.status === 'WITHDRAWN') return;
        const u = findUser(store, rp.userId);
        if (!u) return;
        u.roomsPlayed++;
        let xpR = 0, crR = 0;
        if (rp.status === 'FINISHED') {
            if (rp.placement === 1) {
                xpR = 300; crR = 120; u.roomsWon++;
                if (!room.winnerId) { room.winnerId = u.id; room.winnerUsername = u.username; room.winnerTimeMs = rp.totalTimeMs; }
            } else if (rp.placement === 2) { xpR = 150; crR = 60; }
            else if (rp.placement === 3) { xpR = 90; crR = 35; }
            else { xpR = 50; crR = 20; }
        } else if (rp.solvedIds.length > 0) {
            xpR = 30 * rp.solvedIds.length; crR = 10 * rp.solvedIds.length;
            if (idx === 0 && !room.winnerId) { room.winnerId = u.id; room.winnerUsername = u.username; room.winnerTimeMs = Math.max(1000, Date.now() - room.countdownEndsAt); u.roomsWon++; }
        }
        u.xp += xpR; u.credits += crR;
        rp.xpDelta = (rp.xpDelta || 0) + xpR; rp.creditsDelta = (rp.creditsDelta || 0) + crR;
        pushActivity(u, `Finished #${rp.placement} in Room ${room.code} (+${xpR} XP)`);
        evaluateBadges(u);
    });
    pushChat(room, sysMsg(`Match concluded! Winner: ${room.winnerUsername || 'No Winner'}`));
}
function checkRoomExpiryAndDone(store, room) {
    const now = Date.now();
    if (room.status === 'WAITING' && now >= room.expiresAt) {
        room.status = 'EXPIRED';
        pushChat(room, sysMsg('Room validity duration expired.'));
        return true;
    }
    if (room.status === 'IN_PROGRESS') {
        if (now >= room.expiresAt || room.players.every((p) => p.status !== 'PLAYING')) {
            finalizeRoom(store, room);
            return true;
        }
    }
    return false;
}
function buildRoomDto(room, viewerId) {
    const leadSorted = room.players.slice().sort((a, b) => {
        const wa = a.status === 'WITHDRAWN', wb = b.status === 'WITHDRAWN';
        if (wa !== wb) return wa ? 1 : -1;
        const fa = a.status === 'FINISHED', fb = b.status === 'FINISHED';
        if (fa !== fb) return fa ? -1 : 1;
        if (fa && fb && a.totalTimeMs !== b.totalTimeMs) return a.totalTimeMs - b.totalTimeMs;
        if (a.solvedIds.length !== b.solvedIds.length) return b.solvedIds.length - a.solvedIds.length;
        if (a.roomScore !== b.roomScore) return b.roomScore - a.roomScore;
        return a.joinedAt - b.joinedAt;
    });
    const leader = leadSorted[0] || null;
    const pubPlayer = (p) => ({
        userId: p.userId, username: p.username, avatarId: p.avatarId, level: p.level, ready: !!p.ready, status: p.status,
        solvedCount: p.solvedIds.length, targetWinCount: room.targetWinCount, solvedIds: p.solvedIds,
        currentPuzzleId: p.pendingQueue.length ? p.pendingQueue[0] : null, pendingQueue: p.pendingQueue,
        skippedIds: p.skippedIds, roomScore: p.roomScore, totalTimeMs: p.totalTimeMs, finishedAt: p.finishedAt,
        placement: p.placement || 0, xpDelta: p.xpDelta || 0, creditsDelta: p.creditsDelta || 0,
        canWithdraw: canWithdraw(p, room.status)
    });
    const selfP = viewerId ? room.players.find((p) => p.userId === viewerId) : null;
    let selfDto;
    if (selfP) {
        selfDto = pubPlayer(selfP);
        const curPid = selfP.pendingQueue.length ? selfP.pendingQueue[0] : null;
        if (curPid && room.status === 'IN_PROGRESS') {
            const meta = Puzzles.getMeta(curPid);
            if (meta) {
                selfDto.activePuzzle = Puzzles.toDetail(meta);
                selfDto.revealedHints = revealedHintItems(meta, selfP.currentPuzzleRevealedHints);
            }
            selfDto.freeHintsRemaining = Math.max(0, 3 - (selfP.currentPuzzleFreeHints || 0));
            selfDto.actionState = Puzzles.sanitizeActionState(curPid, selfP.currentPuzzleActionState);
        }
    }
    return {
        code: room.code, name: room.name, creatorId: room.creatorId, creatorUsername: room.creatorUsername,
        status: room.status, createdAt: room.createdAt, expiresAt: room.expiresAt, validityMinutes: room.validityMinutes,
        startedAt: room.startedAt || 0, countdownEndsAt: room.countdownEndsAt || 0, completedAt: room.completedAt || 0,
        puzzleSelectionMode: room.puzzleSelectionMode, difficultyFilter: room.difficultyFilter,
        targetWinCount: room.targetWinCount, maxPlayers: room.maxPlayers, isPublic: room.isPublic, allowHints: room.allowHints,
        puzzleIds: room.puzzleIds, winnerId: room.winnerId || null, winnerUsername: room.winnerUsername || null, winnerTimeMs: room.winnerTimeMs || 0,
        leaderId: leader ? leader.userId : null, leaderUsername: leader ? leader.username : null,
        leaderSolvedCount: leader ? leader.solvedIds.length : 0, leaderScore: leader ? leader.roomScore : 0,
        players: room.players.map(pubPlayer),
        ...(selfDto ? { self: selfDto } : {}),
        chat: room.chat || []
    };
}

// --- HTTP Helpers ---
function httpErr(status, code, message) {
    const e = new Error(message);
    e.status = status; e.code = code;
    return e;
}
function sendJson(res, status, payload) {
    res.statusCode = status;
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
    res.setHeader('Cache-Control', 'no-store');
    res.end(JSON.stringify(payload));
}
async function readBody(req) {
    if (req.body && typeof req.body === 'object') return req.body;
    if (typeof req.body === 'string') return req.body.trim() ? JSON.parse(req.body) : {};
    const chunks = [];
    for await (const c of req) chunks.push(c);
    const raw = Buffer.concat(chunks).toString('utf8');
    return raw.trim() ? JSON.parse(raw) : {};
}
function getToken(req, urlObj) {
    const auth = req.headers.authorization || req.headers.Authorization || '';
    if (auth.startsWith('Bearer ')) return auth.slice(7).trim();
    return urlObj.searchParams.get('token') || '';
}
function parsePuzzleId(s) {
    const id = parseInt(String(s).trim(), 10);
    const meta = Puzzles.getMeta(id);
    if (!meta) throw httpErr(404, 'PUZZLE_NOT_FOUND', 'Puzzle #' + s + ' does not exist.');
    return meta;
}

module.exports = async (req, res) => {
    res.setHeader('Access-Control-Allow-Origin', '*');
    res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PUT, DELETE, OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Authorization, Content-Type');

    const method = String(req.method || 'GET').toUpperCase();
    if (method === 'OPTIONS') {
        res.statusCode = 204;
        res.end();
        return;
    }

    const urlObj = new URL(req.url || '/', 'https://versealgo.vercel.app');
    const path = urlObj.pathname.replace(/\/+$/, '') || '/';

    try {
        // Public routes
        if ((method === 'GET' || method === 'HEAD') && path === '/api/health') {
            if (method === 'HEAD') { res.statusCode = 200; res.end(); return; }
            return sendJson(res, 200, { status: 'ok', service: 'AlgoVerse', mode: 'vercel-serverless', cloudSync: Store.CLOUD_ENABLED, timestamp: Date.now() });
        }
        if (method === 'GET' && path === '/api/plans') {
            return sendJson(res, 200, { plans: PLANS.map(({ ord, ...rest }) => rest) });
        }

        const store = await Store.loadStore();

        if (method === 'GET' && path === '/api/dsa/metrics') {
            const rooms = await Store.loadRooms();
            return sendJson(res, 200, {
                usersMapSize: store.users.length,
                usersMapBuckets: Math.max(16, 1 << Math.ceil(Math.log2(Math.max(16, store.users.length * 2)))),
                usersMapLoadFactor: Math.round((store.users.length / Math.max(16, store.users.length * 1.5)) * 1000) / 1000,
                trieWords: store.users.length * 2,
                avlSize: store.users.filter((u) => hasPlayedAny(normalizeUser(u))).length,
                avlHeight: Math.max(0, Math.ceil(Math.log2(store.users.length + 1))),
                friendGraphVertices: store.users.length,
                friendGraphEdges: store.friendEdges.length,
                activeRooms: Object.keys(rooms).length,
                puzzlesIndexed: 30
            });
        }

        if (method === 'POST' && path === '/api/auth/register') {
            const body = await readBody(req);
            const username = String(body.username || '').trim();
            const password = String(body.password || '');
            if (!USERNAME_RE.test(username)) throw httpErr(400, 'INVALID_USERNAME', "Username must be 3-20 characters (letters, digits, '_' or '-').");
            if (password.length < 6 || password.length > 128) throw httpErr(400, 'INVALID_PASSWORD', 'Password must be between 6 and 128 characters.');
            if (findUser(store, username)) throw httpErr(409, 'USERNAME_TAKEN', 'That username is already registered.');
            const id = 'AV-' + store.nextUserSeq++;
            const salt = Store.generateSalt();
            const now = Date.now();
            const u = normalizeUser({
                id, username, passwordSalt: salt, passwordHash: Store.hashPassword(password, salt),
                createdAt: now, lastSeenAt: now, lastAttemptDate: todayStr(),
                activity: [`Registered permanent AlgoVerse account (${id})`]
            });
            store.users.push(u);
            const token = Store.generateToken();
            store.sessions[token] = u.id;
            await Store.saveStore(store);
            return sendJson(res, 201, { token, user: toPrivateDto(store, u) });
        }

        if (method === 'POST' && path === '/api/auth/login') {
            const body = await readBody(req);
            const ident = body.username || body.identifier || '';
            const password = String(body.password || '');
            const u = findUser(store, ident);
            if (!u || !Store.verifyPassword(password, u.passwordSalt, u.passwordHash)) {
                throw httpErr(401, 'INVALID_CREDENTIALS', 'Invalid username/ID or password.');
            }
            u.lastSeenAt = Date.now();
            syncDailyLimit(u);
            const token = Store.generateToken();
            store.sessions[token] = u.id;
            await Store.saveStore(store);
            return sendJson(res, 200, { token, user: toPrivateDto(store, u) });
        }

        if (method === 'POST' && path === '/api/auth/logout') {
            const tok = getToken(req, urlObj);
            if (tok && store.sessions[tok]) {
                delete store.sessions[tok];
                await Store.saveStore(store);
            }
            return sendJson(res, 200, { loggedOut: true });
        }

        // Authenticated routes
        const tok = getToken(req, urlObj);
        const uid = tok ? store.sessions[tok] : null;
        if (!uid) throw httpErr(401, 'UNAUTHORIZED', 'Authentication required. Please sign in.');
        const user = findUser(store, uid);
        if (!user) throw httpErr(401, 'UNAUTHORIZED', 'Account no longer exists.');
        user.lastSeenAt = Date.now();

        if (method === 'GET' && path === '/api/auth/me') {
            return sendJson(res, 200, { user: toPrivateDto(store, user) });
        }

        if (method === 'PUT' && path === '/api/profile') {
            const body = await readBody(req);
            if (body.bio !== undefined) user.bio = String(body.bio || '').trim().slice(0, 240);
            if (body.avatarId !== undefined && String(body.avatarId).trim()) {
                const av = String(body.avatarId).trim();
                if (!isValidAvatar(av)) throw httpErr(400, 'INVALID_AVATAR', 'Avatar must be orb-1..orb-8 or a PNG/JPEG/WebP data URI under 150 KB.');
                user.avatarId = av;
            }
            if (body.pinnedPuzzleId !== undefined) {
                const pid = Number(body.pinnedPuzzleId) || 0;
                if (pid === 0 || (pid >= 1 && pid <= 30)) user.pinnedPuzzleId = pid;
            }
            await Store.saveStore(store);
            return sendJson(res, 200, { user: toPrivateDto(store, user) });
        }

        if (method === 'PUT' && path === '/api/settings') {
            const body = await readBody(req);
            const raw = body && body.settings ? body.settings : body;
            user.settings = sanitizeSettings(raw);
            await Store.saveStore(store);
            return sendJson(res, 200, { user: toPrivateDto(store, user) });
        }

        if (method === 'POST' && path === '/api/linked-accounts') {
            const body = await readBody(req);
            const prov = String(body.provider || '').trim().toLowerCase();
            const handle = String(body.handle || '').trim().slice(0, 80);
            if (!VALID_PROVIDERS.has(prov) || !handle) throw httpErr(400, 'INVALID_INPUT', 'Valid provider and handle/email are required.');
            user.linkedAccounts[prov] = { provider: prov, handle, displayUrl: String(body.displayUrl || '').trim().slice(0, 160), linkedAt: Date.now(), isPublic: body.isPublic !== false };
            if (!user.firstLinkRewarded) { user.firstLinkRewarded = true; user.xp += 25; pushActivity(user, `Linked first account (${prov}) +25 XP`); }
            else pushActivity(user, `Linked ${prov} account (${handle})`);
            evaluateBadges(user);
            await Store.saveStore(store);
            return sendJson(res, 200, { user: toPrivateDto(store, user) });
        }

        if (method === 'DELETE' && path.startsWith('/api/linked-accounts/')) {
            const prov = decodeURIComponent(path.slice('/api/linked-accounts/'.length)).toLowerCase();
            delete user.linkedAccounts[prov];
            pushActivity(user, `Unlinked ${prov} account`);
            await Store.saveStore(store);
            return sendJson(res, 200, { user: toPrivateDto(store, user) });
        }

        if (method === 'POST' && path === '/api/plans/purchase') {
            const body = await readBody(req);
            const target = getPlan(body.planTier);
            const cur = getPlan(user.planTier);
            if (target.ord <= cur.ord) throw httpErr(400, 'PLAN_ALREADY_OWNED', `You already hold the ${cur.displayName} plan or higher.`);
            if (user.credits < target.creditCost) throw httpErr(400, 'INSUFFICIENT_CREDITS', `Need ${target.creditCost} CR to upgrade (balance: ${user.credits} CR).`);
            user.credits -= target.creditCost;
            user.planTier = target.id;
            pushActivity(user, `Upgraded daily plan to ${target.displayName} (-${target.creditCost} CR)`);
            await Store.saveStore(store);
            return sendJson(res, 200, { user: toPrivateDto(store, user) });
        }

        if (method === 'POST' && path === '/api/credits/demo-topup') {
            const body = await readBody(req);
            const raw = Number(body.amount);
            const amt = (raw === 100 || raw === 250 || raw === 500) ? raw : 250;
            user.credits += amt;
            pushActivity(user, `(Demo Simulation) Added +${amt} Cosmic Credits`);
            await Store.saveStore(store);
            return sendJson(res, 200, { user: toPrivateDto(store, user) });
        }

        // Users & Friends
        if (method === 'GET' && path === '/api/users/search') {
            const q = String(urlObj.searchParams.get('q') || '').trim().toLowerCase();
            const hits = store.users.filter((raw) => !q || String(raw.username).toLowerCase().startsWith(q) || String(raw.id).toLowerCase().startsWith(q)).slice(0, 20);
            return sendJson(res, 200, {
                users: hits.map((raw) => {
                    const t = normalizeUser(raw);
                    const st = t.id === user.id ? 'SELF' : (hasEdge(store, user.id, t.id) ? 'FRIEND' : (user.outgoingRequests.includes(t.id) ? 'OUTGOING' : (user.incomingRequests.includes(t.id) ? 'INCOMING' : 'NONE')));
                    return compactUser(t, st);
                })
            });
        }

        if (method === 'GET' && path.startsWith('/api/users/')) {
            const t = findUser(store, decodeURIComponent(path.slice('/api/users/'.length)));
            if (!t) throw httpErr(404, 'USER_NOT_FOUND', 'Player not found.');
            return sendJson(res, 200, { profile: toPublicDto(store, t, user) });
        }

        const listFriendsDto = () => {
            const nbrs = getNeighbors(store, user.id);
            const dist2 = new Set();
            for (const f of nbrs) {
                for (const ff of getNeighbors(store, f)) {
                    if (ff !== user.id && !nbrs.includes(ff) && !user.incomingRequests.includes(ff) && !user.outgoingRequests.includes(ff)) dist2.add(ff);
                }
            }
            const pick = (ids, st) => ids.map((id) => findUser(store, id)).filter(Boolean).map((u) => compactUser(u, st));
            return {
                friends: pick(nbrs, 'FRIEND'),
                incoming: pick(user.incomingRequests, 'INCOMING'),
                outgoing: pick(user.outgoingRequests, 'OUTGOING'),
                suggestions: pick(Array.from(dist2), 'NONE')
            };
        };

        if (method === 'GET' && path === '/api/friends') return sendJson(res, 200, listFriendsDto());
        if (method === 'POST' && path === '/api/friends/request') {
            const body = await readBody(req);
            const target = findUser(store, body.target);
            if (!target) throw httpErr(404, 'USER_NOT_FOUND', `No player found matching '${body.target || ''}'.`);
            if (target.id === user.id) throw httpErr(400, 'SELF_REQUEST', 'You cannot send a friend request to yourself.');
            if (hasEdge(store, user.id, target.id)) throw httpErr(409, 'ALREADY_FRIENDS', `Already friends with ${target.username}.`);
            if (user.outgoingRequests.includes(target.id)) throw httpErr(409, 'ALREADY_REQUESTED', `Request already sent to ${target.username}.`);
            if (user.incomingRequests.includes(target.id)) {
                user.incomingRequests = user.incomingRequests.filter((x) => x !== target.id);
                target.outgoingRequests = target.outgoingRequests.filter((x) => x !== user.id);
                addEdge(store, user.id, target.id);
                await Store.saveStore(store);
                return sendJson(res, 200, listFriendsDto());
            }
            user.outgoingRequests.push(target.id);
            target.incomingRequests.push(user.id);
            pushActivity(user, `Sent friend request to ${target.username}`);
            pushActivity(target, `Received friend request from ${user.username}`);
            await Store.saveStore(store);
            return sendJson(res, 200, { status: 'OUTGOING', target: compactUser(target, 'OUTGOING') });
        }
        if (method === 'POST' && path === '/api/friends/respond') {
            const body = await readBody(req);
            const reqUser = findUser(store, body.requesterId);
            if (!reqUser || !user.incomingRequests.includes(reqUser.id)) throw httpErr(404, 'REQUEST_NOT_FOUND', 'Friend request not found.');
            user.incomingRequests = user.incomingRequests.filter((x) => x !== reqUser.id);
            reqUser.outgoingRequests = reqUser.outgoingRequests.filter((x) => x !== user.id);
            if (body.accept) {
                addEdge(store, user.id, reqUser.id);
                pushActivity(user, `Became friends with ${reqUser.username}`);
                pushActivity(reqUser, `${user.username} accepted your friend request`);
            }
            await Store.saveStore(store);
            return sendJson(res, 200, listFriendsDto());
        }
        if (method === 'POST' && path === '/api/friends/cancel') {
            const body = await readBody(req);
            const target = findUser(store, body.targetId);
            if (target) {
                user.outgoingRequests = user.outgoingRequests.filter((x) => x !== target.id);
                target.incomingRequests = target.incomingRequests.filter((x) => x !== user.id);
                await Store.saveStore(store);
            }
            return sendJson(res, 200, listFriendsDto());
        }
        if (method === 'DELETE' && path.startsWith('/api/friends/')) {
            const target = findUser(store, decodeURIComponent(path.slice('/api/friends/'.length)));
            if (target && hasEdge(store, user.id, target.id)) {
                removeEdge(store, user.id, target.id);
                pushActivity(user, `Removed ${target.username} from friends`);
                await Store.saveStore(store);
            }
            return sendJson(res, 200, listFriendsDto());
        }

        // Puzzles & Leaderboards
        if (method === 'GET' && path === '/api/puzzles') {
            return sendJson(res, 200, {
                puzzles: Puzzles.getAllMetas().map((meta) => {
                    const rec = user.puzzleRecords[String(meta.id)];
                    const hasSaved = !!user.savedGames[String(meta.id)];
                    return {
                        ...Puzzles.toSummary(meta),
                        status: hasSaved ? 'IN_PROGRESS' : (rec && rec.solved ? 'SOLVED' : 'UNPLAYED'),
                        solved: !!(rec && rec.solved),
                        attempts: rec ? rec.attempts : 0,
                        bestScore: rec ? rec.bestScore : 0,
                        bestTimeMs: rec && typeof rec.bestTimeMs === 'number' ? rec.bestTimeMs : null,
                        hasSavedGame: hasSaved
                    };
                })
            });
        }

        if (path.startsWith('/api/puzzles/')) {
            const parts = path.slice('/api/puzzles/'.length).split('/');
            const meta = parsePuzzleId(parts[0]);
            const pid = meta.id;
            const runs = await Store.loadRuns();
            const runKey = user.id;

            if (parts.length === 1 && method === 'GET') {
                const rec = user.puzzleRecords[String(pid)] || { puzzleId: pid, solved: false, attempts: 0, bestScore: 0, lastScore: 0, bestTimeMs: null, lastTimeMs: 0, bestMoves: 0, hintsUsedBest: 0, lastSolvedAt: 0 };
                const sg = user.savedGames[String(pid)];
                const active = runs[runKey];
                return sendJson(res, 200, {
                    puzzle: {
                        ...Puzzles.toDetail(meta),
                        hasSavedGame: !!sg,
                        savedElapsedMs: sg ? sg.elapsedMs : 0,
                        savedMoves: sg ? sg.moves : 0,
                        record: rec,
                        solutionUnlocked: !!rec.solved || !!(sg && sg.solutionRevealed) || !!(active && active.puzzleId === pid && active.solutionRevealed)
                    }
                });
            }

            if (parts.length === 2) {
                const sub = parts[1];
                if (sub === 'start' && method === 'POST') {
                    const body = await readBody(req);
                    const mode = String(body.mode || 'new').toLowerCase();
                    syncDailyLimit(user);
                    const now = Date.now();
                    if (mode === 'resume' && user.savedGames[String(pid)]) {
                        const sg = user.savedGames[String(pid)];
                        const run = {
                            puzzleId: pid, startedAt: now, baseElapsedMs: sg.elapsedMs || 0,
                            freeHintsUsed: sg.freeHintsUsed || 0, paidHintsUsed: sg.paidHintsUsed || 0,
                            revealedHints: Array.isArray(sg.revealedHints) ? sg.revealedHints : [],
                            solutionRevealed: !!sg.solutionRevealed,
                            actionState: sg.actionState || Puzzles.startActionState(pid)
                        };
                        runs[runKey] = run;
                        await Store.saveRuns(runs);
                        return sendJson(res, 200, {
                            resumed: true, puzzle: Puzzles.toDetail(meta), savedState: sg.state || null,
                            elapsedMs: sg.elapsedMs || 0, moves: sg.moves || 0,
                            freeHintsRemaining: Math.max(0, 3 - run.freeHintsUsed),
                            revealedHints: revealedHintItems(meta, run.revealedHints),
                            solutionRevealed: run.solutionRevealed,
                            actionState: Puzzles.sanitizeActionState(pid, run.actionState),
                            user: toPrivateDto(store, user)
                        });
                    }
                    const plan = getPlan(user.planTier);
                    if (plan.dailyLimit >= 0 && user.attemptsUsedToday >= plan.dailyLimit) {
                        throw httpErr(403, 'LIMIT_REACHED', `Daily playing limit reached (${plan.dailyLimit}/${plan.dailyLimit}). Upgrade your plan in Playing Limit!`);
                    }
                    user.attemptsUsedToday++;
                    delete user.savedGames[String(pid)];
                    if (!user.puzzleRecords[String(pid)]) user.puzzleRecords[String(pid)] = { puzzleId: pid, solved: false, attempts: 0, bestScore: 0, lastScore: 0, bestTimeMs: null, lastTimeMs: 0, bestMoves: 0, hintsUsedBest: 0, lastSolvedAt: 0 };
                    user.puzzleRecords[String(pid)].attempts++;
                    const run = { puzzleId: pid, startedAt: now, baseElapsedMs: 0, freeHintsUsed: 0, paidHintsUsed: 0, revealedHints: [], solutionRevealed: false, actionState: Puzzles.startActionState(pid) };
                    runs[runKey] = run;
                    await Promise.all([Store.saveStore(store), Store.saveRuns(runs)]);
                    return sendJson(res, 200, {
                        resumed: false, puzzle: Puzzles.toDetail(meta), savedState: null,
                        elapsedMs: 0, moves: 0, freeHintsRemaining: 3, revealedHints: [],
                        solutionRevealed: false, actionState: Puzzles.sanitizeActionState(pid, run.actionState),
                        user: toPrivateDto(store, user)
                    });
                }

                if (sub === 'save' && method === 'POST') {
                    const body = await readBody(req);
                    const active = runs[runKey];
                    user.savedGames[String(pid)] = {
                        puzzleId: pid, state: body.state || {}, elapsedMs: Math.max(0, Number(body.elapsedMs) || 0),
                        moves: Math.max(0, Number(body.moves) || 0), savedAt: Date.now(),
                        freeHintsUsed: active && active.puzzleId === pid ? active.freeHintsUsed : 0,
                        paidHintsUsed: active && active.puzzleId === pid ? active.paidHintsUsed : 0,
                        revealedHints: active && active.puzzleId === pid ? active.revealedHints : [],
                        solutionRevealed: !!(active && active.puzzleId === pid && active.solutionRevealed),
                        actionState: active && active.puzzleId === pid ? active.actionState : Puzzles.startActionState(pid)
                    };
                    await Store.saveStore(store);
                    return sendJson(res, 200, { saved: true, puzzleId: pid, elapsedMs: user.savedGames[String(pid)].elapsedMs });
                }

                if (sub === 'action' && method === 'POST') {
                    const body = await readBody(req);
                    let run = runs[runKey];
                    if (!run || run.puzzleId !== pid) {
                        run = { puzzleId: pid, startedAt: Date.now(), baseElapsedMs: 0, freeHintsUsed: 0, paidHintsUsed: 0, revealedHints: [], solutionRevealed: false, actionState: Puzzles.startActionState(pid) };
                        runs[runKey] = run;
                    }
                    try {
                        run.actionState = Puzzles.handleAction(pid, run.actionState, body);
                    } catch (e) { throw httpErr(400, 'INVALID_ACTION', e.message); }
                    await Store.saveRuns(runs);
                    return sendJson(res, 200, Puzzles.sanitizeActionState(pid, run.actionState));
                }

                if (sub === 'hint' && method === 'POST') {
                    const body = await readBody(req);
                    const run = runs[runKey];
                    if (!run || run.puzzleId !== pid) throw httpErr(400, 'NO_ACTIVE_RUN', 'Start the puzzle first before requesting a hint.');
                    const nextIdx = (run.freeHintsUsed || 0) + (run.paidHintsUsed || 0);
                    if (nextIdx >= meta.hints.length) throw httpErr(400, 'NO_MORE_HINTS', 'All hints have already been revealed.');
                    if (nextIdx >= 3) {
                        const cost = nextIdx === 3 ? 30 : 60;
                        if (!body.confirmPaid) return sendJson(res, 200, { requiresPayment: true, cost, hintIndex: nextIdx, isSolution: nextIdx === 4, credits: user.credits });
                        if (user.credits < cost) throw httpErr(400, 'INSUFFICIENT_CREDITS', `Need ${cost} CR to unlock this hint (balance: ${user.credits} CR).`);
                        user.credits -= cost;
                        run.paidHintsUsed++;
                        if (nextIdx === 4) run.solutionRevealed = true;
                    } else {
                        run.freeHintsUsed++;
                    }
                    run.revealedHints.push(nextIdx);
                    await Promise.all([Store.saveStore(store), Store.saveRuns(runs)]);
                    return sendJson(res, 200, {
                        requiresPayment: false, hintIndex: nextIdx, hintText: meta.hints[nextIdx],
                        isSolution: nextIdx === 4, freeHintsRemaining: Math.max(0, 3 - run.freeHintsUsed),
                        credits: user.credits, revealedHints: revealedHintItems(meta, run.revealedHints)
                    });
                }

                if (sub === 'submit' && method === 'POST') {
                    const body = await readBody(req);
                    const submission = body && body.submission ? body.submission : body;
                    let run = runs[runKey];
                    if (!run || run.puzzleId !== pid) {
                        run = { puzzleId: pid, startedAt: Date.now() - Math.max(1000, Number(body.elapsedMs) || 1000), baseElapsedMs: 0, freeHintsUsed: 0, paidHintsUsed: 0, revealedHints: [], solutionRevealed: false, actionState: Puzzles.startActionState(pid) };
                    }
                    const result = Puzzles.validate(pid, submission, run.actionState);
                    if (!result.correct) return sendJson(res, 200, { correct: false, feedback: result.feedback, details: result.details });

                    const now = Date.now();
                    const serverEl = (run.baseElapsedMs || 0) + Math.max(500, now - run.startedAt - 3000);
                    const clientEl = Number(body.elapsedMs) || 0;
                    const elapsedMs = clientEl > 0 ? Math.max(500, clientEl < serverEl - 5000 ? serverEl : Math.min(clientEl, serverEl + 5000)) : serverEl;
                    const comp = computeRelativeScore(store, user, meta, elapsedMs, result.optimal, run.freeHintsUsed || 0, run.paidHintsUsed || 0, !!run.solutionRevealed);

                    let rec = user.puzzleRecords[String(pid)];
                    if (!rec) { rec = { puzzleId: pid, solved: false, attempts: 1, bestScore: 0, lastScore: 0, bestTimeMs: null, lastTimeMs: 0, bestMoves: 0, hintsUsedBest: 0, lastSolvedAt: 0 }; user.puzzleRecords[String(pid)] = rec; }
                    const first = !rec.solved;
                    const xpGain = Math.max(15, Math.round(comp.score * (first ? 0.30 : 0.15)));
                    const crGain = first ? Math.round(comp.score * 0.05) + 15 : 10;
                    rec.solved = true; rec.lastScore = comp.score; rec.lastTimeMs = elapsedMs; rec.lastSolvedAt = now;
                    if (comp.score > rec.bestScore) rec.bestScore = comp.score;
                    if (rec.bestTimeMs === null || elapsedMs < rec.bestTimeMs) rec.bestTimeMs = elapsedMs;
                    const hTot = (run.freeHintsUsed || 0) + (run.paidHintsUsed || 0);
                    if (first || hTot < (rec.hintsUsedBest || 0)) rec.hintsUsedBest = hTot;
                    if (result.moves > 0 && (!rec.bestMoves || result.moves < rec.bestMoves)) rec.bestMoves = result.moves;

                    const oldLvl = getLevel(user.xp);
                    user.xp += xpGain; user.credits += crGain;
                    const newLvl = getLevel(user.xp);
                    updateStreak(user);
                    user.history.push({ puzzleId: pid, puzzleTitle: meta.title, mode: 'SOLO', score: comp.score, timeMs: elapsedMs, attempts: rec.attempts, hintsUsed: hTot, xpGained: xpGain, timestamp: now, wonRoom: false });
                    pushActivity(user, `Solved #${pid} ${meta.title} (${comp.score} pts, +${xpGain} XP)`);
                    delete user.savedGames[String(pid)];
                    delete runs[runKey];
                    const newBadges = evaluateBadges(user);
                    await Promise.all([Store.saveStore(store), Store.saveRuns(runs)]);
                    return sendJson(res, 200, {
                        correct: true, optimal: result.optimal, moves: result.moves, feedback: result.feedback,
                        timeMs: elapsedMs, score: comp.score, baseScore: comp.baseScore, speedBonus: comp.speedBonus,
                        recordBonus: comp.recordBonus, efficiencyBonus: comp.efficiencyBonus, hintPenalty: comp.hintPenalty,
                        isNewSpeedRecord: comp.isNewRecord, rankOnPuzzle: comp.rankOnPuzzle, totalSolversOnPuzzle: comp.totalSolvers,
                        percentileFaster: comp.percentileFaster, compliment: pickCompliment(comp, result.optimal),
                        xpGained: xpGain, creditsGained: crGain, leveledUp: newLvl > oldLvl, newLevel: newLvl,
                        newBadges, solutionExplanation: meta.solutionExplanation, user: toPrivateDto(store, user)
                    });
                }

                if (sub === 'solution' && method === 'GET') {
                    const rec = user.puzzleRecords[String(pid)];
                    const sg = user.savedGames[String(pid)];
                    const active = runs[runKey];
                    if (!((rec && rec.solved) || (sg && sg.solutionRevealed) || (active && active.puzzleId === pid && active.solutionRevealed))) {
                        throw httpErr(403, 'SOLUTION_LOCKED', 'Solve this puzzle or unlock the final Solution Hint to inspect the algorithm trace.');
                    }
                    return sendJson(res, 200, Puzzles.getSolution(pid));
                }
            }
        }

        if (method === 'GET' && path === '/api/scoreboard') {
            const personal = Puzzles.getAllMetas().map((m) => {
                const rec = user.puzzleRecords[String(m.id)];
                if (!rec || !(rec.attempts > 0 || rec.solved)) return null;
                return { ...rec, title: m.title, difficulty: m.difficulty };
            }).filter(Boolean);
            const active = store.users.map(normalizeUser).filter(hasPlayedAny)
                .sort((a, b) => (getTotalScore(b) - getTotalScore(a)) || (b.xp - a.xp) || (getSolvedCount(b) - getSolvedCount(a)) || a.username.localeCompare(b.username));
            return sendJson(res, 200, {
                personal,
                global: active.slice(0, 100).map((u, i) => ({
                    rank: i + 1, userId: u.id, username: u.username, avatarId: u.avatarId,
                    level: getLevel(u.xp), rankTitle: getRankTitle(getLevel(u.xp)),
                    totalScore: getTotalScore(u), xp: u.xp, solvedCount: getSolvedCount(u), roomsWon: u.roomsWon
                })),
                viewerRank: computeGlobalRank(store, user),
                totalActivePlayers: active.length
            });
        }

        if (method === 'GET' && path.startsWith('/api/leaderboard/puzzle/')) {
            const meta = parsePuzzleId(path.slice('/api/leaderboard/puzzle/'.length));
            const rows = store.users.map(normalizeUser)
                .filter((u) => u.puzzleRecords[String(meta.id)] && u.puzzleRecords[String(meta.id)].solved)
                .map((u) => ({ u, rec: u.puzzleRecords[String(meta.id)] }))
                .sort((a, b) => (b.rec.bestScore - a.rec.bestScore) || ((a.rec.bestTimeMs || 1e12) - (b.rec.bestTimeMs || 1e12)) || (a.rec.attempts - b.rec.attempts))
                .slice(0, 50)
                .map(({ u, rec }, i) => ({
                    rank: i + 1, userId: u.id, username: u.username, avatarId: u.avatarId,
                    level: getLevel(u.xp), score: rec.bestScore, bestTimeMs: rec.bestTimeMs, attempts: rec.attempts, hintsUsed: rec.hintsUsedBest || 0
                }));
            return sendJson(res, 200, { puzzleId: meta.id, title: meta.title, difficulty: meta.difficulty, entries: rows });
        }

        // --- Multiplayer Rooms ---
        if (method === 'GET' && path === '/api/rooms/open') {
            const rooms = await Store.loadRooms();
            const now = Date.now();
            const open = Object.values(rooms).filter((r) =>
                r.status === 'WAITING' && r.isPublic && now < r.expiresAt && r.players.length < r.maxPlayers
                && r.creatorId !== user.id && !hasEdge(store, user.id, r.creatorId)
            ).map((r) => ({
                code: r.code, name: r.name, creatorUsername: r.creatorUsername,
                playerCount: r.players.length, maxPlayers: r.maxPlayers,
                targetWinCount: r.targetWinCount, difficultyFilter: r.difficultyFilter,
                puzzleSelectionMode: r.puzzleSelectionMode
            }));
            return sendJson(res, 200, { rooms: open });
        }

        if (method === 'POST' && path === '/api/rooms') {
            const body = await readBody(req);
            const rooms = await Store.loadRooms();
            const name = String(body.name || `${user.username}'s Arena`).trim().slice(0, 40) || `${user.username}'s Arena`;
            const mode = String(body.puzzleSelectionMode || 'RANDOM').toUpperCase() === 'CUSTOM' ? 'CUSTOM' : 'RANDOM';
            const df = ['EASY', 'MEDIUM', 'HARD'].includes(String(body.difficultyFilter || '').toUpperCase()) ? String(body.difficultyFilter).toUpperCase() : 'MIXED';
            const validityMin = Math.max(5, Math.min(60, Number(body.validityMinutes) || 15));
            const maxPlayers = Math.max(2, Math.min(8, Number(body.maxPlayers) || 4));
            let targetWin = Math.max(1, Math.min(10, Number(body.targetWinCount) || 3));
            let puzzleIds = [];
            if (mode === 'CUSTOM') {
                puzzleIds = Array.from(new Set((Array.isArray(body.puzzleIds) ? body.puzzleIds : []).map(Number).filter((x) => x >= 1 && x <= 30)));
                if (!puzzleIds.length) throw httpErr(400, 'NO_PUZZLES', 'Select at least 1 puzzle for a custom room.');
                targetWin = Math.min(targetWin, puzzleIds.length);
            } else {
                const pool = Puzzles.getAllMetas().filter((m) => df === 'MIXED' || m.difficulty === df).map((m) => m.id);
                for (let i = pool.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [pool[i], pool[j]] = [pool[j], pool[i]]; }
                targetWin = Math.min(targetWin, pool.length);
                puzzleIds = pool.slice(0, targetWin);
            }
            let code = Store.generateRoomCode();
            while (rooms[code]) code = Store.generateRoomCode();
            const now = Date.now();
            const room = {
                code, name, creatorId: user.id, creatorUsername: user.username, status: 'WAITING',
                createdAt: now, validityMinutes: validityMin, expiresAt: now + validityMin * 60000,
                puzzleSelectionMode: mode, difficultyFilter: df, targetWinCount: targetWin, maxPlayers,
                isPublic: body.isPublic !== false, allowHints: body.allowHints !== false, puzzleIds,
                players: [{
                    userId: user.id, username: user.username, avatarId: user.avatarId, level: getLevel(user.xp),
                    ready: true, status: 'PLAYING', pendingQueue: [], skippedIds: {}, solvedIds: [],
                    roomScore: 0, totalTimeMs: 0, joinedAt: now, xpDelta: 0, creditsDelta: 0
                }],
                chat: [sysMsg(`${user.username} opened room ${code} (${targetWin} puzzles).`)]
            };
            rooms[code] = room;
            await Store.saveRooms(rooms);
            return sendJson(res, 201, { room: buildRoomDto(room, user.id) });
        }

        if (path.startsWith('/api/rooms/')) {
            const parts = path.slice('/api/rooms/'.length).split('/');
            const code = decodeURIComponent(parts[0]).trim().toUpperCase();
            const rooms = await Store.loadRooms();
            const room = rooms[code];
            if (!room) throw httpErr(404, 'ROOM_NOT_FOUND', `Room '${code}' does not exist or has closed.`);
            if (checkRoomExpiryAndDone(store, room)) {
                await Promise.all([Store.saveStore(store), Store.saveRooms(rooms)]);
            }

            if (parts.length === 1 && method === 'GET') {
                return sendJson(res, 200, { room: buildRoomDto(room, user.id) });
            }
            if (parts.length === 2) {
                const act = parts[1];
                if (act === 'events' && method === 'GET') {
                    res.statusCode = 200;
                    res.setHeader('Content-Type', 'text/event-stream; charset=utf-8');
                    res.setHeader('Cache-Control', 'no-cache, no-transform');
                    res.end(`retry: 2000\nevent: room_state\ndata: ${JSON.stringify(buildRoomDto(room, user.id))}\n\n`);
                    return;
                }
                if (act === 'join' && method === 'POST') {
                    const ex = room.players.find((p) => p.userId === user.id);
                    if (ex) return sendJson(res, 200, { room: buildRoomDto(room, user.id) });
                    if (room.status !== 'WAITING') throw httpErr(400, 'ROOM_LOCKED', 'This room has already started — no more players can join it.');
                    if (room.players.length >= room.maxPlayers) throw httpErr(400, 'ROOM_FULL', 'This room is already full.');
                    if (hasEdge(store, user.id, room.creatorId)) throw httpErr(403, 'FRIEND_BLOCKED', 'Random-match rooms can only be joined by non-friends.');
                    room.players.push({
                        userId: user.id, username: user.username, avatarId: user.avatarId, level: getLevel(user.xp),
                        ready: false, status: 'PLAYING', pendingQueue: [], skippedIds: {}, solvedIds: [],
                        roomScore: 0, totalTimeMs: 0, joinedAt: Date.now(), xpDelta: 0, creditsDelta: 0
                    });
                    pushChat(room, sysMsg(`${user.username} joined the arena.`));
                    await Store.saveRooms(rooms);
                    return sendJson(res, 200, { room: buildRoomDto(room, user.id) });
                }
                if (act === 'leave' && method === 'POST') {
                    const p = room.players.find((x) => x.userId === user.id);
                    if (p) {
                        if (room.status === 'IN_PROGRESS' && p.status === 'PLAYING') throw httpErr(400, 'USE_WITHDRAW', 'Match is in progress! Use Skip & Withdraw to forfeit.');
                        room.players = room.players.filter((x) => x.userId !== user.id);
                        pushChat(room, sysMsg(`${user.username} left the room.`));
                        if (!room.players.length) delete rooms[code];
                        else if (room.creatorId === user.id) { room.creatorId = room.players[0].userId; room.creatorUsername = room.players[0].username; room.players[0].ready = true; }
                        await Store.saveRooms(rooms);
                    }
                    return sendJson(res, 200, { left: true });
                }
                const selfP = room.players.find((x) => x.userId === user.id);
                if (!selfP) throw httpErr(403, 'NOT_IN_ROOM', 'You are not a member of this room.');

                if (act === 'ready' && method === 'POST') {
                    selfP.ready = !selfP.ready;
                    await Store.saveRooms(rooms);
                    return sendJson(res, 200, { room: buildRoomDto(room, user.id) });
                }
                if (act === 'kick' && method === 'POST') {
                    const body = await readBody(req);
                    if (room.creatorId !== user.id) throw httpErr(403, 'FORBIDDEN', 'Only the room host can remove players.');
                    if (room.status !== 'WAITING') throw httpErr(400, 'INVALID_STATE', 'Cannot remove players after match starts.');
                    const t = room.players.find((x) => x.userId === body.targetId);
                    if (!t || t.userId === user.id) throw httpErr(404, 'PLAYER_NOT_FOUND', 'Target player not found.');
                    room.players = room.players.filter((x) => x.userId !== t.userId);
                    pushChat(room, sysMsg(`${t.username} was removed by the host.`));
                    await Store.saveRooms(rooms);
                    return sendJson(res, 200, { room: buildRoomDto(room, user.id) });
                }
                if (act === 'chat' && method === 'POST') {
                    const body = await readBody(req);
                    const text = String(body.text || '').trim().slice(0, 200);
                    if (!text) throw httpErr(400, 'EMPTY_CHAT', 'Message cannot be empty.');
                    pushChat(room, { id: 'MSG-' + Date.now(), userId: user.id, username: user.username, text, timestamp: Date.now(), system: false });
                    await Store.saveRooms(rooms);
                    return sendJson(res, 200, { room: buildRoomDto(room, user.id) });
                }
                if (act === 'start' && method === 'POST') {
                    if (room.creatorId !== user.id) throw httpErr(403, 'FORBIDDEN', 'Only the host can start the room.');
                    if (room.status !== 'WAITING') throw httpErr(400, 'ALREADY_STARTED', 'Room has already started.');
                    if (room.players.length < 2) throw httpErr(400, 'NOT_ENOUGH_PLAYERS', 'At least 2 players must join before starting.');
                    for (const p of room.players) {
                        const pu = findUser(store, p.userId);
                        if (pu) {
                            syncDailyLimit(pu);
                            const pl = getPlan(pu.planTier);
                            if (pl.dailyLimit >= 0 && pu.attemptsUsedToday >= pl.dailyLimit) throw httpErr(403, 'PLAYER_LIMIT_REACHED', `${pu.username} has 0 daily attempts remaining.`);
                        }
                    }
                    for (const p of room.players) { const pu = findUser(store, p.userId); if (pu) pu.attemptsUsedToday++; }
                    const now = Date.now();
                    room.status = 'IN_PROGRESS'; room.startedAt = now; room.countdownEndsAt = now + 3000;
                    room.expiresAt = Math.max(room.expiresAt, now + room.validityMinutes * 60000);
                    for (const p of room.players) { p.status = 'PLAYING'; p.pendingQueue = room.puzzleIds.slice(); initRoomPuzzle(p, room.countdownEndsAt); }
                    pushChat(room, sysMsg('Match started! Room is now locked — 3s launch countdown!'));
                    await Promise.all([Store.saveStore(store), Store.saveRooms(rooms)]);
                    return sendJson(res, 200, { room: buildRoomDto(room, user.id) });
                }
                if (room.status !== 'IN_PROGRESS' && act !== 'rematch') throw httpErr(400, 'NOT_IN_PROGRESS', 'Match is not active.');
                if (act === 'action' && method === 'POST') {
                    const body = await readBody(req);
                    const pid = selfP.pendingQueue[0];
                    if (!pid) throw httpErr(400, 'NO_ACTIVE_PUZZLE', 'No active puzzle.');
                    try { selfP.currentPuzzleActionState = Puzzles.handleAction(pid, selfP.currentPuzzleActionState, body); }
                    catch (e) { throw httpErr(400, 'INVALID_ACTION', e.message); }
                    await Store.saveRooms(rooms);
                    return sendJson(res, 200, Puzzles.sanitizeActionState(pid, selfP.currentPuzzleActionState));
                }
                if (act === 'hint' && method === 'POST') {
                    if (!room.allowHints) throw httpErr(403, 'HINTS_DISABLED', 'Hints are disabled in this competitive room.');
                    const body = await readBody(req);
                    const pid = selfP.pendingQueue[0];
                    const meta = Puzzles.getMeta(pid);
                    if (!meta) throw httpErr(400, 'NO_ACTIVE_PUZZLE', 'No active puzzle.');
                    const nextIdx = (selfP.currentPuzzleFreeHints || 0) + (selfP.currentPuzzlePaidHints || 0);
                    if (nextIdx >= meta.hints.length) throw httpErr(400, 'NO_MORE_HINTS', 'All hints revealed.');
                    if (nextIdx >= 3) {
                        const cost = nextIdx === 3 ? 30 : 60;
                        if (!body.confirmPaid) return sendJson(res, 200, { requiresPayment: true, cost, hintIndex: nextIdx, isSolution: nextIdx === 4, credits: user.credits });
                        if (user.credits < cost) throw httpErr(400, 'INSUFFICIENT_CREDITS', `Need ${cost} CR (balance: ${user.credits} CR).`);
                        user.credits -= cost; selfP.currentPuzzlePaidHints = (selfP.currentPuzzlePaidHints || 0) + 1;
                        if (nextIdx === 4) selfP.currentPuzzleSolutionRevealed = true;
                    } else selfP.currentPuzzleFreeHints = (selfP.currentPuzzleFreeHints || 0) + 1;
                    selfP.currentPuzzleRevealedHints.push(nextIdx);
                    await Promise.all([Store.saveStore(store), Store.saveRooms(rooms)]);
                    return sendJson(res, 200, {
                        requiresPayment: false, hintIndex: nextIdx, hintText: meta.hints[nextIdx],
                        isSolution: nextIdx === 4, freeHintsRemaining: Math.max(0, 3 - (selfP.currentPuzzleFreeHints || 0)),
                        credits: user.credits, revealedHints: revealedHintItems(meta, selfP.currentPuzzleRevealedHints)
                    });
                }
                if (act === 'submit' && method === 'POST') {
                    const body = await readBody(req);
                    const submission = body && body.submission ? body.submission : body;
                    if (selfP.status !== 'PLAYING') throw httpErr(400, 'PLAYER_NOT_PLAYING', 'You have already finished or withdrawn.');
                    const pid = selfP.pendingQueue[0];
                    const meta = Puzzles.getMeta(pid);
                    if (!meta) throw httpErr(400, 'NO_ACTIVE_PUZZLE', 'No active puzzle.');
                    const result = Puzzles.validate(pid, submission, selfP.currentPuzzleActionState);
                    if (!result.correct) return sendJson(res, 200, { correct: false, feedback: result.feedback, details: result.details });
                    const now = Date.now();
                    const elMs = Math.max(500, now - (selfP.currentPuzzleStartedAt || now));
                    const comp = computeRelativeScore(store, user, meta, elMs, result.optimal, selfP.currentPuzzleFreeHints || 0, selfP.currentPuzzlePaidHints || 0, !!selfP.currentPuzzleSolutionRevealed);
                    let rec = user.puzzleRecords[String(pid)];
                    if (!rec) { rec = { puzzleId: pid, solved: false, attempts: 0, bestScore: 0, lastScore: 0, bestTimeMs: null, lastTimeMs: 0, bestMoves: 0, hintsUsedBest: 0, lastSolvedAt: 0 }; user.puzzleRecords[String(pid)] = rec; }
                    rec.attempts++; rec.solved = true; rec.lastScore = comp.score; rec.lastTimeMs = elMs; rec.lastSolvedAt = now;
                    if (comp.score > rec.bestScore) rec.bestScore = comp.score;
                    if (rec.bestTimeMs === null || elMs < rec.bestTimeMs) rec.bestTimeMs = elMs;
                    const xpStep = Math.max(15, Math.round(comp.score * 0.20));
                    user.xp += xpStep; updateStreak(user);
                    user.history.push({ puzzleId: pid, puzzleTitle: meta.title, mode: 'ROOM', score: comp.score, timeMs: elMs, attempts: rec.attempts, hintsUsed: (selfP.currentPuzzleFreeHints || 0) + (selfP.currentPuzzlePaidHints || 0), xpGained: xpStep, timestamp: now, wonRoom: false });
                    selfP.pendingQueue.shift(); selfP.solvedIds.push(pid); selfP.roomScore += comp.score;
                    const fin = selfP.solvedIds.length >= room.targetWinCount || selfP.pendingQueue.length === 0;
                    if (fin) {
                        selfP.status = 'FINISHED'; selfP.finishedAt = now; selfP.totalTimeMs = Math.max(1000, now - room.countdownEndsAt);
                        if (!room.winnerId) { room.winnerId = user.id; room.winnerUsername = user.username; room.winnerTimeMs = selfP.totalTimeMs; pushChat(room, sysMsg(`${user.username} finished first and claimed #1 Victory!`)); }
                        else pushChat(room, sysMsg(`${user.username} completed all puzzles!`));
                        checkRoomExpiryAndDone(store, room);
                    } else initRoomPuzzle(selfP, now);
                    evaluateBadges(user);
                    await Promise.all([Store.saveStore(store), Store.saveRooms(rooms)]);
                    return sendJson(res, 200, { correct: true, feedback: result.feedback, puzzleScore: comp.score, xpGained: xpStep, finishedMatch: fin, room: buildRoomDto(room, user.id) });
                }
                if (act === 'skip' && method === 'POST') {
                    if (selfP.status !== 'PLAYING' || !selfP.pendingQueue.length) throw httpErr(400, 'NO_ACTIVE_PUZZLE', 'No active puzzle to skip.');
                    const cur = selfP.pendingQueue.shift();
                    selfP.skippedIds[String(cur)] = (selfP.skippedIds[String(cur)] || 0) + 1;
                    selfP.pendingQueue.push(cur);
                    initRoomPuzzle(selfP, Date.now());
                    pushChat(room, sysMsg(`${user.username} skipped Puzzle #${cur} to retry at the end.`));
                    await Store.saveRooms(rooms);
                    return sendJson(res, 200, { room: buildRoomDto(room, user.id) });
                }
                if (act === 'withdraw' && method === 'POST') {
                    if (!canWithdraw(selfP, room.status)) throw httpErr(400, 'CANNOT_WITHDRAW', 'Skip the difficult puzzle to try remaining puzzles first; Withdraw unlocks when returning to skipped puzzles at the end.');
                    const xpLoss = Math.min(user.xp, 250), crLoss = Math.min(user.credits, 50);
                    user.xp -= xpLoss; user.credits -= crLoss; user.currentStreak = 0; user.roomsWithdrawn++; user.roomsPlayed++;
                    pushActivity(user, `Withdrew from Room ${code} (-${xpLoss} XP, -${crLoss} CR)`);
                    selfP.status = 'WITHDRAWN'; selfP.finishedAt = Date.now(); selfP.xpDelta = -xpLoss; selfP.creditsDelta = -crLoss;
                    selfP.roomScore = Math.max(0, selfP.roomScore - 150);
                    pushChat(room, sysMsg(`${user.username} withdrew (-${xpLoss} XP, -${crLoss} CR).`));
                    checkRoomExpiryAndDone(store, room);
                    await Promise.all([Store.saveStore(store), Store.saveRooms(rooms)]);
                    return sendJson(res, 200, { room: buildRoomDto(room, user.id) });
                }
                if (act === 'rematch' && method === 'POST') {
                    let newCode = Store.generateRoomCode();
                    while (rooms[newCode]) newCode = Store.generateRoomCode();
                    const now = Date.now();
                    const nr = {
                        code: newCode, name: room.name, creatorId: user.id, creatorUsername: user.username, status: 'WAITING',
                        createdAt: now, validityMinutes: room.validityMinutes, expiresAt: now + room.validityMinutes * 60000,
                        puzzleSelectionMode: room.puzzleSelectionMode, difficultyFilter: room.difficultyFilter,
                        targetWinCount: room.targetWinCount, maxPlayers: room.maxPlayers, isPublic: room.isPublic, allowHints: room.allowHints,
                        puzzleIds: room.puzzleIds.slice(),
                        players: [{ userId: user.id, username: user.username, avatarId: user.avatarId, level: getLevel(user.xp), ready: true, status: 'PLAYING', pendingQueue: [], skippedIds: {}, solvedIds: [], roomScore: 0, totalTimeMs: 0, joinedAt: now, xpDelta: 0, creditsDelta: 0 }],
                        chat: [sysMsg(`${user.username} created rematch room ${newCode}.`)]
                    };
                    rooms[newCode] = nr;
                    await Store.saveRooms(rooms);
                    return sendJson(res, 200, { room: buildRoomDto(nr, user.id) });
                }
            }
        }

        return sendJson(res, 404, { error: `API endpoint not found: ${method} ${path}`, code: 'NOT_FOUND' });
    } catch (err) {
        const status = err.status || 500;
        if (status >= 500) console.error('[AlgoVerse API Error]', err);
        return sendJson(res, status, { error: err.message || 'Internal server error', code: err.code || 'INTERNAL_ERROR' });
    }
};
