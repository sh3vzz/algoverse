'use strict';

/**
 * Zero-dependency Upstash Redis REST adapter + Java-compatible PBKDF2 hashing.
 * Shares the exact `algoverse:store:v1` JSON schema with the pure-Java server.
 */
const crypto = require('crypto');

const ROOM_ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
const PBKDF2_ITERATIONS = 65536;
const PBKDF2_KEYLEN = 32;

function cleanEnv(val) {
    if (!val) return '';
    let t = String(val).trim();
    if (t.length >= 2) {
        const a = t[0], b = t[t.length - 1];
        if ((a === '"' && b === '"') || (a === "'" && b === "'")) {
            t = t.slice(1, -1).trim();
        }
    }
    return t;
}

const UPSTASH_URL = cleanEnv(process.env.UPSTASH_REDIS_REST_URL).replace(/\/+$/, '');
const UPSTASH_TOKEN = cleanEnv(process.env.UPSTASH_REDIS_REST_TOKEN);
const STORE_KEY = cleanEnv(process.env.CLOUD_STORE_KEY) || 'algoverse:store:v1';
const ROOMS_KEY = STORE_KEY + ':rooms';
const RUNS_KEY = STORE_KEY + ':runs';

const CLOUD_ENABLED = Boolean(UPSTASH_URL && UPSTASH_TOKEN);
const memoryFallback = new Map();

async function redisGet(key) {
    if (!CLOUD_ENABLED) {
        return memoryFallback.has(key) ? memoryFallback.get(key) : null;
    }
    const res = await fetch(UPSTASH_URL, {
        method: 'POST',
        headers: {
            Authorization: 'Bearer ' + UPSTASH_TOKEN,
            'Content-Type': 'application/json'
        },
        body: JSON.stringify(['GET', key])
    });
    if (!res.ok) throw new Error('Upstash GET failed: HTTP ' + res.status);
    const data = await res.json();
    if (!data || data.result === null || data.result === undefined) return null;
    const raw = String(data.result);
    return raw.trim() ? raw : null;
}

async function redisSet(key, jsonStr) {
    if (!CLOUD_ENABLED) {
        memoryFallback.set(key, jsonStr);
        return;
    }
    const res = await fetch(UPSTASH_URL, {
        method: 'POST',
        headers: {
            Authorization: 'Bearer ' + UPSTASH_TOKEN,
            'Content-Type': 'application/json'
        },
        body: JSON.stringify(['SET', key, jsonStr])
    });
    if (!res.ok) throw new Error('Upstash SET failed: HTTP ' + res.status);
}

async function loadStore() {
    const raw = await redisGet(STORE_KEY);
    if (!raw) return { nextUserSeq: 10001, users: [], friendEdges: [], sessions: {} };
    try {
        const parsed = JSON.parse(raw);
        return {
            nextUserSeq: Math.max(10001, Number(parsed.nextUserSeq) || 10001),
            users: Array.isArray(parsed.users) ? parsed.users : [],
            friendEdges: Array.isArray(parsed.friendEdges) ? parsed.friendEdges : [],
            sessions: parsed.sessions && typeof parsed.sessions === 'object' ? parsed.sessions : {}
        };
    } catch {
        return { nextUserSeq: 10001, users: [], friendEdges: [], sessions: {} };
    }
}

async function saveStore(store) {
    await redisSet(STORE_KEY, JSON.stringify(store));
}

async function loadRooms() {
    const raw = await redisGet(ROOMS_KEY);
    if (!raw) return {};
    try {
        const parsed = JSON.parse(raw);
        return parsed && typeof parsed === 'object' ? parsed : {};
    } catch {
        return {};
    }
}

async function saveRooms(rooms) {
    await redisSet(ROOMS_KEY, JSON.stringify(rooms));
}

async function loadRuns() {
    const raw = await redisGet(RUNS_KEY);
    if (!raw) return {};
    try {
        const parsed = JSON.parse(raw);
        return parsed && typeof parsed === 'object' ? parsed : {};
    } catch {
        return {};
    }
}

async function saveRuns(runs) {
    await redisSet(RUNS_KEY, JSON.stringify(runs));
}

function generateSalt() {
    return crypto.randomBytes(16).toString('base64');
}

function hashPassword(password, base64Salt) {
    const salt = Buffer.from(base64Salt, 'base64');
    return crypto.pbkdf2Sync(String(password), salt, PBKDF2_ITERATIONS, PBKDF2_KEYLEN, 'sha256').toString('base64');
}

function verifyPassword(password, base64Salt, expectedBase64Hash) {
    if (!password || !base64Salt || !expectedBase64Hash) return false;
    const computed = Buffer.from(hashPassword(password, base64Salt), 'base64');
    const expected = Buffer.from(expectedBase64Hash, 'base64');
    if (computed.length !== expected.length) return false;
    return crypto.timingSafeEqual(computed, expected);
}

function generateToken() {
    return crypto.randomBytes(32).toString('base64url');
}

function generateRoomCode() {
    let out = '';
    const bytes = crypto.randomBytes(6);
    for (let i = 0; i < 6; i++) out += ROOM_ALPHABET[bytes[i] % ROOM_ALPHABET.length];
    return out;
}

module.exports = {
    CLOUD_ENABLED,
    STORE_KEY,
    loadStore,
    saveStore,
    loadRooms,
    saveRooms,
    loadRuns,
    saveRuns,
    generateSalt,
    hashPassword,
    verifyPassword,
    generateToken,
    generateRoomCode
};
