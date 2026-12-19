/**
 * AlgoVerse REST & SSE Client.
 * Supports isolated sessionStorage tokens (ideal for testing 2 accounts in 2 tabs)
 * alongside persistent localStorage tokens when "Stay signed in" is enabled.
 */
(function (global) {
    'use strict';

    const TOKEN_KEY = 'algoverse_token';
    const STORAGE_MODE_KEY = 'algoverse_storage_mode';

    function getToken() {
        const ss = sessionStorage.getItem(TOKEN_KEY);
        if (ss) return ss;
        return localStorage.getItem(TOKEN_KEY) || '';
    }

    function setToken(token, persistLocal) {
        if (!token) {
            clearToken();
            return;
        }
        if (persistLocal) {
            localStorage.setItem(TOKEN_KEY, token);
            sessionStorage.setItem(TOKEN_KEY, token);
            sessionStorage.setItem(STORAGE_MODE_KEY, 'local');
        } else {
            sessionStorage.setItem(TOKEN_KEY, token);
            localStorage.removeItem(TOKEN_KEY);
            sessionStorage.setItem(STORAGE_MODE_KEY, 'session');
        }
    }

    function clearToken() {
        sessionStorage.removeItem(TOKEN_KEY);
        localStorage.removeItem(TOKEN_KEY);
    }

    function getApiBase() {
        return String(global.ALGOVERSE_API_BASE || '').trim().replace(/\/+$/, '');
    }

    async function request(method, path, body) {
        const headers = {};
        const token = getToken();
        if (token) {
            headers['Authorization'] = 'Bearer ' + token;
        }
        const opts = { method, headers };
        if (body !== undefined && body !== null) {
            headers['Content-Type'] = 'application/json';
            opts.body = JSON.stringify(body);
        }
        const apiBase = getApiBase();
        let res;
        try {
            res = await fetch(apiBase + path, opts);
        } catch (err) {
            const msg = apiBase
                ? 'Cannot reach the AlgoVerse cloud server right now. Free-tier hosts may take ~30 seconds to wake up on the first request — please wait a moment and try again.'
                : 'Network connection lost. Check that AlgoVerse server is running.';
            const netErr = new Error(msg);
            netErr.status = 0;
            throw netErr;
        }

        const text = await res.text();
        let data = {};
        if (text) {
            try {
                data = JSON.parse(text);
            } catch (e) {
                data = { raw: text };
            }
        }
        if (!res.ok) {
            const msg = (data && (data.error || data.message)) || ('Request failed (' + res.status + ')');
            const err = new Error(msg);
            err.status = res.status;
            err.payload = data;
            if (res.status === 401 && global.AlgoApp && typeof global.AlgoApp.onUnauthorized === 'function'
                && !path.startsWith('/api/auth/login') && !path.startsWith('/api/auth/register')) {
                global.AlgoApp.onUnauthorized();
            }
            throw err;
        }
        return data;
    }

    function openRoomStream(code, onState, onError) {
        const token = encodeURIComponent(getToken());
        const url = getApiBase() + '/api/rooms/' + encodeURIComponent(code) + '/events?token=' + token;
        let closed = false;
        let pollTimer = null;
        let es = null;

        const startPolling = () => {
            if (closed || pollTimer) return;
            if (es) { try { es.close(); } catch (e) {} es = null; }
            pollTimer = setInterval(async () => {
                if (closed) return;
                try {
                    const res = await request('GET', '/api/rooms/' + encodeURIComponent(code));
                    if (res && res.room && onState && !closed) onState(res.room);
                } catch (err) {
                    if (onError) onError(err);
                }
            }, 2000);
        };

        if (typeof EventSource !== 'undefined') {
            es = new EventSource(url);
            es.addEventListener('room_state', function (evt) {
                try {
                    const payload = JSON.parse(evt.data);
                    if (onState && !closed) onState(payload);
                } catch (e) {
                    console.warn('Malformed SSE room_state', e);
                }
            });
            es.onerror = function (err) {
                if (onError) onError(err);
                // Seamless fallback to 2s polling on serverless hosts (e.g. Vercel)
                startPolling();
            };
        } else {
            startPolling();
        }

        return {
            close: function () {
                closed = true;
                if (pollTimer) { clearInterval(pollTimer); pollTimer = null; }
                if (es) { try { es.close(); } catch (e) {} es = null; }
            }
        };
    }

    global.AlgoApi = {
        getToken,
        setToken,
        clearToken,
        get: (path) => request('GET', path),
        post: (path, body) => request('POST', path, body || {}),
        put: (path, body) => request('PUT', path, body || {}),
        del: (path, body) => request('DELETE', path, body),
        health: () => request('GET', '/api/health'),

        // Auth
        register: (username, password) => request('POST', '/api/auth/register', { username, password }),
        login: (username, password) => request('POST', '/api/auth/login', { username, password }),
        logout: () => request('POST', '/api/auth/logout', {}),
        me: () => request('GET', '/api/auth/me'),

        // Profile & Settings
        updateProfile: (patch) => request('PUT', '/api/profile', patch),
        updateSettings: (settings) => request('PUT', '/api/settings', { settings }),

        // Linked Accounts
        linkAccount: (provider, handle, displayUrl, isPublic) =>
            request('POST', '/api/linked-accounts', { provider, handle, displayUrl, isPublic }),
        unlinkAccount: (provider) => request('DELETE', '/api/linked-accounts/' + encodeURIComponent(provider)),

        // Plans & Credits
        getPlans: () => request('GET', '/api/plans'),
        purchasePlan: (planTier) => request('POST', '/api/plans/purchase', { planTier }),
        demoTopup: (amount) => request('POST', '/api/credits/demo-topup', { amount }),

        // Users & Friends
        searchUsers: (q) => request('GET', '/api/users/search?q=' + encodeURIComponent(q || '')),
        getPublicProfile: (idOrUsername) => request('GET', '/api/users/' + encodeURIComponent(idOrUsername)),
        getFriends: () => request('GET', '/api/friends'),
        sendFriendRequest: (target) => request('POST', '/api/friends/request', { target }),
        respondFriendRequest: (requesterId, accept) =>
            request('POST', '/api/friends/respond', { requesterId, accept }),
        cancelFriendRequest: (targetId) => request('POST', '/api/friends/cancel', { targetId }),
        removeFriend: (userId) => request('DELETE', '/api/friends/' + encodeURIComponent(userId)),

        // Puzzles
        listPuzzles: () => request('GET', '/api/puzzles'),
        getPuzzle: (id) => request('GET', '/api/puzzles/' + id),
        startPuzzle: (id, mode) => request('POST', '/api/puzzles/' + id + '/start', { mode }),
        savePuzzle: (id, state, elapsedMs, moves) =>
            request('POST', '/api/puzzles/' + id + '/save', { state, elapsedMs, moves }),
        puzzleAction: (id, payload) => request('POST', '/api/puzzles/' + id + '/action', payload),
        useHint: (id, confirmPaid) => request('POST', '/api/puzzles/' + id + '/hint', { confirmPaid: !!confirmPaid }),
        submitPuzzle: (id, submission, elapsedMs) =>
            request('POST', '/api/puzzles/' + id + '/submit', { submission, elapsedMs }),
        getSolution: (id) => request('GET', '/api/puzzles/' + id + '/solution'),

        // Leaderboards & DSA Metrics
        getScoreboard: () => request('GET', '/api/scoreboard'),
        getPuzzleLeaderboard: (id) => request('GET', '/api/leaderboard/puzzle/' + id),
        getDsaMetrics: () => request('GET', '/api/dsa/metrics'),

        // Multiplayer Rooms
        getOpenRooms: () => request('GET', '/api/rooms/open'),
        createRoom: (cfg) => request('POST', '/api/rooms', cfg),
        getRoom: (code) => request('GET', '/api/rooms/' + encodeURIComponent(code)),
        joinRoom: (code) => request('POST', '/api/rooms/' + encodeURIComponent(code) + '/join', {}),
        leaveRoom: (code) => request('POST', '/api/rooms/' + encodeURIComponent(code) + '/leave', {}),
        toggleReady: (code) => request('POST', '/api/rooms/' + encodeURIComponent(code) + '/ready', {}),
        kickPlayer: (code, targetId) =>
            request('POST', '/api/rooms/' + encodeURIComponent(code) + '/kick', { targetId }),
        sendChat: (code, text) =>
            request('POST', '/api/rooms/' + encodeURIComponent(code) + '/chat', { text }),
        startRoom: (code) => request('POST', '/api/rooms/' + encodeURIComponent(code) + '/start', {}),
        roomAction: (code, payload) =>
            request('POST', '/api/rooms/' + encodeURIComponent(code) + '/action', payload),
        roomHint: (code, confirmPaid) =>
            request('POST', '/api/rooms/' + encodeURIComponent(code) + '/hint', { confirmPaid: !!confirmPaid }),
        roomSubmit: (code, submission) =>
            request('POST', '/api/rooms/' + encodeURIComponent(code) + '/submit', { submission }),
        roomSkip: (code) => request('POST', '/api/rooms/' + encodeURIComponent(code) + '/skip', {}),
        roomWithdraw: (code) => request('POST', '/api/rooms/' + encodeURIComponent(code) + '/withdraw', {}),
        roomRematch: (code) => request('POST', '/api/rooms/' + encodeURIComponent(code) + '/rematch', {}),
        openRoomStream
    };
})(window);
