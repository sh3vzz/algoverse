---
title: AlgoVerse Backend
emoji: 🚀
colorFrom: blue
colorTo: indigo
sdk: docker
app_port: 7860
pinned: false
---

# AlgoVerse — 3D Cosmic Algorithmic Puzzle Arena

Pure Java 17+ zero-dependency web application for a **Data Structures & Algorithms (DSA)** course assignment implementing **Questions #1 to #30 (pages 32–39)** from *Algorithmic Puzzles* by Anany & Maria Levitin (2011).

---

## How to Run in IntelliJ IDEA

1. Open **IntelliJ IDEA** -> **File -> Open...** -> select the `AlgoVerse` folder.
2. If IntelliJ asks for a Project SDK, open **File -> Project Structure -> Project -> SDK** and pick JDK 17 (or newer, e.g. JDK 21 / 25).
3. Select the preconfigured run configuration **`AlgoVerse Server (Port 8080)`** at the top right and click **Run** (Shift+F10).
4. Open **`http://localhost:8080`** in your browser.

### One-Click Command Line Launch (Windows)
Double-click `run.bat` (or run `.\run.bat` in PowerShell / CMD).

### Playing Concurrently on Mobile & Multiple Devices
- The server binds to `0.0.0.0:8080` and prints your LAN URL on startup (e.g. `http://192.168.x.x:8080`).
- Open that URL on any mobile phone or second laptop on the same Wi-Fi network (if Windows Defender Firewall prompts on first run, allow Java access on Private networks).
- To test **2 accounts simultaneously in one browser**: uncheck **"Stay signed in on this browser"** at login so each tab stores its own independent `sessionStorage` token.

---

## Key Features
- **30 Levitin Puzzles (#1–#30, pp. 32–39)**: Interactive boards, SVG graphs, scales, river crossings, DP grids, pyramids, and checkers with 3 free hints + 2 paid Cosmic Credit hints, save & resume checkpoints, 3s pre-start countdown, slow-time hint nudge, full-screen compliment + confetti overlay, and relative speed scoring.
- **Competitive Multiplayer Rooms**: Join non-friend operative rooms by code or public listing, create custom/random-by-difficulty rooms with validity timers and win counts, host-locked start, real-time SSE leading-player sidebar, `CustomQueue` puzzle skip-and-retry, and heavy-penalty (`-250 XP`, `-50 CR`) withdrawal after skipping.
- **3D Cosmic NASA-Punk UI & 32 Musical Soundtracks**: Default Aether NASA-Punk Light theme + 5 more 3D Light/Dark themes (`helios`, `cryo`, `hyperion`, `sakura`, `obsidian`), interactive WebGL FBM nebula + 3D wireframe scene, CSS 3D orbital puzzle carousel, button click SFX, and 32 distinct Web Audio tracks (`default`, `puzzle-1..30`, `competitive`).
- **Simulation Notice**: Daily plan upgrades, Cosmic Credit top-ups, and linked external social accounts (`google`, `github`, `linkedin`, `x`, `discord`, `instagram`) are simulated locally inside `data/store.json` with zero external billing or OAuth keys.
