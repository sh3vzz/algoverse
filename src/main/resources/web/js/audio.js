/**
 * AlgoVerse Procedural Web Audio Synthesizer.
 * - 32 Distinct Musical Tracks:
 *   1) "default" for Login, Hub, Profile, Settings, Leaderboard, Friends, Briefing, etc.
 *   2..31) "puzzle-1" .. "puzzle-30": each puzzle deterministically synthesizes its own unique
 *      scale, tempo, waveform timbre, arpeggio pattern, bassline & harmonic progression.
 *   32) "competitive": high-energy driving pulse for multiplayer rooms.
 * - Calling playTrack(trackId) when trackId is already playing is a no-op (seamless persistence across hub/slides).
 * - Universal tactile click SFX on every interactive button/tab/control via pointerdown listener.
 */
(function (global) {
    'use strict';

    const SCALES = [
        [0, 2, 4, 7, 9],          // Major Pentatonic
        [0, 3, 5, 7, 10],         // Minor Pentatonic
        [0, 2, 4, 6, 7, 9, 11],   // Lydian (cosmic)
        [0, 2, 3, 5, 7, 9, 10],   // Dorian
        [0, 2, 4, 5, 7, 9, 10],   // Mixolydian
        [0, 1, 3, 5, 7, 8, 10],   // Phrygian
        [0, 2, 3, 5, 7, 8, 11],   // Harmonic Minor
        [0, 2, 4, 6, 8, 10],      // Whole-tone dream
        [0, 3, 4, 7, 8, 11],      // Augmented hexatonic
        [0, 2, 5, 7, 9]           // Suspended airy pentatonic
    ];

    const PATTERNS = [
        [0, 2, 4, 3, 1, 4, 2, 5],
        [0, 4, 2, 5, 3, 4, 1, 2],
        [0, 1, 2, 4, 3, 2, 1, 0],
        [4, 3, 2, 0, 2, 3, 5, 4],
        [0, 3, 1, 4, 2, 5, 3, 1],
        [0, 2, 1, 3, 4, 2, 5, 3]
    ];

    const TRACK_PROFILES = {
        default: {
            label: 'Aether Drift (Hub Ambient)',
            rootMidi: 57, // A3
            scaleIdx: 2,  // Lydian
            tempoMs: 420,
            leadWave: 'sine',
            padWave: 'triangle',
            bassWave: 'sine',
            patternIdx: 0,
            arpOctave: 1,
            pulseIntensity: 0.35
        },
        competitive: {
            label: 'Orbital Rush (Competitive)',
            rootMidi: 52, // E3
            scaleIdx: 3,  // Dorian
            tempoMs: 195,
            leadWave: 'sawtooth',
            padWave: 'triangle',
            bassWave: 'square',
            patternIdx: 4,
            arpOctave: 1,
            pulseIntensity: 0.85
        }
    };

    const PUZZLE_ADJECTIVES = [
        'River Crossing', 'Chalkboard Drift', 'Triangle Altitude', 'Ferryman Sync',
        'Fifteen Parity', 'Finger Orbit', 'Lantern Bridge', 'Tourney Graph',
        'Domino Pulse', 'Counterfeit Scale', 'Coin Stack Prism', 'Page Spiral',
        'Rook Lattice', 'Chocolate Grid', 'Tromino Warp', 'Toaster Timing',
        'Veneer Horizon', 'Chameleon Knight', 'Twin Page Echo', 'Triangle Sum',
        'Chessboard Reorder', 'Tournament Path', 'Swap Resonance', 'N-Queen Void',
        'Century Timeline', 'Rank Cipher', 'Icosahedron Orbit', 'Eulerian Trace',
        'Magic Lo-Shu', 'Ruler Halving'
    ];

    // Deterministically configure 30 genuinely distinct musical profiles for puzzles #1..#30
    (function buildPuzzleTracks() {
        const roots = [48, 50, 52, 53, 55, 57, 59, 60, 62, 64];
        const leadWaves = ['sine', 'triangle', 'sawtooth', 'square'];
        const padWaves = ['sine', 'triangle'];
        for (let i = 1; i <= 30; i++) {
            // Golden-ratio permutation ensures adjacent puzzles feel starkly distinct
            const h = (i * 7 + 3) % 30;
            const rootMidi = roots[(i * 3 + 1) % roots.length];
            const scaleIdx = (i * 3 + Math.floor(i / 5)) % SCALES.length;
            const tempoMs = 225 + ((h * 11) % 210); // 225ms .. 435ms
            const leadWave = leadWaves[i % leadWaves.length];
            const padWave = padWaves[i % padWaves.length];
            const bassWave = (i % 3 === 0) ? 'triangle' : 'sine';
            const patternIdx = (i + Math.floor(i / 4)) % PATTERNS.length;
            TRACK_PROFILES['puzzle-' + i] = {
                label: 'Puzzle #' + i + ' Soundtrack',
                rootMidi,
                scaleIdx,
                tempoMs,
                leadWave,
                padWave,
                bassWave,
                patternIdx,
                arpOctave: (i % 2 === 0) ? 1 : 0,
                pulseIntensity: 0.4 + ((i % 5) * 0.1)
            };
        }
    })();

    let ctx = null;
    let masterGain = null;
    let musicGain = null;
    let sfxGain = null;
    let currentTrackId = null;
    let customTrackLabel = null;
    let stepTimer = null;
    let stepIndex = 0;
    let unlocked = false;

    const settings = {
        masterVolume: 0.8,
        musicVolume: 0.45,
        sfxVolume: 0.75,
        muted: false,
        musicEnabled: true,
        sfxEnabled: true
    };

    function ensureContext() {
        if (!ctx) {
            const AudioCtx = window.AudioContext || window.webkitAudioContext;
            if (!AudioCtx) return null;
            ctx = new AudioCtx();
            masterGain = ctx.createGain();
            musicGain = ctx.createGain();
            sfxGain = ctx.createGain();
            musicGain.connect(masterGain);
            sfxGain.connect(masterGain);
            masterGain.connect(ctx.destination);
            applyVolumes();
        }
        if (ctx.state === 'suspended') {
            ctx.resume().catch(() => {});
        }
        unlocked = true;
        return ctx;
    }

    function applyVolumes() {
        if (!ctx || !masterGain) return;
        const now = ctx.currentTime;
        const m = settings.muted ? 0 : settings.masterVolume;
        const mus = settings.musicEnabled ? settings.musicVolume * 0.32 : 0;
        const sfx = settings.sfxEnabled ? settings.sfxVolume * 0.55 : 0;
        masterGain.gain.setTargetAtTime(m, now, 0.04);
        musicGain.gain.setTargetAtTime(mus, now, 0.08);
        sfxGain.gain.setTargetAtTime(sfx, now, 0.03);
    }

    function midiToFreq(midi) {
        return 440 * Math.pow(2, (midi - 69) / 12);
    }

    function playNote(freq, wave, durationSec, gainLevel, destNode, filterFreq) {
        if (!ctx || !destNode) return;
        const now = ctx.currentTime;
        const osc = ctx.createOscillator();
        const env = ctx.createGain();
        osc.type = wave || 'sine';
        osc.frequency.setValueAtTime(freq, now);

        let lastNode = osc;
        if (filterFreq) {
            const filter = ctx.createBiquadFilter();
            filter.type = 'lowpass';
            filter.frequency.setValueAtTime(filterFreq, now);
            filter.Q.setValueAtTime(1.8, now);
            osc.connect(filter);
            lastNode = filter;
        }
        lastNode.connect(env);
        env.connect(destNode);

        env.gain.setValueAtTime(0.0001, now);
        env.gain.exponentialRampToValueAtTime(Math.max(0.0002, gainLevel), now + 0.018);
        env.gain.exponentialRampToValueAtTime(0.0001, now + Math.max(0.06, durationSec));

        osc.start(now);
        osc.stop(now + durationSec + 0.04);
    }

    function stopSequencer() {
        if (stepTimer) {
            clearInterval(stepTimer);
            stepTimer = null;
        }
    }

    function startSequencer(trackId) {
        stopSequencer();
        const profile = TRACK_PROFILES[trackId] || TRACK_PROFILES.default;
        const scale = SCALES[profile.scaleIdx];
        const pattern = PATTERNS[profile.patternIdx];
        stepIndex = 0;

        const tick = () => {
            if (!ctx || ctx.state !== 'running' || settings.muted || !settings.musicEnabled) return;
            const step = stepIndex++;
            const deg = pattern[step % pattern.length];
            const chordShift = Math.floor(step / 8) % 4;
            const chordRoots = [0, 2, 3, 1];
            const shiftSemi = scale[chordRoots[chordShift] % scale.length];

            const octaveBump = Math.floor(deg / scale.length) + profile.arpOctave;
            const semi = scale[deg % scale.length] + shiftSemi + octaveBump * 12;
            const freq = midiToFreq(profile.rootMidi + semi);
            const durSec = (profile.tempoMs / 1000) * 0.85;

            playNote(freq, profile.leadWave, durSec, 0.22 * profile.pulseIntensity + 0.08, musicGain, 1800);

            // Pad chord every 8 steps
            if (step % 8 === 0) {
                const bassFreq = midiToFreq(profile.rootMidi - 12 + shiftSemi);
                playNote(bassFreq, profile.bassWave, (profile.tempoMs / 1000) * 6.5, 0.26, musicGain, 420);
                const fifthFreq = midiToFreq(profile.rootMidi + shiftSemi + 7);
                playNote(fifthFreq, profile.padWave, (profile.tempoMs / 1000) * 6.5, 0.14, musicGain, 950);
            }
            // Subtle rhythmic tick on beat 4 for competitive & intense puzzles
            if (profile.pulseIntensity > 0.6 && step % 2 === 0) {
                const subFreq = midiToFreq(profile.rootMidi - 24 + shiftSemi);
                playNote(subFreq, 'triangle', 0.09, 0.14, musicGain, 260);
            }
        };

        stepTimer = setInterval(tick, profile.tempoMs);
        tick();
    }

    function playTrack(trackId, customLabel) {
        const nextId = TRACK_PROFILES[trackId] ? trackId : 'default';
        if (customLabel) customTrackLabel = customLabel;
        else if (nextId !== currentTrackId) customTrackLabel = null;
        if (currentTrackId === nextId && stepTimer) {
            updateTrackBadge();
            return;
        }
        currentTrackId = nextId;
        updateTrackBadge();
        if (unlocked) {
            ensureContext();
            startSequencer(currentTrackId);
        }
    }

    function updateTrackBadge() {
        const el = document.getElementById('audio-track-label');
        if (el) {
            const p = TRACK_PROFILES[currentTrackId] || TRACK_PROFILES.default;
            el.textContent = customTrackLabel || p.label;
        }
    }

    function playClick() {
        if (settings.muted || !settings.sfxEnabled) return;
        if (!ensureContext()) return;
        // Crisp futuristic NASA-punk tactile click
        playNote(1180, 'triangle', 0.045, 0.22, sfxGain, 3200);
        setTimeout(() => {
            if (ctx && !settings.muted && settings.sfxEnabled) {
                playNote(1760, 'sine', 0.035, 0.12, sfxGain, 3800);
            }
        }, 14);
    }

    function playCountdownTick(finalGo) {
        if (settings.muted || !settings.sfxEnabled) return;
        if (!ensureContext()) return;
        if (finalGo) {
            playNote(880, 'triangle', 0.28, 0.35, sfxGain, 3000);
            setTimeout(() => playNote(1318.5, 'sine', 0.35, 0.32, sfxGain, 4200), 60);
        } else {
            playNote(523.25, 'sine', 0.14, 0.28, sfxGain, 2000);
        }
    }

    function playSuccess() {
        if (settings.muted || !settings.sfxEnabled) return;
        if (!ensureContext()) return;
        const notes = [523.25, 659.25, 783.99, 1046.5];
        notes.forEach((f, idx) => {
            setTimeout(() => playNote(f, 'triangle', 0.35, 0.28, sfxGain, 3600), idx * 85);
        });
    }

    function playError() {
        if (settings.muted || !settings.sfxEnabled) return;
        if (!ensureContext()) return;
        playNote(220, 'sawtooth', 0.16, 0.22, sfxGain, 900);
        setTimeout(() => playNote(175, 'sawtooth', 0.24, 0.24, sfxGain, 700), 110);
    }

    function playHint() {
        if (settings.muted || !settings.sfxEnabled) return;
        if (!ensureContext()) return;
        playNote(740, 'sine', 0.18, 0.22, sfxGain, 3000);
        setTimeout(() => playNote(1108.7, 'sine', 0.26, 0.20, sfxGain, 3600), 75);
    }

    function configure(newSettings) {
        if (!newSettings) return;
        if (typeof newSettings.masterVolume === 'number') settings.masterVolume = newSettings.masterVolume;
        if (typeof newSettings.musicVolume === 'number') settings.musicVolume = newSettings.musicVolume;
        if (typeof newSettings.sfxVolume === 'number') settings.sfxVolume = newSettings.sfxVolume;
        if (typeof newSettings.muted === 'boolean') settings.muted = newSettings.muted;
        if (typeof newSettings.musicEnabled === 'boolean') settings.musicEnabled = newSettings.musicEnabled;
        if (typeof newSettings.sfxEnabled === 'boolean') settings.sfxEnabled = newSettings.sfxEnabled;
        applyVolumes();
    }

    function unlockOnFirstGesture() {
        if (unlocked) return;
        ensureContext();
        if (currentTrackId) {
            startSequencer(currentTrackId);
        } else {
            playTrack('default');
        }
    }

    // Global unlock + universal button click SFX
    document.addEventListener('pointerdown', function (e) {
        const wasUnlocked = unlocked;
        unlockOnFirstGesture();
        const target = e.target && e.target.closest ? e.target.closest('button, .btn, .clickable, [role="button"], a.nav-link, select') : null;
        if (target && !target.disabled && !target.classList.contains('no-click-sfx')) {
            if (wasUnlocked || ctx) {
                playClick();
            }
        }
    }, { passive: true });

    global.AlgoAudio = {
        playTrack,
        playClick,
        playCountdownTick,
        playSuccess,
        playError,
        playHint,
        configure,
        getTrackLabel: (id) => (TRACK_PROFILES[id] || TRACK_PROFILES.default).label,
        listTrackCount: () => Object.keys(TRACK_PROFILES).length
    };
})(window);
