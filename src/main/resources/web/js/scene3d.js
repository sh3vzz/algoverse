/**
 * AlgoVerse 3D Cosmic Background Engine.
 * - Full-viewport dual-layer interactive 3D renderer:
 *   1) Background GLSL FBM Cosmic Nebula shader (theme- & light/dark-reactive) on WebGL,
 *      with automatic Canvas2D radial nebula fallback if WebGL is unavailable.
 *   2) Foreground interactive 3D geometric engine: rotating wireframe icosahedron,
 *      orbital gyroscopic telemetry rings, 30 constellation star nodes, orbiting satellites,
 *      depth-sorted perspective projection, pointer/touch drag orbit, wheel zoom, and warp streaks
 *      when transitioning between slides.
 */
(function (global) {
    'use strict';

    const THEME_PALETTES = {
        aether: {
            light: { bgTop: '#f4f7fc', bgBot: '#dbe6f7', nebulaA: '#38bdf8', nebulaB: '#f97316', wire: 'rgba(14,116,144,0.34)', node: '#0284c7', accent: '#ea580c' },
            dark:  { bgTop: '#050914', bgBot: '#0f172a', nebulaA: '#06b6d4', nebulaB: '#fb923c', wire: 'rgba(56,189,248,0.42)', node: '#38bdf8', accent: '#fb923c' }
        },
        helios: {
            light: { bgTop: '#fdf7ed', bgBot: '#f5e1c3', nebulaA: '#f59e0b', nebulaB: '#ef4444', wire: 'rgba(180,83,9,0.34)', node: '#d97706', accent: '#e11d48' },
            dark:  { bgTop: '#160d05', bgBot: '#291709', nebulaA: '#fbbf24', nebulaB: '#f87171', wire: 'rgba(251,191,36,0.4)', node: '#fbbf24', accent: '#fb7185' }
        },
        cryo: {
            light: { bgTop: '#eef6fb', bgBot: '#d3e9f6', nebulaA: '#0ea5e9', nebulaB: '#6366f1', wire: 'rgba(3,105,161,0.34)', node: '#0284c7', accent: '#4f46e5' },
            dark:  { bgTop: '#040f1a', bgBot: '#0b1e33', nebulaA: '#22d3ee', nebulaB: '#818cf8', wire: 'rgba(34,211,238,0.42)', node: '#22d3ee', accent: '#a5b4fc' }
        },
        hyperion: {
            light: { bgTop: '#f6f2fd', bgBot: '#e4d9fb', nebulaA: '#8b5cf6', nebulaB: '#ec4899', wire: 'rgba(109,40,217,0.34)', node: '#7c3aed', accent: '#db2777' },
            dark:  { bgTop: '#0d051a', bgBot: '#1b0b33', nebulaA: '#a78bfa', nebulaB: '#f472b6', wire: 'rgba(167,139,250,0.44)', node: '#c084fc', accent: '#f472b6' }
        },
        sakura: {
            light: { bgTop: '#fef3f6', bgBot: '#f8d9e4', nebulaA: '#ec4899', nebulaB: '#8b5cf6', wire: 'rgba(190,24,93,0.32)', node: '#db2777', accent: '#7c3aed' },
            dark:  { bgTop: '#1a0610', bgBot: '#2e0d1d', nebulaA: '#f472b6', nebulaB: '#a78bfa', wire: 'rgba(244,114,182,0.42)', node: '#f472b6', accent: '#c084fc' }
        },
        obsidian: {
            light: { bgTop: '#f1f5f4', bgBot: '#d7e3e0', nebulaA: '#10b981', nebulaB: '#06b6d4', wire: 'rgba(4,120,87,0.34)', node: '#059669', accent: '#0891b2' },
            dark:  { bgTop: '#030807', bgBot: '#091513', nebulaA: '#34d399', nebulaB: '#22d3ee', wire: 'rgba(52,211,153,0.42)', node: '#34d399', accent: '#22d3ee' }
        }
    };

    const config = {
        theme: 'aether',
        colorMode: 'light',
        sensitivity: 1.0,
        invertOrbit: false,
        zoomSensitivity: 1.0,
        graphicsQuality: 'HIGH',
        particleDensity: 1.0,
        glowEnabled: true,
        reducedMotion: false,
        showFps: false
    };

    let bgCanvas = null;
    let gl = null;
    let glProg = null;
    let overlayCanvas = null;
    let ctx2d = null;
    let running = false;
    let width = 1280;
    let height = 720;
    let dpr = 1;

    // 3D Camera / Orbit state
    let rotX = 0.35;
    let rotY = 0.55;
    let velX = 0.0018;
    let velY = 0.0026;
    let zoom = 1.0;
    let warpSpeed = 0.0;
    let dragging = false;
    let lastX = 0;
    let lastY = 0;

    // Geometry data: Icosahedron + 240 Deep-space stars
    const PHI = (1 + Math.sqrt(5)) / 2;
    const RAW_VERTS = [
        [-1, PHI, 0], [1, PHI, 0], [-1, -PHI, 0], [1, -PHI, 0],
        [0, -1, PHI], [0, 1, PHI], [0, -1, -PHI], [0, 1, -PHI],
        [PHI, 0, -1], [PHI, 0, 1], [-PHI, 0, -1], [-PHI, 0, 1]
    ].map(v => {
        const len = Math.hypot(v[0], v[1], v[2]);
        return [v[0] / len, v[1] / len, v[2] / len];
    });
    const ICO_EDGES = [
        [0, 11], [0, 5], [0, 1], [0, 7], [0, 10], [1, 5], [5, 11], [11, 10], [10, 7], [7, 1],
        [3, 9], [3, 4], [3, 2], [3, 6], [3, 8], [4, 9], [2, 4], [6, 2], [8, 6], [9, 8],
        [1, 9], [5, 4], [11, 2], [10, 6], [7, 8], [9, 5], [4, 11], [2, 10], [6, 7], [8, 1]
    ];

    const STARS = [];
    for (let i = 0; i < 240; i++) {
        STARS.push({
            x: (Math.random() - 0.5) * 2.4,
            y: (Math.random() - 0.5) * 2.4,
            z: Math.random() * 2.0 + 0.2,
            size: Math.random() * 1.9 + 0.6,
            isPuzzleNode: i < 30
        });
    }

    // FPS tracking
    let fpsFrames = 0;
    let fpsLast = performance.now();
    let fpsValue = 60;

    function getPalette() {
        const t = THEME_PALETTES[config.theme] || THEME_PALETTES.aether;
        return t[config.colorMode === 'dark' ? 'dark' : 'light'];
    }

    function hexToRgb01(hex) {
        const clean = hex.replace('#', '');
        const num = parseInt(clean, 16);
        return [((num >> 16) & 255) / 255, ((num >> 8) & 255) / 255, (num & 255) / 255];
    }

    function initWebGL() {
        if (!bgCanvas) return;
        try {
            gl = bgCanvas.getContext('webgl', { alpha: false, antialias: false, powerPreference: 'low-power' });
            if (!gl) return;
            const vsSrc = 'attribute vec2 a_pos; varying vec2 v_uv; void main(){ v_uv = a_pos * 0.5 + 0.5; gl_Position = vec4(a_pos, 0.0, 1.0); }';
            const fsSrc = [
                'precision mediump float;',
                'varying vec2 v_uv;',
                'uniform float u_time;',
                'uniform vec2 u_res;',
                'uniform vec3 u_bgTop;',
                'uniform vec3 u_bgBot;',
                'uniform vec3 u_nebA;',
                'uniform vec3 u_nebB;',
                'uniform vec2 u_orbit;',
                'float hash(vec2 p){ return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123); }',
                'float noise(vec2 p){ vec2 i = floor(p); vec2 f = fract(p); vec2 u = f*f*(3.0-2.0*f);',
                '  return mix(mix(hash(i), hash(i+vec2(1.0,0.0)), u.x), mix(hash(i+vec2(0.0,1.0)), hash(i+vec2(1.0,1.0)), u.x), u.y); }',
                'float fbm(vec2 p){ float v = 0.0; float a = 0.5; for(int i=0;i<4;i++){ v += a * noise(p); p *= 2.02; a *= 0.5; } return v; }',
                'void main(){',
                '  vec2 uv = (v_uv - 0.5) * vec2(u_res.x / max(1.0, u_res.y), 1.0);',
                '  vec2 shift = u_orbit * 0.14;',
                '  float n1 = fbm(uv * 2.1 + shift + vec2(u_time * 0.035, -u_time * 0.025));',
                '  float n2 = fbm(uv * 3.4 - shift * 0.7 + vec2(-u_time * 0.02, u_time * 0.03) + n1 * 0.6);',
                '  vec3 base = mix(u_bgBot, u_bgTop, smoothstep(0.0, 1.0, v_uv.y));',
                '  float glowA = smoothstep(0.32, 0.88, n1) * 0.34;',
                '  float glowB = smoothstep(0.42, 0.92, n2) * 0.28;',
                '  vec3 col = mix(base, u_nebA, glowA);',
                '  col = mix(col, u_nebB, glowB);',
                '  float radial = 1.0 - smoothstep(0.15, 0.95, length(uv));',
                '  col += u_nebA * radial * 0.06;',
                '  gl_FragColor = vec4(col, 1.0);',
                '}'
            ].join('\n');

            const compile = (type, src) => {
                const s = gl.createShader(type);
                gl.shaderSource(s, src);
                gl.compileShader(s);
                return gl.getShaderParameter(s, gl.COMPILE_STATUS) ? s : null;
            };
            const vs = compile(gl.VERTEX_SHADER, vsSrc);
            const fs = compile(gl.FRAGMENT_SHADER, fsSrc);
            if (!vs || !fs) {
                gl = null;
                return;
            }
            glProg = gl.createProgram();
            gl.attachShader(glProg, vs);
            gl.attachShader(glProg, fs);
            gl.linkProgram(glProg);
            if (!gl.getProgramParameter(glProg, gl.LINK_STATUS)) {
                gl = null;
                return;
            }
            gl.useProgram(glProg);
            const buf = gl.createBuffer();
            gl.bindBuffer(gl.ARRAY_BUFFER, buf);
            gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, -1, 1, 1, -1, 1, 1]), gl.STATIC_DRAW);
            const loc = gl.getAttribLocation(glProg, 'a_pos');
            gl.enableVertexAttribArray(loc);
            gl.vertexAttribPointer(loc, 2, gl.FLOAT, false, 0, 0);
        } catch (e) {
            gl = null;
        }
    }

    function resize() {
        width = window.innerWidth || 1280;
        height = window.innerHeight || 720;
        const cap = config.graphicsQuality === 'LOW' ? 1 : (config.graphicsQuality === 'ULTRA' ? Math.min(2, window.devicePixelRatio || 1) : Math.min(1.5, window.devicePixelRatio || 1));
        dpr = cap;
        if (bgCanvas) {
            bgCanvas.width = Math.max(1, Math.floor(width * (config.graphicsQuality === 'LOW' ? 0.5 : 0.75)));
            bgCanvas.height = Math.max(1, Math.floor(height * (config.graphicsQuality === 'LOW' ? 0.5 : 0.75)));
            if (gl) gl.viewport(0, 0, bgCanvas.width, bgCanvas.height);
        }
        if (overlayCanvas) {
            overlayCanvas.width = Math.floor(width * dpr);
            overlayCanvas.height = Math.floor(height * dpr);
            if (ctx2d) ctx2d.setTransform(dpr, 0, 0, dpr, 0, 0);
        }
    }

    function projectPoint(x, y, z, cx, cy, scale) {
        const cosX = Math.cos(rotX), sinX = Math.sin(rotX);
        const cosY = Math.cos(rotY), sinY = Math.sin(rotY);

        // Rotate Y then X
        const x1 = x * cosY - z * sinY;
        const z1 = x * sinY + z * cosY;
        const y2 = y * cosX - z1 * sinX;
        const z2 = y * sinX + z1 * cosX;

        const fov = 3.2;
        const depth = fov + z2;
        if (depth <= 0.25) return null;
        const factor = (fov / depth) * scale * zoom;
        return { x: cx + x1 * factor, y: cy + y2 * factor, z: z2, factor };
    }

    function renderFrame(now) {
        if (!running) return;
        requestAnimationFrame(renderFrame);

        const t = now * 0.001;
        const pal = getPalette();

        // Motion physics
        if (!config.reducedMotion) {
            rotY += velY + (warpSpeed * 0.04);
            rotX += velX;
            velX *= 0.96;
            velY = velY * 0.96 + 0.0022 * 0.04;
        }
        warpSpeed *= 0.91;

        // 1) Render WebGL Nebula or Canvas2D fallback
        if (gl && glProg) {
            gl.useProgram(glProg);
            const setVec3 = (name, hex) => {
                const rgb = hexToRgb01(hex);
                gl.uniform3f(gl.getUniformLocation(glProg, name), rgb[0], rgb[1], rgb[2]);
            };
            gl.uniform1f(gl.getUniformLocation(glProg, 'u_time'), config.reducedMotion ? 1.0 : t);
            gl.uniform2f(gl.getUniformLocation(glProg, 'u_res'), bgCanvas.width, bgCanvas.height);
            gl.uniform2f(gl.getUniformLocation(glProg, 'u_orbit'), Math.sin(rotY), Math.sin(rotX));
            setVec3('u_bgTop', pal.bgTop);
            setVec3('u_bgBot', pal.bgBot);
            setVec3('u_nebA', pal.nebulaA);
            setVec3('u_nebB', pal.nebulaB);
            gl.drawArrays(gl.TRIANGLES, 0, 6);
        } else if (bgCanvas) {
            const bctx = bgCanvas.getContext('2d');
            if (bctx) {
                const grad = bctx.createLinearGradient(0, 0, 0, bgCanvas.height);
                grad.addColorStop(0, pal.bgTop);
                grad.addColorStop(1, pal.bgBot);
                bctx.fillStyle = grad;
                bctx.fillRect(0, 0, bgCanvas.width, bgCanvas.height);
            }
        }

        // 2) Render 3D Starfield, Gyro Rings & Wireframe Polyhedron on overlayCanvas
        if (ctx2d) {
            ctx2d.clearRect(0, 0, width, height);
            const cx = width * 0.5;
            const cy = height * 0.5;
            const minDim = Math.min(width, height);
            const radiusScale = minDim * 0.25;

            const densityFactor = config.graphicsQuality === 'LOW' ? 0.35
                : (config.graphicsQuality === 'MEDIUM' ? 0.65
                : (config.graphicsQuality === 'ULTRA' ? 1.0 : 0.85));
            const maxStars = Math.floor(STARS.length * Math.min(1, densityFactor * config.particleDensity));

            for (let i = 0; i < maxStars; i++) {
                const s = STARS[i];
                if (!config.reducedMotion) {
                    s.z -= 0.0018 + warpSpeed * 0.055;
                    if (s.z <= 0.08) s.z += 2.1;
                }
                const px = cx + ((s.x + Math.sin(rotY) * 0.22) / s.z) * width * 0.45 * zoom;
                const py = cy + ((s.y + Math.sin(rotX) * 0.22) / s.z) * height * 0.45 * zoom;
                if (px < -10 || px > width + 10 || py < -10 || py > height + 10) continue;

                const alpha = Math.max(0.15, Math.min(0.85, (2.2 - s.z) * 0.45));
                ctx2d.fillStyle = s.isPuzzleNode ? pal.accent : pal.node;
                ctx2d.globalAlpha = alpha * (config.colorMode === 'light' ? 0.52 : 0.78);
                if (warpSpeed > 0.06) {
                    ctx2d.strokeStyle = ctx2d.fillStyle;
                    ctx2d.lineWidth = s.size * 0.8;
                    ctx2d.beginPath();
                    ctx2d.moveTo(px, py);
                    ctx2d.lineTo(px + (px - cx) * warpSpeed * 0.28, py + (py - cy) * warpSpeed * 0.28);
                    ctx2d.stroke();
                } else {
                    ctx2d.beginPath();
                    ctx2d.arc(px, py, s.size * (1.2 - s.z * 0.3), 0, Math.PI * 2);
                    ctx2d.fill();
                }
            }
            ctx2d.globalAlpha = 1;

            // Gyroscopic Orbital Rings (skip on LOW to save fill-rate)
            if (config.graphicsQuality !== 'LOW') {
                const drawRing = (tilt, rMul, color, segs) => {
                    ctx2d.strokeStyle = color;
                    ctx2d.lineWidth = 1.15;
                    ctx2d.beginPath();
                    let first = true;
                    for (let k = 0; k <= segs; k++) {
                        const a = (k / segs) * Math.PI * 2 + (config.reducedMotion ? 0 : t * 0.22 * tilt);
                        const rx = Math.cos(a) * rMul;
                        const ry = Math.sin(a) * rMul * Math.cos(tilt);
                        const rz = Math.sin(a) * rMul * Math.sin(tilt);
                        const p = projectPoint(rx, ry, rz, cx, cy, radiusScale);
                        if (!p) continue;
                        if (first) { ctx2d.moveTo(p.x, p.y); first = false; } else ctx2d.lineTo(p.x, p.y);
                    }
                    ctx2d.stroke();
                };
                ctx2d.globalAlpha = config.colorMode === 'light' ? 0.22 : 0.36;
                drawRing(0.85, 1.48, pal.node, 48);
                drawRing(-0.72, 1.72, pal.accent, 48);
                ctx2d.globalAlpha = 1;
            }

            // Wireframe 3D Icosahedron core
            const proj = RAW_VERTS.map(v => projectPoint(v[0], v[1], v[2], cx, cy, radiusScale));
            ctx2d.strokeStyle = pal.wire;
            ctx2d.lineWidth = config.glowEnabled ? 1.45 : 1.0;
            for (let e = 0; e < ICO_EDGES.length; e++) {
                const a = proj[ICO_EDGES[e][0]];
                const b = proj[ICO_EDGES[e][1]];
                if (!a || !b) continue;
                ctx2d.beginPath();
                ctx2d.moveTo(a.x, a.y);
                ctx2d.lineTo(b.x, b.y);
                ctx2d.stroke();
            }

            // Glowing vertex nodes
            for (let v = 0; v < proj.length; v++) {
                const p = proj[v];
                if (!p) continue;
                ctx2d.fillStyle = (v % 3 === 0) ? pal.accent : pal.node;
                ctx2d.globalAlpha = Math.max(0.25, Math.min(0.95, 0.72 - p.z * 0.25));
                ctx2d.beginPath();
                ctx2d.arc(p.x, p.y, 3.2 * zoom, 0, Math.PI * 2);
                ctx2d.fill();
            }
            ctx2d.globalAlpha = 1;
        }

        // 3) FPS update
        fpsFrames++;
        if (now - fpsLast >= 500) {
            fpsValue = Math.round((fpsFrames * 1000) / (now - fpsLast));
            fpsFrames = 0;
            fpsLast = now;
            const fpsEl = document.getElementById('fps-badge');
            if (fpsEl) {
                fpsEl.style.display = config.showFps ? 'inline-flex' : 'none';
                fpsEl.textContent = fpsValue + ' FPS';
            }
        }
    }

    function bindInput() {
        window.addEventListener('resize', resize);
        document.addEventListener('pointerdown', (e) => {
            if (e.target && e.target.closest && e.target.closest('button, input, select, textarea, a, .card, .popover, .modal-box')) return;
            dragging = true;
            lastX = e.clientX;
            lastY = e.clientY;
        });
        document.addEventListener('pointermove', (e) => {
            if (!dragging) return;
            const dx = e.clientX - lastX;
            const dy = e.clientY - lastY;
            lastX = e.clientX;
            lastY = e.clientY;
            const dir = config.invertOrbit ? -1 : 1;
            const s = 0.004 * config.sensitivity * dir;
            velY = dx * s;
            velX = dy * s;
            rotY += velY;
            rotX += velX;
        });
        document.addEventListener('pointerup', () => { dragging = false; });
        document.addEventListener('wheel', (e) => {
            if (e.target && e.target.closest && e.target.closest('.scrollable, .slide.active, .modal-box, .popover')) return;
            zoom = Math.max(0.6, Math.min(1.65, zoom - e.deltaY * 0.0005 * config.zoomSensitivity));
        }, { passive: true });
    }

    function init() {
        bgCanvas = document.getElementById('bg-webgl');
        overlayCanvas = document.getElementById('bg-3d-overlay');
        if (overlayCanvas) ctx2d = overlayCanvas.getContext('2d');
        initWebGL();
        resize();
        bindInput();
        running = true;
        requestAnimationFrame(renderFrame);
    }

    function triggerWarp() {
        if (!config.reducedMotion) {
            warpSpeed = 1.0;
        }
    }

    function configure(newSettings) {
        if (!newSettings) return;
        const keys = ['theme', 'colorMode', 'sensitivity', 'invertOrbit', 'zoomSensitivity',
            'graphicsQuality', 'particleDensity', 'glowEnabled', 'reducedMotion', 'showFps'];
        let needResize = false;
        keys.forEach(k => {
            if (newSettings[k] !== undefined) {
                if (k === 'graphicsQuality' && config[k] !== newSettings[k]) needResize = true;
                config[k] = newSettings[k];
            }
        });
        if (needResize) resize();
    }

    global.AlgoScene3D = {
        init,
        configure,
        triggerWarp,
        getFPS: () => fpsValue
    };
})(window);
