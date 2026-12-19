/**
 * AlgoVerse Frontend Deployment Configuration.
 *
 * - For local IntelliJ / LAN usage: leave empty ('') so API calls go to the same host.
 * - For Vercel public frontend + Render / Hugging Face Docker backend:
 *   replace '' with your deployed Java backend base URL (NO trailing slash), for example:
 *     window.ALGOVERSE_API_BASE = 'https://algoverse-backend.onrender.com';
 *   or:
 *     window.ALGOVERSE_API_BASE = 'https://yourname-algoverse.hf.space';
 */
window.ALGOVERSE_API_BASE = 'https://algoverse-backend.onrender.com';
