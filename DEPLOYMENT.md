# AlgoVerse Free Cloud Deployment Guide (Vercel + Docker Java + Free Cloud DB)

This setup gives you a permanent public link like `https://algoverse-arena.vercel.app` that your friends can open from **any phone, Wi-Fi, or mobile data network**, while keeping:
- **100% pure Java 17+** backend (all 12 custom DSA structures, all 30 Levitin puzzles, live SSE multiplayer rooms)
- **Permanent user accounts, XP, friends & leaderboards** that survive free-host restarts via free **Upstash Redis** (or Firebase Realtime Database)

---

## Step 1 — Push AlgoVerse to GitHub

Create an empty repository on GitHub (e.g. `algoverse`), then run these commands inside `C:\Users\hp\.gemini\antigravity\scratch\AlgoVerse`:

```powershell
git init
git add .
git commit -m "Initial AlgoVerse cloud-ready commit"
git branch -M main
git remote add origin https://github.com/<YOUR_USERNAME>/algoverse.git
git push -u origin main
```

---

## Step 2 — Set Up Free Cloud Persistence (No Credit Card)

### Option A (Recommended): Upstash Redis REST
1. Sign up free at https://upstash.com -> **Create Database** (Free tier).
2. Open the database details and copy:
   - `UPSTASH_REDIS_REST_URL`
   - `UPSTASH_REDIS_REST_TOKEN`

### Option B (Alternative): Firebase Realtime Database
1. Create a free project at https://console.firebase.google.com -> **Realtime Database** -> **Create Database**.
2. Set these env vars on your Java backend host instead:
   - `FIREBASE_DB_URL` (e.g. `https://<project>-default-rtdb.firebaseio.com`)
   - `FIREBASE_AUTH_SECRET` (optional legacy secret if rules require auth)

> **Note:** When running locally in IntelliJ IDEA without those env vars, AlgoVerse automatically stays in `LOCAL_ONLY (data/store.json)` mode.

---

## Step 3 — Deploy the Free Java Docker Backend

### Option A: Render Free Docker Web Service (Recommended with `render.yaml`)
1. Go to https://dashboard.render.com -> **New +** -> **Blueprint** (or **Web Service**).
2. Connect your GitHub `algoverse` repo — Render detects [`render.yaml`](render.yaml) and [`Dockerfile`](Dockerfile) automatically.
3. Fill in the two secret env vars from Step 2:
   - `UPSTASH_REDIS_REST_URL`
   - `UPSTASH_REDIS_REST_TOKEN`
4. Deploy and wait ~2 minutes. Copy your backend URL, e.g.:
   `https://algoverse-backend.onrender.com`
5. Test `https://algoverse-backend.onrender.com/api/health` -> should return `{"status":"ok",...}`.

### Option B: Hugging Face Spaces (Free Docker Space, stays awake up to 48h idle)
1. Go to https://huggingface.co/spaces -> **Create new Space** -> **Docker** (Blank), Free CPU Basic.
2. Push your files (or upload repo files) and add a Space `README.md` YAML header containing `sdk: docker` and `app_port: 7860`.
3. Under **Settings -> Variables and secrets**, set:
   - `PORT=7860`
   - `DATA_DIR=/app/data`
   - `UPSTASH_REDIS_REST_URL`
   - `UPSTASH_REDIS_REST_TOKEN`
4. Your backend URL will be `https://<your-username>-<space-name>.hf.space`.

---

## Step 4 — Keep Free Render Backend Awake 24/7
Render free web services sleep after 15 minutes of inactivity. To keep AlgoVerse responsive immediately:
1. Create a free account at https://cron-job.org (or https://uptimerobot.com).
2. Add a monitor/cron hitting `https://<your-backend-url>/api/health` (GET or HEAD) every **14 minutes**.

---

## Step 5 — Deploy the Frontend to Vercel (`https://<your-app>.vercel.app`)
1. Open [`src/main/resources/web/js/config.js`](src/main/resources/web/js/config.js) and set your backend URL (**no trailing slash**):
   ```js
   window.ALGOVERSE_API_BASE = 'https://algoverse-backend.onrender.com';
   ```
2. Commit and push the edit to GitHub:
   ```powershell
   git add src/main/resources/web/js/config.js
   git commit -m "Configure cloud backend URL for Vercel"
   git push
   ```
3. Go to https://vercel.com -> **Add New Project** -> import your `algoverse` GitHub repository.
4. Vercel automatically reads [`vercel.json`](vercel.json) (`outputDirectory: src/main/resources/web`, no build step needed).
5. Click **Deploy** — you now have a permanent public HTTPS link like `https://algoverse.vercel.app`!

> **Tip:** To revert to local IntelliJ mode after pushing to Vercel, simply leave `window.ALGOVERSE_API_BASE = ''` on a local branch, or pass `window.ALGOVERSE_API_BASE` only when deploying.
