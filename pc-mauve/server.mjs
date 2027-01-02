import http from "node:http";
import fs from "node:fs";
import os from "node:os";
import crypto from "node:crypto";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { Readable } from "node:stream";
import { spawn, execFileSync } from "node:child_process";
import {
  authRegister,
  authSignIn,
  authRefresh,
  authSendPasswordReset,
  authUpdateDisplayName,
  firestorePullSnapshot,
  firestorePushChanges,
  getOrCreateDeviceState,
  persistDeviceSession,
  clearDeviceSession,
  loadOwnerDiskData,
  saveOwnerDiskData
} from "./firebase-cloud.mjs";
import { createDesktopUpdater } from "./updater.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PUBLIC_DIR = path.join(__dirname, "public");
const PORT = Number(process.env.MAUVE_PORT || 4177);
const APP_VERSION = (() => {
  try {
    return JSON.parse(fs.readFileSync(path.join(__dirname, "package.json"), "utf8")).version || "1.3.4";
  } catch {
    return "1.3.4";
  }
})();
const desktopUpdater = createDesktopUpdater(APP_VERSION);

// ========================
// Seamless LAN Handoff (#14 / #84) — PIN-protected, strictly isolated from local-only APIs
// ========================
const HANDOFF_PIN_FILE = path.join(os.homedir(), ".mauve-handoff-pin");
function loadOrCreateHandoffPin() {
  try {
    const saved = fs.readFileSync(HANDOFF_PIN_FILE, "utf8").trim();
    if (/^\d{6}$/.test(saved)) return saved;
  } catch { /* generate new */ }
  const fresh = String(crypto.randomInt(100000, 1000000));
  try { fs.writeFileSync(HANDOFF_PIN_FILE, fresh, { encoding: "utf8", mode: 0o600 }); } catch { /* ignore */ }
  return fresh;
}
let handoffPin = loadOrCreateHandoffPin();
let latestHandoff = null;

function rotateHandoffPin() {
  handoffPin = String(crypto.randomInt(100000, 1000000));
  try { fs.writeFileSync(HANDOFF_PIN_FILE, handoffPin, { encoding: "utf8", mode: 0o600 }); } catch { /* ignore */ }
  return handoffPin;
}

function getLanIpv4Addresses() {
  const out = [];
  const ifaces = os.networkInterfaces();
  for (const entries of Object.values(ifaces)) {
    for (const info of entries || []) {
      if (info && info.family === "IPv4" && !info.internal) {
        out.push(info.address);
      }
    }
  }
  return out;
}

function isLoopbackRemote(req) {
  const raw = String(req.socket?.remoteAddress || "").trim();
  return raw === "127.0.0.1" || raw === "::1" || raw === "::ffff:127.0.0.1";
}

function verifyHandoffPin(req, reqUrl) {
  const supplied = String(req.headers["x-mauve-pin"] || reqUrl.searchParams.get("pin") || "").trim();
  if (!supplied || supplied.length !== handoffPin.length) return false;
  try {
    return crypto.timingSafeEqual(Buffer.from(supplied, "utf8"), Buffer.from(handoffPin, "utf8"));
  } catch {
    return false;
  }
}

const MAX_CACHE_ENTRIES = 150;
const SEARCH_CACHE_TTL_MS = 5 * 60 * 1000;
const STREAMS_CACHE_TTL_MS = 10 * 60 * 1000;
const searchCache = new Map();
const streamsCache = new Map();
const inFlightStreams = new Map();
const inFlightDetails = new Map();

function getCached(cache, key, ttlMs) {
  const entry = cache.get(key);
  if (!entry) return undefined;
  if (Date.now() - entry.at > ttlMs) {
    cache.delete(key);
    return undefined;
  }
  return entry.value;
}

function setCached(cache, key, value) {
  if (cache.size >= MAX_CACHE_ENTRIES) {
    const oldestKey = cache.keys().next().value;
    if (oldestKey !== undefined) cache.delete(oldestKey);
  }
  cache.set(key, { at: Date.now(), value });
}

const CHROME_UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";
const IPAD_SAFARI_UA =
  "Mozilla/5.0 (iPad; CPU OS 9_3_5 like Mac OS X) AppleWebKit/601.1.46 (KHTML, like Gecko) Version/9.0 Mobile/13G36 Safari/601.1";

// ========================
// Offline Movie Downloads (MP4 streaming to disk + HTTP 206 local playback)
// ========================
const DOWNLOADS_DIR = path.join(
  process.env.APPDATA ? path.join(process.env.APPDATA, "Mauve") : path.join(os.homedir(), ".mauve"),
  "downloads"
);
const DOWNLOADS_INDEX_FILE = path.join(DOWNLOADS_DIR, "downloads_index.json");
const activeDownloadControllers = new Map(); // id -> AbortController

function ensureDownloadsDir() {
  try { fs.mkdirSync(DOWNLOADS_DIR, { recursive: true }); } catch { /* ignore */ }
}

function loadDownloadsIndex() {
  ensureDownloadsDir();
  try {
    const raw = fs.readFileSync(DOWNLOADS_INDEX_FILE, "utf8");
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return parsed.filter((it) => {
      if (!it || !it.id) return false;
      if (it.status === "completed") {
        const fp = path.join(DOWNLOADS_DIR, it.fileName || "");
        if (!fs.existsSync(fp)) return false;
      }
      return true;
    });
  } catch {
    return [];
  }
}

let downloadsList = loadDownloadsIndex().map((it) =>
  it.status === "downloading" ? { ...it, status: "failed", error: "Загрузка прервана" } : it
);

function saveDownloadsIndex() {
  ensureDownloadsDir();
  try {
    fs.writeFileSync(DOWNLOADS_INDEX_FILE, JSON.stringify(downloadsList, null, 2), "utf8");
  } catch { /* ignore */ }
}

function decodeTurboPayloadFromHtml(html) {
  const m = String(html || "").match(/new\s+Player\s*\(\s*["']([^"']+)["']/);
  if (!m) return null;
  const raw = m[1];
  const eyj = raw.indexOf("eyJ");
  if (eyj < 0) return null;
  const clean = raw
    .slice(eyj)
    .replace(/\/\/[A-Za-z0-9+/]{4,24}=+/g, "")
    .replace(/\s+/g, "");
  try {
    return JSON.parse(Buffer.from(clean, "base64").toString("utf8"));
  } catch {
    return null;
  }
}

function extractMp4MapFromFileStr(fileStr) {
  const out = {};
  const s = String(fileStr || "").replace(/\\\//g, "/");
  for (const m of s.matchAll(/\[(\d{3,4})p\]((?:https?:)?\/\/[^\s,"'<>\]]+\.mp4[^\s,"'<>\]]*)/gi)) {
    const q = Number(m[1]);
    const u = m[2].startsWith("//") ? `https:${m[2]}` : m[2];
    if (q > 0 && isSafePublicHttpOrigin(u)) out[q] = u;
  }
  return out;
}

function pickBestMp4Quality(mp4Map, targetQuality = 720) {
  const keys = Object.keys(mp4Map || {}).map(Number).filter((n) => n > 0).sort((a, b) => a - b);
  if (!keys.length) return { quality: 0, url: "" };
  if (mp4Map[targetQuality]) return { quality: targetQuality, url: mp4Map[targetQuality] };
  let chosen = keys[0];
  for (const k of keys) {
    if (k <= targetQuality) chosen = k;
  }
  return { quality: chosen, url: mp4Map[chosen] };
}

async function resolveTurboDirectInfo(turboUrl, referer, preferredQuality = 720) {
  if (!turboUrl || !isSafePublicHttpOrigin(turboUrl)) return null;
  try {
    const r = await fetch(turboUrl, {
      headers: {
        "User-Agent": IPAD_SAFARI_UA,
        Accept: "text/html,*/*",
        ...(referer ? { Referer: referer } : {})
      },
      signal: AbortSignal.timeout(7500)
    });
    if (!r.ok) return null;
    const html = await r.text();
    const cfg = decodeTurboPayloadFromHtml(html);
    if (!cfg || !cfg.file) return null;

    let dubs = [];
    if (typeof cfg.file === "string") {
      const mp4s = extractMp4MapFromFileStr(cfg.file);
      if (Object.keys(mp4s).length) dubs.push({ title: "Основная", mp4s });
    } else if (Array.isArray(cfg.file)) {
      const first = cfg.file[0];
      if (first && Array.isArray(first.folder)) {
        // Series: pick Season 1 Episode 1 dubs
        const ep0 = first.folder[0];
        const epDubs = Array.isArray(ep0?.folder) ? ep0.folder : (ep0 ? [ep0] : []);
        for (const d of epDubs) {
          const mp4s = extractMp4MapFromFileStr(d?.file);
          if (Object.keys(mp4s).length) dubs.push({ title: String(d?.title || "Основная"), mp4s });
        }
      } else {
        for (const d of cfg.file) {
          const mp4s = extractMp4MapFromFileStr(d?.file);
          if (Object.keys(mp4s).length) dubs.push({ title: String(d?.title || "Основная"), mp4s });
        }
      }
    }
    if (!dubs.length) return null;
    const primary = dubs[0];
    const picked = pickBestMp4Quality(primary.mp4s, preferredQuality);
    if (!picked.url) return null;
    return {
      audioName: primary.title,
      quality: picked.quality,
      mp4Url: picked.url,
      mp4Qualities: primary.mp4s,
      dubs
    };
  } catch {
    return null;
  }
}

async function startOfflineDownloadJob({ kpId, title, posterUrl, quality = 720, mp4Url = "", audioName = "" }) {
  const cleanId = String(kpId || "").trim();
  if (!/^\d+$/.test(cleanId)) throw new Error("Некорректный ID фильма");

  const id = `${cleanId}_q${quality}`;
  const existingCtrl = activeDownloadControllers.get(id);
  if (existingCtrl) {
    try { existingCtrl.abort(); } catch { /* ignore */ }
    activeDownloadControllers.delete(id);
  }

  let resolvedUrl = mp4Url;
  let resolvedQuality = Number(quality) || 720;
  let resolvedAudio = audioName || "";

  if (!resolvedUrl || !isSafePublicHttpOrigin(resolvedUrl)) {
    const origins = await getLiveMirrorOrigins();
    const { rawData, usedOrigin } = await raceMirrorStreams(origins, cleanId);
    const turbo = rawData.find((x) => /turbo/i.test(String(x?.type || "")) && x.iframeUrl);
    if (!turbo) throw new Error("Прямой MP4 поток для скачивания не найден для этого фильма");
    const tu = turbo.iframeUrl.trim().startsWith("//") ? `https:${turbo.iframeUrl.trim()}` : turbo.iframeUrl.trim();
    const info = await resolveTurboDirectInfo(tu, `${usedOrigin}/`, resolvedQuality);
    if (!info?.mp4Url) throw new Error("Не удалось получить MP4 ссылку для скачивания");
    resolvedUrl = info.mp4Url;
    resolvedQuality = info.quality || resolvedQuality;
    resolvedAudio = info.audioName || resolvedAudio;
  }

  ensureDownloadsDir();
  const fileName = `${id}.mp4`;
  const destPath = path.join(DOWNLOADS_DIR, fileName);
  const partPath = `${destPath}.part`;

  const entry = {
    id,
    kpId: cleanId,
    title: String(title || `Фильм #${cleanId}`),
    posterUrl: String(posterUrl || normalizePosterUrl("", cleanId)),
    quality: resolvedQuality,
    audioName: resolvedAudio,
    fileName,
    status: "downloading",
    progress: 0,
    downloadedBytes: 0,
    totalBytes: 0,
    createdAt: Date.now(),
    error: ""
  };
  downloadsList = [entry, ...downloadsList.filter((d) => d.id !== id)];
  saveDownloadsIndex();

  const controller = new AbortController();
  activeDownloadControllers.set(id, controller);

  (async () => {
    let ws = null;
    try {
      const resp = await fetch(resolvedUrl, {
        headers: {
          "User-Agent": IPAD_SAFARI_UA,
          Referer: "https://obrut.show/"
        },
        signal: controller.signal
      });
      if (!resp.ok || !resp.body) {
        throw new Error(`HTTP ${resp.status}`);
      }
      const total = Number(resp.headers.get("content-length")) || 0;
      entry.totalBytes = total;
      ws = fs.createWriteStream(partPath);
      const reader = resp.body.getReader();
      let written = 0;
      let lastSave = 0;

      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        if (value && value.byteLength > 0) {
          if (!ws.write(Buffer.from(value))) {
            await new Promise((r) => ws.once("drain", r));
          }
          written += value.byteLength;
          entry.downloadedBytes = written;
          if (total > 0) {
            entry.progress = Math.min(0.999, written / total);
          }
          const now = Date.now();
          if (now - lastSave > 1500) {
            lastSave = now;
            saveDownloadsIndex();
          }
        }
      }
      await new Promise((resolve, reject) => {
        ws.on("finish", resolve);
        ws.on("error", reject);
        ws.end();
      });
      ws = null;
      if (written < 100_000) {
        throw new Error("Скачанный файл слишком мал");
      }
      try { if (fs.existsSync(destPath)) fs.unlinkSync(destPath); } catch { /* ignore */ }
      fs.renameSync(partPath, destPath);
      entry.status = "completed";
      entry.progress = 1;
      entry.downloadedBytes = written;
      entry.totalBytes = written;
      entry.error = "";
      saveDownloadsIndex();
    } catch (err) {
      try { ws?.destroy(); } catch { /* ignore */ }
      try { if (fs.existsSync(partPath)) fs.unlinkSync(partPath); } catch { /* ignore */ }
      if (controller.signal.aborted) {
        downloadsList = downloadsList.filter((d) => d.id !== id);
      } else {
        entry.status = "failed";
        entry.error = String(err?.message || "Ошибка загрузки");
      }
      saveDownloadsIndex();
    } finally {
      activeDownloadControllers.delete(id);
    }
  })();

  return entry;
}

const MIME_TYPES = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".svg": "image/svg+xml",
  ".json": "application/json; charset=utf-8",
  ".png": "image/png",
  ".ico": "image/x-icon"
};

function sendJson(res, status, data) {
  const payload = JSON.stringify(data);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store"
  });
  res.end(payload);
}

function readBody(req, limitBytes = 12 * 1024 * 1024) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    req.on("data", (chunk) => {
      total += chunk.length;
      if (total > limitBytes) {
        reject(new Error("Payload too large"));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => resolve(Buffer.concat(chunks)));
    req.on("error", reject);
  });
}

function normalizePosterUrl(raw, id) {
  if (raw && typeof raw === "string" && raw.trim()) {
    let url = raw.trim();
    if (url.startsWith("//")) url = "https:" + url;
    else if (!url.startsWith("http")) url = "https://" + url;
    if (!url.endsWith("/300x450") && !url.endsWith("/600x900") && !url.endsWith(".jpg")) {
      url += "/300x450";
    }
    return url;
  }
  return `https://st.kp.yandex.net/images/film_big/${id}.jpg`;
}

function parseSuggestV2Node(node) {
  if (!node || typeof node !== "object") return null;
  const typename = String(node.__typename || "");
  if (/Person|Cinema|MovieList/i.test(typename)) return null;
  const id = String(node.id || "").trim();
  if (!/^\d+$/.test(id)) return null;

  const ru = String(node.title?.russian || "").trim();
  const orig = String(node.title?.original || "").trim();
  const title = ru || orig;
  if (!title) return null;

  const isSeries = /Series/i.test(typename) || Array.isArray(node.releaseYears);
  const year =
    Number(node.productionYear) ||
    Number(node.releaseYears?.[0]?.start) ||
    0;
  const rating = Number(node.rating?.kinopoisk?.value) || 0;
  const rawAvatar =
    node.gallery?.posters?.kpVertical?.avatarsUrl ||
    node.gallery?.posters?.hdVertical?.avatarsUrl ||
    "";

  return {
    kpId: id,
    title,
    originalTitle: orig !== title ? orig : "",
    year,
    ratingKp: Math.round(rating * 10) / 10,
    mediaType: isSeries ? "SERIES" : "FILM",
    genres: [isSeries ? "Сериал" : "Фильм"],
    posterUrl: normalizePosterUrl(rawAvatar, id),
    synopsis: "Найдено в каталоге. Нажмите, чтобы смотреть во встроенном плеере."
  };
}

async function searchKinopoiskV2(query) {
  const url = `https://www.kinopoisk.ru/api/suggest/v2/?query=${encodeURIComponent(query)}&type=ALL`;
  const resp = await fetch(url, {
    headers: {
      "User-Agent": CHROME_UA,
      Accept: "application/json, text/plain, */*",
      Referer: "https://www.kinopoisk.ru/",
      "X-Requested-With": "XMLHttpRequest"
    },
    signal: AbortSignal.timeout(8000)
  });
  if (!resp.ok) return [];
  const json = await resp.json();
  const top = json?.suggest?.top;
  if (!top) return [];

  const seen = new Set();
  const out = [];
  const push = (node) => {
    const parsed = parseSuggestV2Node(node);
    if (parsed && !seen.has(parsed.kpId)) {
      seen.add(parsed.kpId);
      out.push(parsed);
    }
  };
  push(top.topResult?.global);
  for (const item of top.movies || []) {
    push(item?.movie);
  }
  return out;
}

async function searchWikidataFallback(query) {
  const sUrl = `https://www.wikidata.org/w/api.php?action=wbsearchentities&search=${encodeURIComponent(query)}&language=ru&uselang=ru&format=json&limit=5`;
  const sr = await fetch(sUrl, {
    headers: { "User-Agent": "MauveDesktop/1.0" },
    signal: AbortSignal.timeout(7000)
  });
  if (!sr.ok) return [];
  const sj = await sr.json();
  const ids = (sj.search || []).map((x) => x.id).filter(Boolean);
  if (!ids.length) return [];

  const eUrl = `https://www.wikidata.org/w/api.php?action=wbgetentities&ids=${ids.join("|")}&props=claims|labels|descriptions&languages=ru|en&format=json`;
  const er = await fetch(eUrl, {
    headers: { "User-Agent": "MauveDesktop/1.0" },
    signal: AbortSignal.timeout(7000)
  });
  if (!er.ok) return [];
  const ej = await er.json();
  const entities = ej.entities || {};
  const out = [];
  const seen = new Set();

  for (const qid of ids) {
    const ent = entities[qid];
    const kpId = ent?.claims?.P2603?.[0]?.mainsnak?.datavalue?.value;
    if (!kpId || !/^\d+$/.test(kpId) || seen.has(kpId)) continue;
    seen.add(kpId);

    const ru = ent.labels?.ru?.value || "";
    const en = ent.labels?.en?.value || "";
    const title = ru || en;
    if (!title) continue;
    const desc = `${ent.descriptions?.ru?.value || ""} ${ent.descriptions?.en?.value || ""}`;
    const isSeries = /сериал|television series|tv series|miniseries/i.test(desc);
    const timeStr = ent.claims?.P577?.[0]?.mainsnak?.datavalue?.value?.time || "";
    const yearMatch = timeStr.match(/(\d{4})/) || desc.match(/\b(19\d{2}|20\d{2})\b/);

    out.push({
      kpId,
      title,
      originalTitle: en && en !== title ? en : "",
      year: yearMatch ? Number(yearMatch[1]) : 0,
      ratingKp: 0,
      mediaType: isSeries ? "SERIES" : "FILM",
      genres: [isSeries ? "Сериал" : "Фильм"],
      posterUrl: normalizePosterUrl("", kpId),
      synopsis: ent.descriptions?.ru?.value || "Найдено в каталоге."
    });
  }
  return out;
}

function buildSearchVariants(raw) {
  const variants = new Set();
  const primary = raw
    .replace(/\s*[-–—|•]\s*(?:фильм|сериал|аниме|мультфильм|сезон.*|смотреть.*)$/i, "")
    .replace(/\s+[★⭐]?\s*\d[.,]\d\s*$/, "")
    .replace(/\s*[\[(]?(19\d{2}|20\d{2})[\])]?\s*$/, "")
    .replace(/["'«»]/g, "")
    .replace(/\s+/g, " ")
    .trim();
  if (primary.length >= 2) variants.add(primary);
  const noParens = primary.replace(/\([^)]*\)/g, " ").replace(/\s+/g, " ").trim();
  if (noParens.length >= 2) variants.add(noParens);
  const beforeDash = noParens.split(/\s+[-–—/]\s+/)[0]?.trim() || "";
  if (beforeDash.length >= 2) variants.add(beforeDash);
  const beforeColon = beforeDash.split(":")[0]?.trim() || "";
  if (beforeColon.length >= 3) variants.add(beforeColon);
  return [...variants];
}

const EN_TO_RU_MAP = {
  q: "й", w: "ц", e: "у", r: "к", t: "е", y: "н", u: "г", i: "ш", o: "щ", p: "з", "[": "х", "]": "ъ",
  a: "ф", s: "ы", d: "в", f: "а", g: "п", h: "р", j: "о", k: "л", l: "д", ";": "ж", "'": "э",
  z: "я", x: "ч", c: "с", v: "м", b: "и", n: "т", m: "ь", ",": "б", ".": "ю", "`": "ё"
};

function swapLayoutServer(str) {
  return String(str || "").toLowerCase().split("").map((ch) => EN_TO_RU_MAP[ch] || ch).join("");
}

function looksMistypedRussianServer(text) {
  const lower = String(text || "").toLowerCase();
  if (/[а-яё]/.test(lower)) return false;
  if (/[a-z][;'\[\],.][a-z]|[;'\[\]][a-z]{2,}/.test(lower)) return true;
  const letters = lower.replace(/[^a-z]/g, "");
  if (letters.length < 4) return false;
  const enVowels = (letters.match(/[aeiouy]/g) || []).length;
  const ruVowels = (swapLayoutServer(lower).match(/[аеёиоуыэюя]/g) || []).length;
  return (enVowels === 0 && ruVowels >= 1) ||
    (letters.length >= 6 && enVowels / letters.length < 0.14 && ruVowels / letters.length >= 0.25);
}

function parseServerSmartQuery(raw) {
  const filters = { yearMin: null, yearMax: null, minRating: null, genre: null, mediaType: null };
  const free = String(raw || "").replace(/(?:^|\s)(год|year|рейтинг|rating|жанр|genre|тип|type):([^\s]+)/gi, (_, k, v) => {
    const key = k.toLowerCase();
    const val = v.trim();
    if (key === "год" || key === "year") {
      const m = val.match(/^(\d{4})[-–](\d{4})$/);
      if (m) { filters.yearMin = Number(m[1]); filters.yearMax = Number(m[2]); }
      else if (val.endsWith("+")) { filters.yearMin = Number(val.slice(0, -1)) || null; }
      else if (/^\d{4}$/.test(val)) { filters.yearMin = Number(val); filters.yearMax = Number(val); }
    } else if (key === "рейтинг" || key === "rating") {
      const n = parseFloat(val.replace("+", "").replace(",", "."));
      if (Number.isFinite(n) && n > 0 && n <= 10) filters.minRating = n;
    } else if (key === "жанр" || key === "genre") {
      filters.genre = val.replace(/_/g, " ").toLowerCase();
    } else if (key === "тип" || key === "type") {
      const vl = val.toLowerCase();
      if (vl.startsWith("сер") || vl.startsWith("ser") || vl === "tv") filters.mediaType = "SERIES";
      else if (vl.startsWith("фил") || vl.startsWith("fil") || vl === "movie") filters.mediaType = "FILM";
    }
    return "";
  }).replace(/\s+/g, " ").trim();
  const effective = looksMistypedRussianServer(free) ? swapLayoutServer(free) : free;
  return { free, effective, filters };
}

function applyServerInlineFilters(items, f) {
  return items.filter((m) => {
    if (f.yearMin && (!m.year || m.year < f.yearMin)) return false;
    if (f.yearMax && (!m.year || m.year > f.yearMax)) return false;
    if (f.minRating && Number(m.ratingKp || 0) < f.minRating) return false;
    if (f.mediaType && m.mediaType !== f.mediaType) return false;
    if (f.genre && !(m.genres || []).some((g) => g.toLowerCase().includes(f.genre))) return false;
    return true;
  });
}

async function handleSearch(query) {
  const trimmed = String(query || "").trim();
  if (trimmed.length < 2) return [];

  const parsed = parseServerSmartQuery(trimmed);
  const targetQuery = parsed.effective;
  if (targetQuery.length < 2) return [];

  const directUrl = targetQuery.match(/\/(film|series)\/(\d+)/i);
  if (directUrl) {
    const id = directUrl[2];
    const isSeries = directUrl[1].toLowerCase() === "series";
    return [{
      kpId: id,
      title: isSeries ? `Сериал #${id}` : `Фильм #${id}`,
      originalTitle: "",
      year: 0,
      ratingKp: 0,
      mediaType: isSeries ? "SERIES" : "FILM",
      genres: [isSeries ? "Сериал" : "Фильм"],
      posterUrl: normalizePosterUrl("", id),
      synopsis: "Открытие по прямой ссылке."
    }];
  }
  if (/^\d{5,9}$/.test(targetQuery)) {
    return [{
      kpId: targetQuery,
      title: `Фильм #${targetQuery}`,
      originalTitle: "",
      year: 0,
      ratingKp: 0,
      mediaType: "FILM",
      genres: ["Фильм"],
      posterUrl: normalizePosterUrl("", targetQuery),
      synopsis: "Прямой запуск по ID."
    }];
  }

  const cacheKey = trimmed.toLowerCase();
  const cachedSearch = getCached(searchCache, cacheKey, SEARCH_CACHE_TTL_MS);
  if (cachedSearch !== undefined) return cachedSearch;

  for (const variant of buildSearchVariants(targetQuery)) {
    try {
      const kp = applyServerInlineFilters(await searchKinopoiskV2(variant), parsed.filters);
      if (kp.length > 0) {
        setCached(searchCache, cacheKey, kp);
        return kp;
      }
    } catch {
      // continue to fallback
    }
    try {
      const wd = applyServerInlineFilters(await searchWikidataFallback(variant), parsed.filters);
      if (wd.length > 0) {
        setCached(searchCache, cacheKey, wd);
        return wd;
      }
    } catch {
      // continue
    }
  }
  setCached(searchCache, cacheKey, []);
  return [];
}

function sanitizeOcrText(raw) {
  return String(raw || "")
    .replace(/\r\n/g, "\n")
    .replace(/\r/g, "\n")
    .split("\n")
    .map((l) => l.trim())
    .filter((l) => l && !/^\[Note:/i.test(l) && !/ocr\.space\/ocrapi|helloworld/i.test(l))
    .join("\n")
    .trim();
}

async function runOcrSpace(base64Image, language, engine) {
  const form = new FormData();
  form.append("base64Image", base64Image);
  form.append("language", language);
  form.append("OCREngine", engine);
  form.append("scale", "true");
  form.append("isTable", "true");
  form.append("detectOrientation", "true");
  form.append("isOverlayRequired", "false");

  const r = await fetch("https://api.ocr.space/parse/image", {
    method: "POST",
    headers: { apikey: "helloworld" },
    body: form,
    signal: AbortSignal.timeout(24000)
  });
  if (!r.ok) return "";
  const data = await r.json();
  const combined = (data.ParsedResults || []).map((x) => x.ParsedText || "").join("\n");
  return sanitizeOcrText(combined);
}

async function handleOcr(dataUrl) {
  // Engine 1 natively supports Cyrillic + Latin; fallback to Engine 2 for stylized Latin
  const primary = await runOcrSpace(dataUrl, "rus", "1").catch(() => "");
  if (primary) return primary;
  const fallback = await runOcrSpace(dataUrl, "eng", "2").catch(() => "");
  return fallback;
}

async function handleGeminiAi(prompt, apiKey) {
  const url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent";
  const systemPrompt =
    "Ты редактор кинотеатра Mauve. Пользователь описывает настроение или интересы. " +
    "Подбери 4–5 фильмов или сериалов. Ответь строго JSON без markdown:\n" +
    '{"summary":"короткий ответ 1-2 предложения на русском","picks":[{"title":"название на русском","reason":"короткая причина до 80 символов","match":95}]}\n' +
    `Запрос: ${prompt}`;

  const r = await fetch(url, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "x-goog-api-key": String(apiKey || "").trim()
    },
    body: JSON.stringify({
      contents: [{ parts: [{ text: systemPrompt }] }],
      generationConfig: { temperature: 0.45, responseMimeType: "application/json" }
    }),
    signal: AbortSignal.timeout(20000)
  });
  if (!r.ok) return null;
  const json = await r.json().catch(() => null);
  const parts = Array.isArray(json?.candidates?.[0]?.content?.parts)
    ? json.candidates[0].content.parts
    : [];
  const answerPart = parts.find((p) => p && p.thought !== true && typeof p.text === "string")
    || parts.find((p) => p && typeof p.text === "string");
  const text = answerPart?.text || "";
  if (!text) return null;
  const cleaned = text.replace(/^```json\s*/i, "").replace(/^```/, "").replace(/```$/, "").trim();
  let parsed;
  try {
    parsed = JSON.parse(cleaned);
  } catch {
    return null;
  }
  const picks = Array.isArray(parsed?.picks) ? parsed.picks : [];
  const resolved = [];
  for (const pick of picks.slice(0, 5)) {
    const title = typeof pick?.title === "string" ? pick.title.trim() : "";
    if (!title) continue;
    const found = await handleSearch(title);
    if (found[0]) {
      resolved.push({
        movie: found[0],
        matchPercent: Math.min(99, Math.max(72, Number(pick.match) || 92)),
        reason: String(pick.reason || "Рекомендация Gemini 2.5 Flash").slice(0, 120)
      });
    }
  }
  if (!resolved.length) return null;
  return {
    summary: String(parsed?.summary || "Подборка Gemini 2.5 Flash по вашему описанию."),
    recommendations: resolved,
    usedModelLabel: "Gemini 2.5 Flash"
  };
}

let cachedMirrorOrigins = null;
let cachedMirrorOriginsAt = 0;

function isSafePublicHttpOrigin(rawUrl) {
  try {
    const u = new URL(rawUrl);
    if (u.protocol !== "https:" && u.protocol !== "http:") return false;
    const h = u.hostname.toLowerCase();
    if (!h || h === "localhost" || h.endsWith(".local") || h.endsWith(".internal")) return false;
    if (/^(127\.|10\.|0\.|169\.254\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(h)) return false;
    if (h === "::1" || h.startsWith("[::1]") || h.startsWith("fc") || h.startsWith("fd") || h.startsWith("fe80")) return false;
    return true;
  } catch {
    return false;
  }
}

async function resolveMirrorOrigin(entryUrl) {
  let cur = entryUrl;
  if (!isSafePublicHttpOrigin(cur)) return null;
  for (let hop = 0; hop < 4; hop++) {
    const r = await fetch(cur, {
      redirect: "manual",
      headers: { "User-Agent": CHROME_UA, Accept: "text/html,*/*" },
      signal: AbortSignal.timeout(5000)
    });
    const loc = r.headers.get("location");
    if (loc && r.status >= 300 && r.status < 400) {
      const nextUrl = new URL(loc, cur).toString();
      if (!isSafePublicHttpOrigin(nextUrl)) return null;
      cur = nextUrl;
      continue;
    }
    if (r.status >= 200 && r.status < 400) {
      return new URL(cur).origin;
    }
    return null;
  }
  return isSafePublicHttpOrigin(cur) ? new URL(cur).origin : null;
}

async function getLiveMirrorOrigins() {
  const now = Date.now();
  if (cachedMirrorOrigins && now - cachedMirrorOriginsAt < 30 * 60 * 1000) {
    return cachedMirrorOrigins;
  }
  const entries = [
    "https://kinokino.red/film/258687/",
    "https://www.sspoisk.ru/film/258687/"
  ];
  const resolved = await Promise.all(
    entries.map((u) => resolveMirrorOrigin(u).catch(() => null))
  );
  const unique = [...new Set(resolved.filter(Boolean))];
  if (unique.length) {
    cachedMirrorOrigins = unique;
    cachedMirrorOriginsAt = now;
    return unique;
  }
  return ["https://brogiro.lat", "https://gimobrimo.lat"];
}

const mirrorHealthStats = new Map(); // origin -> { ewmaMs, successRate }
const balancerHealthStats = new Map(); // type -> { ewmaMs, successRate }

function recordEwma(map, key, latencyMs, ok) {
  const prev = map.get(key) || { ewmaMs: 900, successRate: 0.75 };
  const alpha = 0.35;
  map.set(key, {
    ewmaMs: prev.ewmaMs * (1 - alpha) + Math.max(50, Math.min(8000, latencyMs)) * alpha,
    successRate: prev.successRate * (1 - alpha) + (ok ? 1 : 0) * alpha
  });
}

function mirrorRankScore(origin) {
  const st = mirrorHealthStats.get(origin);
  if (!st) return 0;
  return st.successRate * 1000 - st.ewmaMs * 0.25;
}

function balancerBonusScore(type) {
  const st = balancerHealthStats.get(type);
  if (!st) return 0;
  return Math.round(st.successRate * 140 - st.ewmaMs * 0.04);
}

async function probeStreamHealth(url, referer, type = "") {
  const started = Date.now();
  try {
    const ua = String(type || "").toUpperCase().startsWith("TURBO") ? IPAD_SAFARI_UA : CHROME_UA;
    const r = await fetch(url, {
      method: "GET",
      headers: {
        "User-Agent": ua,
        Accept: "text/html,*/*",
        ...(referer ? { Referer: referer } : {})
      },
      signal: AbortSignal.timeout(2600)
    });
    const ok = r.status >= 200 && r.status < 400;
    if (type) recordEwma(balancerHealthStats, type, Date.now() - started, ok);
    return ok;
  } catch {
    if (type) recordEwma(balancerHealthStats, type, Date.now() - started, false);
    return false;
  }
}

const STREAM_TYPE_PRIORITY = {
  TURBO_MP4: 115,
  COLLAPS: 100,
  KODIK: 90,
  ALLOHA: 70,
  VIDEOCDN: 65,
  HDVB: 60,
  TURBO: 55
};

const STREAM_TYPE_LABELS = {
  TURBO_MP4: "Turbo MP4 (Без рекламы)",
  COLLAPS: "Collaps",
  KODIK: "Kodik",
  ALLOHA: "Alloha",
  TURBO: "Turbo",
  HDVB: "HDVB",
  VIDEOCDN: "VideoCDN"
};

/**
 * Staggered hedged racing across mirrors (#44): launches top-ranked mirror immediately,
 * and if no healthy Kinobox payload arrives within 450 ms, fans out to remaining mirrors
 * concurrently and cancels losers via AbortController as soon as the first succeeds.
 */
async function raceMirrorStreams(origins, cleanId) {
  if (!origins.length) return { rawData: [], usedOrigin: "" };
  const ordered = [...origins].sort((a, b) => mirrorRankScore(b) - mirrorRankScore(a));
  const controllers = ordered.map(() => new AbortController());
  let settled = false;

  const queryOne = async (origin, idx) => {
    const started = Date.now();
    const timer = setTimeout(() => controllers[idx].abort(), 5500);
    try {
      const apiUrl = `${origin}/kinobox/index.php?kinopoisk=${encodeURIComponent(cleanId)}`;
      const r = await fetch(apiUrl, {
        headers: {
          "User-Agent": CHROME_UA,
          Accept: "application/json",
          Referer: `${origin}/watch?id=${cleanId}`
        },
        signal: controllers[idx].signal
      });
      if (!r.ok) {
        recordEwma(mirrorHealthStats, origin, Date.now() - started, false);
        throw new Error(`HTTP ${r.status}`);
      }
      const json = await r.json();
      const valid = Array.isArray(json?.data)
        ? json.data.filter((x) => x && typeof x.iframeUrl === "string" && x.iframeUrl.trim())
        : [];
      if (!valid.length) {
        recordEwma(mirrorHealthStats, origin, Date.now() - started, false);
        throw new Error("Empty data");
      }
      recordEwma(mirrorHealthStats, origin, Date.now() - started, true);
      return { rawData: valid, usedOrigin: origin, winnerIdx: idx };
    } catch (err) {
      if (!settled) {
        recordEwma(mirrorHealthStats, origin, Date.now() - started, false);
      }
      throw err;
    } finally {
      clearTimeout(timer);
    }
  };

  return await new Promise((resolve) => {
    let remaining = ordered.length;
    const hedgeTimers = [];

    const finish = (payload) => {
      if (settled) return;
      settled = true;
      hedgeTimers.forEach(clearTimeout);
      controllers.forEach((c, i) => {
        if (i !== payload.winnerIdx) {
          try { c.abort(); } catch { /* ignore */ }
        }
      });
      resolve({ rawData: payload.rawData, usedOrigin: payload.usedOrigin });
    };

    const launch = (idx) => {
      if (settled) return;
      queryOne(ordered[idx], idx).then(finish, () => {
        remaining -= 1;
        if (remaining <= 0 && !settled) {
          settled = true;
          hedgeTimers.forEach(clearTimeout);
          resolve({ rawData: [], usedOrigin: ordered[0] || "" });
        }
      });
    };

    launch(0);
    for (let i = 1; i < ordered.length; i++) {
      hedgeTimers.push(setTimeout(() => launch(i), 450 * i));
    }
  });
}

// Local bounded HLS ring-buffer prefetch proxy (#43)
const HLS_RING_MAX_SEGMENTS = 5;
const HLS_RING_MAX_BYTES = 24 * 1024 * 1024;
const hlsRingBuffer = new Map(); // segUrl -> { buffer, contentType, ts }
const hlsPlaylistSegments = new Map(); // playlistUrl -> string[]
const hlsInflightPrefetch = new Map(); // segUrl -> { controller, promise }
let hlsRingTotalBytes = 0;

function hlsRingPut(url, buffer, contentType) {
  if (!buffer || buffer.length > 10 * 1024 * 1024) return;
  if (hlsRingBuffer.has(url)) {
    hlsRingTotalBytes -= hlsRingBuffer.get(url).buffer.length;
    hlsRingBuffer.delete(url);
  }
  hlsRingBuffer.set(url, { buffer, contentType, ts: Date.now() });
  hlsRingTotalBytes += buffer.length;
  while (hlsRingBuffer.size > HLS_RING_MAX_SEGMENTS || hlsRingTotalBytes > HLS_RING_MAX_BYTES) {
    const oldestKey = hlsRingBuffer.keys().next().value;
    if (!oldestKey) break;
    hlsRingTotalBytes -= hlsRingBuffer.get(oldestKey).buffer.length;
    hlsRingBuffer.delete(oldestKey);
  }
}

function prefetchHlsSegment(segUrl, referer) {
  if (!isSafePublicHttpOrigin(segUrl) || hlsRingBuffer.has(segUrl) || hlsInflightPrefetch.has(segUrl)) return;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 8000);
  const promise = (async () => {
    try {
      const r = await fetch(segUrl, {
        headers: {
          "User-Agent": CHROME_UA,
          ...(referer ? { Referer: referer } : {})
        },
        signal: controller.signal
      });
      if (!r.ok) return null;
      const buf = Buffer.from(await r.arrayBuffer());
      const ct = r.headers.get("content-type") || "video/mp2t";
      hlsRingPut(segUrl, buf, ct);
      return { buffer: buf, contentType: ct };
    } catch {
      return null;
    } finally {
      clearTimeout(timer);
      hlsInflightPrefetch.delete(segUrl);
    }
  })();
  hlsInflightPrefetch.set(segUrl, { controller, promise });
}

async function handleHlsProxy(req, res, targetUrl, referer, playlistKey) {
  if (!isSafePublicHttpOrigin(targetUrl)) {
    return sendJson(res, 400, { error: "Invalid HLS upstream URL" });
  }
  const safeRef = referer && isSafePublicHttpOrigin(referer) ? referer : "";
  const isPlaylist = /\.m3u8(\?|$)/i.test(targetUrl);

  if (!isPlaylist) {
    // Trigger 2-step lookahead prefetch if we know the playlist sequence
    if (playlistKey && hlsPlaylistSegments.has(playlistKey)) {
      const segs = hlsPlaylistSegments.get(playlistKey);
      const idx = segs.indexOf(targetUrl);
      if (idx >= 0) {
        const keep = new Set([segs[idx], segs[idx + 1], segs[idx + 2]].filter(Boolean));
        for (const [k, entry] of hlsInflightPrefetch.entries()) {
          if (!keep.has(k)) {
            try { entry.controller.abort(); } catch { /* ignore */ }
            hlsInflightPrefetch.delete(k);
          }
        }
        if (segs[idx + 1]) prefetchHlsSegment(segs[idx + 1], safeRef);
        if (segs[idx + 2]) prefetchHlsSegment(segs[idx + 2], safeRef);
      }
    }

    const cached = hlsRingBuffer.get(targetUrl);
    if (cached) {
      res.writeHead(200, {
        "Content-Type": cached.contentType,
        "Content-Length": cached.buffer.length,
        "Cache-Control": "no-store"
      });
      res.end(cached.buffer);
      return;
    }

    const inflight = hlsInflightPrefetch.get(targetUrl);
    if (inflight) {
      const joined = await inflight.promise;
      if (joined) {
        res.writeHead(200, {
          "Content-Type": joined.contentType,
          "Content-Length": joined.buffer.length,
          "Cache-Control": "no-store"
        });
        res.end(joined.buffer);
        return;
      }
    }
  }

  const headers = {
    "User-Agent": CHROME_UA,
    ...(safeRef ? { Referer: safeRef } : {}),
    ...(req.headers.range ? { Range: req.headers.range } : {})
  };
  const upstream = await fetch(targetUrl, {
    headers,
    signal: AbortSignal.timeout(12000)
  });

  if (isPlaylist && upstream.ok) {
    const rawText = await upstream.text();
    const segments = [];
    const base = new URL(targetUrl);
    const plId = targetUrl;
    const rewritten = rawText
      .split(/\r?\n/)
      .map((line) => {
        const trimmed = line.trim();
        if (!trimmed || trimmed.startsWith("#")) {
          if (trimmed.includes('URI="')) {
            return line.replace(/URI="([^"]+)"/g, (_, u) => {
              try {
                const abs = new URL(u, base).toString();
                if (!isSafePublicHttpOrigin(abs)) return `URI="${u}"`;
                return `URI="/api/hls-proxy?url=${encodeURIComponent(abs)}&ref=${encodeURIComponent(safeRef)}"`;
              } catch {
                return `URI="${u}"`;
              }
            });
          }
          return line;
        }
        try {
          const abs = new URL(trimmed, base).toString();
          if (!isSafePublicHttpOrigin(abs)) return line;
          if (!/\.m3u8(\?|$)/i.test(abs)) segments.push(abs);
          return `/api/hls-proxy?url=${encodeURIComponent(abs)}&ref=${encodeURIComponent(safeRef)}&pl=${encodeURIComponent(plId)}`;
        } catch {
          return line;
        }
      })
      .join("\n");

    if (segments.length) {
      if (hlsPlaylistSegments.size > 16) {
        const oldest = hlsPlaylistSegments.keys().next().value;
        if (oldest) hlsPlaylistSegments.delete(oldest);
      }
      hlsPlaylistSegments.set(plId, segments);
      prefetchHlsSegment(segments[0], safeRef);
      if (segments[1]) prefetchHlsSegment(segments[1], safeRef);
    }

    const outBuf = Buffer.from(rewritten, "utf-8");
    res.writeHead(200, {
      "Content-Type": "application/vnd.apple.mpegurl",
      "Content-Length": outBuf.length,
      "Cache-Control": "no-store"
    });
    res.end(outBuf);
    return;
  }

  const buf = Buffer.from(await upstream.arrayBuffer());
  const ct = upstream.headers.get("content-type") || "application/octet-stream";
  if (upstream.status === 200 && !isPlaylist) {
    hlsRingPut(targetUrl, buf, ct);
  }
  const respHeaders = {
    "Content-Type": ct,
    "Content-Length": buf.length,
    "Cache-Control": "no-store"
  };
  const cr = upstream.headers.get("content-range");
  if (cr) respHeaders["Content-Range"] = cr;
  res.writeHead(upstream.status, respHeaders);
  res.end(buf);
}

async function handleGetStreams(kpId, forceRefresh = false) {
  const cleanId = String(kpId || "").trim();
  if (!/^\d+$/.test(cleanId)) return { streams: [], origin: "" };

  if (!forceRefresh) {
    const cached = getCached(streamsCache, cleanId, STREAMS_CACHE_TTL_MS);
    if (cached !== undefined) return cached;
    const inflight = inFlightStreams.get(cleanId);
    if (inflight) return inflight;
  }

  const job = (async () => {
    const origins = await getLiveMirrorOrigins();
    const { rawData, usedOrigin } = await raceMirrorStreams(origins, cleanId);

    const probed = await Promise.all(
      rawData.map(async (item, idx) => {
        const type = String(item.type || `STREAM_${idx + 1}`).toUpperCase();
        const rawUrl = item.iframeUrl.trim();
        const directUrl = rawUrl.startsWith("//") ? `https:${rawUrl}` : rawUrl;
        const t0 = Date.now();
        const healthy = await probeStreamHealth(directUrl, `${usedOrigin}/`, type);
        const latencyMs = Math.max(15, Date.now() - t0);
        const quality = item.quality && item.quality !== "null" ? String(item.quality).trim() : "";
        const translation =
          item.translation && !/^не указано$/i.test(String(item.translation).trim())
            ? String(item.translation).trim()
            : "";
        const baseName = STREAM_TYPE_LABELS[type] || type;
        const label = [baseName, quality || translation].filter(Boolean).join(" · ");

        // COLLAPS / KODIK embed directly cleanly; ALLOHA uses clean ad-free wrapper with replace.min.js
        const embedUrl =
          type === "ALLOHA"
            ? `/player-frame?url=${encodeURIComponent(directUrl)}&type=ALLOHA`
            : directUrl;

        const latencyPenalty = healthy ? Math.min(80, Math.round(latencyMs / 35)) : 200;
        const score = (healthy ? 1000 : 0) + (STREAM_TYPE_PRIORITY[type] || 30) + balancerBonusScore(type) - latencyPenalty;
        return {
          id: `${type}_${idx}`,
          type,
          label,
          quality,
          translation,
          directUrl,
          embedUrl,
          healthy,
          latencyMs,
          score
        };
      })
    );

    // Also resolve direct ad-free Turbo MP4 stream (plays natively in HTML5 <video>, zero WebView2 iframe crashes!)
    const turboItem = rawData.find((x) => /turbo/i.test(String(x?.type || "")) && x.iframeUrl);
    if (turboItem) {
      const tu = turboItem.iframeUrl.trim().startsWith("//") ? `https:${turboItem.iframeUrl.trim()}` : turboItem.iframeUrl.trim();
      const t0 = Date.now();
      const info = await resolveTurboDirectInfo(tu, `${usedOrigin}/`, 720);
      if (info?.mp4Url) {
        let mp4Healthy = false;
        try {
          const pr = await fetch(info.mp4Url, {
            headers: { "User-Agent": IPAD_SAFARI_UA, Referer: "https://obrut.show/", Range: "bytes=0-1023" },
            signal: AbortSignal.timeout(3000)
          });
          mp4Healthy = pr.status === 206 || pr.status === 200;
        } catch { mp4Healthy = false; }
        const latencyMs = Math.max(15, Date.now() - t0);
        const score = (mp4Healthy ? 1000 : 0) + STREAM_TYPE_PRIORITY.TURBO_MP4 - Math.min(80, Math.round(latencyMs / 35));
        probed.push({
          id: "TURBO_MP4_0",
          type: "TURBO_MP4",
          mode: "video",
          label: `Turbo MP4 · ${info.quality}p (${info.audioName})`,
          quality: `${info.quality}p`,
          translation: info.audioName,
          directUrl: info.mp4Url,
          embedUrl: `/api/proxy-mp4?url=${encodeURIComponent(info.mp4Url)}`,
          mp4Qualities: info.mp4Qualities,
          healthy: mp4Healthy,
          latencyMs,
          score
        });
      }
    }

    probed.sort((a, b) => b.score - a.score);
    const result = {
      origin: usedOrigin,
      streams: probed.map(({ score, ...rest }) => rest)
    };
    if (result.streams.length > 0) {
      setCached(streamsCache, cleanId, result);
    }
    return result;
  })();

  if (!forceRefresh) {
    inFlightStreams.set(cleanId, job);
  }
  try {
    return await job;
  } finally {
    if (inFlightStreams.get(cleanId) === job) {
      inFlightStreams.delete(cleanId);
    }
  }
}

function buildCleanPlayerFrameHtml(targetUrl, type) {
  const safeUrl = String(targetUrl || "").replace(/"/g, "&quot;");
  const allohaReplacer =
    type === "ALLOHA"
      ? `<script src="https://cdn.jsdelivr.net/gh/allohatv/allohatv.github.io/replace.min.js" data-id="player_iframe" async></script>`
      : "";
  return `<!doctype html>
<html lang="ru">
<head>
  <meta charset="utf-8" />
  <meta name="referrer" content="no-referrer" />
  <style>
    html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
    iframe { width: 100%; height: 100%; border: 0; display: block; background: #000; }
  </style>
</head>
<body>
  <iframe id="player_iframe" src="${safeUrl}" allowfullscreen allow="autoplay; fullscreen; encrypted-media; picture-in-picture" referrerpolicy="no-referrer"></iframe>
  ${allohaReplacer}
</body>
</html>`;
}

const movieDetailCache = new Map();

function normalizeWikimediaThumb(rawUrl) {
  if (!rawUrl) return "";
  const httpsUrl = String(rawUrl).replace(/^http:\/\//i, "https://");
  if (httpsUrl.includes("Special:FilePath/") && !httpsUrl.includes("?")) {
    return `${httpsUrl}?width=240`;
  }
  return httpsUrl;
}

async function handleMovieDetails(kpId, title, year) {
  const cleanId = String(kpId || "").trim();
  if (!/^\d+$/.test(cleanId)) return { cast: [], synopsis: "" };

  const cached = movieDetailCache.get(cleanId);
  if (cached) return cached;
  const inflight = inFlightDetails.get(cleanId);
  if (inflight) return inflight;

  const job = (async () => {
    let cast = [];
    try {
      const sparql = `SELECT DISTINCT ?actorLabel ?img WHERE { ?film wdt:P2603 "${cleanId}" . ?film wdt:P161 ?actor . OPTIONAL { ?actor wdt:P18 ?img . } SERVICE wikibase:label { bd:serviceParam wikibase:language "ru,en" . } } LIMIT 10`;
      const r = await fetch(
        `https://query.wikidata.org/sparql?format=json&query=${encodeURIComponent(sparql)}`,
        {
          headers: {
            "User-Agent": "MauveDesktop/1.0",
            Accept: "application/sparql-results+json"
          },
          signal: AbortSignal.timeout(7000)
        }
      );
      if (r.ok) {
        const json = await r.json();
        const seen = new Set();
        for (const b of json?.results?.bindings || []) {
          const name = (b?.actorLabel?.value || "").trim();
          if (!name || /^Q\d+$/.test(name)) continue;
          const key = name.toLowerCase();
          if (seen.has(key)) continue;
          seen.add(key);
          cast.push({
            name,
            role: "",
            photoUrl: normalizeWikimediaThumb(b?.img?.value || "")
          });
        }
      }
    } catch {
      // ignore wikidata timeout
    }

    let synopsis = "";
    const cleanTitle = String(title || "").trim();
    if (cleanTitle) {
      const candidates = [
        year ? `${cleanTitle} (фильм, ${year})` : null,
        `${cleanTitle} (фильм)`,
        cleanTitle
      ].filter(Boolean);
      for (const q of candidates) {
        try {
          const r = await fetch(
            `https://ru.wikipedia.org/api/rest_v1/page/summary/${encodeURIComponent(q.replace(/\s+/g, "_"))}`,
            {
              headers: { "User-Agent": "MauveDesktop/1.0", Accept: "application/json" },
              signal: AbortSignal.timeout(4500)
            }
          );
          if (!r.ok) continue;
          const j = await r.json();
          if (j?.type === "disambiguation") continue;
          const ext = (j?.extract || "").trim();
          if (ext.length >= 45) {
            synopsis = ext;
            break;
          }
        } catch {
          // try next title variant
        }
      }
    }

    const result = { cast, synopsis };
    if (movieDetailCache.size >= MAX_CACHE_ENTRIES) {
      const oldestKey = movieDetailCache.keys().next().value;
      if (oldestKey !== undefined) movieDetailCache.delete(oldestKey);
    }
    movieDetailCache.set(cleanId, result);
    return result;
  })();

  inFlightDetails.set(cleanId, job);
  try {
    return await job;
  } finally {
    if (inFlightDetails.get(cleanId) === job) {
      inFlightDetails.delete(cleanId);
    }
  }
}

const liveRecsCache = new Map();
const LIVE_RECS_TTL_MS = 10 * 60 * 1000;

async function queryWikidataSimilarForSeed(seed) {
  const kpId = String(seed?.kpId || "").trim();
  if (!/^\d+$/.test(kpId)) return [];
  const anchorTitle = String(seed?.title || "фильм").trim();
  try {
    const sparql = `
      SELECT DISTINCT ?otherKp ?otherLabel ?relType ?year ?genreLabel WHERE {
        ?src wdt:P2603 "${kpId}" .
        {
          ?src wdt:P57 ?dir .
          ?other wdt:P57 ?dir .
          BIND("director" AS ?relType)
        } UNION {
          ?src wdt:P179 ?series .
          ?other wdt:P179 ?series .
          BIND("franchise" AS ?relType)
        } UNION {
          ?src wdt:P161 ?actor .
          ?src wdt:P136 ?g .
          ?other wdt:P161 ?actor .
          ?other wdt:P136 ?g .
          BIND("cast" AS ?relType)
        }
        FILTER(?other != ?src)
        ?other wdt:P2603 ?otherKp .
        OPTIONAL { ?other wdt:P577 ?pubDate . BIND(YEAR(?pubDate) AS ?year) }
        OPTIONAL { ?other wdt:P136 ?genre . }
        SERVICE wikibase:label { bd:serviceParam wikibase:language "ru,en" . }
      }
      LIMIT 14
    `;
    const r = await fetch(
      `https://query.wikidata.org/sparql?format=json&query=${encodeURIComponent(sparql)}`,
      {
        headers: {
          "User-Agent": "MauveDesktop/1.4",
          Accept: "application/sparql-results+json"
        },
        signal: AbortSignal.timeout(7000)
      }
    );
    if (!r.ok) return [];
    const json = await r.json();
    const seen = new Set();
    const out = [];
    for (const b of json?.results?.bindings || []) {
      const otherKp = String(b?.otherKp?.value || "").trim();
      if (!/^\d+$/.test(otherKp) || otherKp === kpId || seen.has(otherKp)) continue;
      const title = String(b?.otherLabel?.value || "").trim();
      if (!title || /^Q\d+$/.test(title)) continue;
      seen.add(otherKp);
      const relType = String(b?.relType?.value || "");
      const year = Number(b?.year?.value) || 0;
      const rawGenre = String(b?.genreLabel?.value || "").trim();
      const genreLabel = rawGenre && !/^Q\d+$/.test(rawGenre)
        ? rawGenre.charAt(0).toUpperCase() + rawGenre.slice(1)
        : "";
      const seedGenres = Array.isArray(seed?.genres)
        ? seed.genres.filter((g) => !/^(фильм|сериал|кино)$/i.test(String(g)))
        : [];
      const genres = [...new Set([genreLabel, ...seedGenres.slice(0, 2)].filter(Boolean))];
      const reason =
        relType === "director"
          ? `Тот же режиссёр, что в «${anchorTitle}»`
          : relType === "franchise"
            ? `Из одной серии с «${anchorTitle}»`
            : genreLabel
              ? `Общие актёры с «${anchorTitle}» • ${genreLabel}`
              : `Похоже на «${anchorTitle}»`;

      out.push({
        movie: {
          kpId: otherKp,
          title,
          originalTitle: "",
          year,
          ratingKp: 0,
          mediaType: seed?.mediaType === "SERIES" ? "SERIES" : "FILM",
          genres: genres.length ? genres : [seed?.mediaType === "SERIES" ? "Сериал" : "Фильм"],
          posterUrl: normalizePosterUrl("", otherKp),
          synopsis: `Подобрано на основе «${anchorTitle}».`
        },
        reason
      });
    }
    return out;
  } catch {
    return [];
  }
}

async function handleLiveRecommendations(seeds, excludeIds, refreshSalt = 0) {
  if (!Array.isArray(seeds) || !seeds.length) {
    return { candidates: [], reasonHints: {} };
  }
  const exclude = new Set((excludeIds || []).map(String));
  const offset = refreshSalt > 0 && seeds.length > 1 ? refreshSalt % seeds.length : 0;
  const rotated = [...seeds.slice(offset), ...seeds.slice(0, offset)];
  const anchors = rotated.slice(0, 4);
  const cacheKey = `${anchors.map((s) => s.kpId).join(",")}|${refreshSalt}`;
  const cached = getCached(liveRecsCache, cacheKey, LIVE_RECS_TTL_MS);
  if (cached) {
    return {
      candidates: cached.candidates.filter((m) => !exclude.has(String(m.kpId))),
      reasonHints: cached.reasonHints
    };
  }

  const byId = new Map();
  const reasonHints = {};

  const generic = new Set(["фильм", "сериал", "кино"]);
  const genreCounts = new Map();
  for (const s of seeds) {
    for (const g of s.genres || []) {
      const k = String(g || "").trim();
      if (!k || generic.has(k.toLowerCase())) continue;
      genreCounts.set(k, (genreCounts.get(k) || 0) + 1);
    }
  }
  const topGenres = [...genreCounts.entries()].sort((a, b) => b[1] - a[1]).map((e) => e[0]);
  const prefersSeries = seeds.filter((s) => s.mediaType === "SERIES").length * 2 >= seeds.length;

  const anchorCompanions = {
    "258687": ["Прибытие", "Престиж", "Бегущий по лезвию 2049", "Марсианин", "Контакт", "Гравитация"],
    "447301": ["Остров проклятых", "Престиж", "Довод", "Помни", "Матрица", "Исходный код"],
    "4540126": ["Бегущий по лезвию 2049", "Прибытие", "Интерстеллар", "Аватар", "Гладиатор", "Безумный Макс: Дорога ярости"],
    "4445150": ["Киберпанк: Бегущие по краю", "Человек-паук: Через вселенные", "Голубоглазый самурай", "Атака титанов", "Любовь. Смерть. Роботы"],
    "404900": ["Лучше звоните Солу", "Озарк", "Настоящий детектив", "Фарго", "Клан Сопрано", "Нарко"],
    "464963": ["Дом Дракона", "Викинги", "Последнее королевство", "Ведьмак", "Сёгун"],
    "915196": ["Тьма", "Одни из нас", "Разделение", "Извне"],
    "361": ["Семь", "Американский психопат", "Олдбой", "Заводной апельсин", "Джокер"],
    "435": ["Побег из Шоушенка", "Форрест Гамп", "Список Шиндлера", "1+1", "Поймай меня, если сможешь"],
    "111543": ["Бэтмен", "Джокер", "Престиж", "Схватка", "Отступники"],
    "749374": ["Магическая битва", "Тетрадь смерти", "Стальной алхимик: Братство", "Сага о Винланде"]
  };

  const pools = {
    "фантастика": ["Прибытие", "Бегущий по лезвию 2049", "Марсианин", "Матрица", "Из машины", "Грань будущего", "Район №9", "Пятый элемент", "Контакт"],
    "триллер": ["Семь", "Пленницы", "Исчезнувшая", "Зодиак", "Престиж", "Помни", "Старикам тут не место", "Стрингер", "Остров проклятых", "Паразиты"],
    "драма": ["Побег из Шоушенка", "Зеленая миля", "Одержимость", "Форрест Гамп", "1+1", "Список Шиндлера", "Ла-Ла Ленд", "Оппенгеймер", "Социальная сеть"],
    "криминал": ["Криминальное чтиво", "Отступники", "Славные парни", "Большой куш", "Карты, деньги, два ствола", "Крёстный отец", "Волк с Уолл-стрит", "Джентльмены"],
    "комедия": ["Отель «Гранд Будапешт»", "Джентльмены", "1+1", "Волк с Уолл-стрит", "Типа крутые легавые", "Достать ножи", "Шоу Трумана"],
    "аниме": ["Унесённые призраками", "Твоё имя", "Тетрадь смерти", "Стальной алхимик: Братство", "Ковбой Бибоп", "Магическая битва", "Сага о Винланде", "Ходячий замок"],
    "боевик": ["Джон Уик", "Безумный Макс: Дорога ярости", "Тёмный рыцарь", "Гладиатор", "Казино Рояль", "Рейд", "Топ Ган: Мэверик"],
    "детектив": ["Достать ножи", "Шерлок", "Настоящий детектив", "Остров проклятых", "Секреты Лос-Анджелеса", "Невидимый гость", "Зодиак"],
    "приключения": ["Властелин колец: Братство кольца", "Пираты Карибского моря", "Аватар", "Индиана Джонс", "Хоббит", "Гладиатор"],
    "фэнтези": ["Властелин колец: Братство кольца", "Дом Дракона", "Ведьмак", "Гарри Поттер и узник Азкабана", "Лабиринт Фавна"],
    "ужасы": ["Сияние", "Прочь", "Реинкарнация", "Заклятие", "Тихое место", "Солнцестояние", "Чужой"]
  };
  const seriesPool = ["Разделение", "Тьма", "Лучше звоните Солу", "Настоящий детектив", "Фарго", "Сёгун", "Одни из нас", "Озарк", "Медведь", "Чернобыль"];

  const queries = [];
  const usedQ = new Set();
  const primaryAnchor = anchors[0];
  for (const a of anchors.slice(0, 2)) {
    const comps = anchorCompanions[String(a.kpId)];
    if (comps && comps.length) {
      for (let k = 0; k < 2; k++) {
        const q = comps[(refreshSalt * 2 + k) % comps.length];
        if (!usedQ.has(q.toLowerCase())) {
          usedQ.add(q.toLowerCase());
          queries.push({ q, hint: `Атмосфера и стиль как в «${a.title}»` });
        }
      }
    }
  }
  topGenres.slice(0, 3).forEach((g, idx) => {
    const pool = pools[g.toLowerCase()];
    if (pool && pool.length) {
      for (let step = 0; step < 2; step++) {
        const q = pool[(refreshSalt * 2 + idx * 3 + step) % pool.length];
        if (!usedQ.has(q.toLowerCase())) {
          usedQ.add(q.toLowerCase());
          queries.push({
            q,
            hint: primaryAnchor ? `Похоже на «${primaryAnchor.title}» · ${g}` : `Топ жанра · ${g}`
          });
        }
      }
    }
  });
  if (prefersSeries) {
    const sq = seriesPool[(refreshSalt + anchors.length) % seriesPool.length];
    if (!usedQ.has(sq.toLowerCase())) {
      usedQ.add(sq.toLowerCase());
      queries.push({ q: sq, hint: "Сериал с высоким рейтингом под ваш вкус" });
    }
  }
  if (!queries.length && primaryAnchor?.title) {
    const w = String(primaryAnchor.title).split(/\s+/).find((x) => x.length >= 4);
    if (w) queries.push({ q: w, hint: `Похоже на «${primaryAnchor.title}»` });
  }

  // Pass 1: High-signal Kinopoisk Suggest V2 queries (real high-res posters + KP ratings >= 6.6)
  for (const item of queries.slice(0, 6)) {
    if (byId.size >= 18) break;
    try {
      const results = await searchKinopoiskV2(item.q);
      const ranked = results
        .filter((m) => !exclude.has(String(m.kpId)) && !byId.has(m.kpId))
        .filter((m) => !m.ratingKp || m.ratingKp >= 6.6)
        .sort((a, b) => {
          const sa = (a.ratingKp || 0) * 10 + (a.title.toLowerCase() === item.q.toLowerCase() ? 80 : a.title.toLowerCase().startsWith(item.q.toLowerCase()) ? 45 : 0);
          const sb = (b.ratingKp || 0) * 10 + (b.title.toLowerCase() === item.q.toLowerCase() ? 80 : b.title.toLowerCase().startsWith(item.q.toLowerCase()) ? 45 : 0);
          return sb - sa;
        });
      for (const m of ranked.slice(0, 2)) {
        if (byId.size >= 18) break;
        const enrichedGenres = (m.genres?.length || 0) <= 1 && topGenres.length
          ? [...new Set([...(m.genres || []), ...topGenres.slice(0, 2)])]
          : m.genres;
        byId.set(m.kpId, { ...m, genres: enrichedGenres });
        reasonHints[m.kpId] = item.hint;
      }
    } catch {
      // ignore transient error
    }
  }

  // Pass 2: Supplementary Wikidata director/franchise graph for primary anchor (quality-filtered)
  if (primaryAnchor && byId.size < 20) {
    const wd = await queryWikidataSimilarForSeed(primaryAnchor).catch(() => []);
    for (const { movie, reason } of wd) {
      if (byId.size >= 22) break;
      if (exclude.has(String(movie.kpId)) || byId.has(movie.kpId)) continue;
      if (!movie.ratingKp && byId.size >= 10) continue;
      byId.set(movie.kpId, movie);
      reasonHints[movie.kpId] = reason;
    }
  }

  const payload = { candidates: [...byId.values()], reasonHints };
  if (payload.candidates.length) {
    setCached(liveRecsCache, cacheKey, payload);
  }
  return payload;
}

const server = http.createServer(async (req, res) => {
  try {
    const reqUrl = new URL(req.url || "/", `http://127.0.0.1:${PORT}`);
    const pathname = reqUrl.pathname;
    const isLocal = isLoopbackRemote(req);

    // LAN security boundary: non-loopback clients may ONLY reach PIN-protected /api/handoff/* routes
    if (!isLocal) {
      res.setHeader("Access-Control-Allow-Origin", "*");
      res.setHeader("Access-Control-Allow-Headers", "Content-Type, X-Mauve-Pin");
      res.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
      if (req.method === "OPTIONS") {
        res.writeHead(204);
        return res.end();
      }
      if (!pathname.startsWith("/api/handoff/") || pathname === "/api/handoff/info" || pathname === "/api/handoff/rotate-pin") {
        return sendJson(res, 403, { error: "Forbidden on LAN" });
      }
      if (!verifyHandoffPin(req, reqUrl)) {
        return sendJson(res, 401, { error: "Invalid Handoff PIN" });
      }
    }

    // ========================
    // LAN Handoff APIs (Android / iPad <-> Mauve PC, #14 / #84)
    // ========================
    if (pathname === "/api/handoff/info" && req.method === "GET") {
      return sendJson(res, 200, {
        pin: handoffPin,
        port: PORT,
        ips: getLanIpv4Addresses(),
        deviceName: os.hostname(),
        version: APP_VERSION,
        handoff: latestHandoff
      });
    }

    if (pathname === "/api/handoff/rotate-pin" && req.method === "POST") {
      return sendJson(res, 200, {
        pin: rotateHandoffPin(),
        port: PORT,
        ips: getLanIpv4Addresses(),
        deviceName: os.hostname()
      });
    }

    if (pathname === "/api/handoff/ping" && req.method === "GET") {
      return sendJson(res, 200, {
        ok: true,
        deviceName: os.hostname(),
        version: APP_VERSION
      });
    }

    if (pathname === "/api/handoff/latest" && req.method === "GET") {
      return sendJson(res, 200, { ok: true, handoff: latestHandoff });
    }

    if (pathname === "/api/handoff/push" && req.method === "POST") {
      const body = JSON.parse((await readBody(req, 64 * 1024)).toString("utf-8") || "{}");
      const kpId = String(body.kpId || "").trim();
      if (!/^\d{1,12}$/.test(kpId)) {
        return sendJson(res, 400, { error: "Invalid kpId" });
      }
      latestHandoff = {
        kpId,
        title: String(body.title || `Фильм #${kpId}`).slice(0, 160),
        mediaType: String(body.mediaType || "FILM").toUpperCase() === "SERIES" ? "SERIES" : "FILM",
        positionSeconds: Math.max(0, Math.floor(Number(body.positionSeconds) || 0)),
        season: Math.max(0, Math.floor(Number(body.season) || 0)),
        episode: Math.max(0, Math.floor(Number(body.episode) || 0)),
        posterUrl: String(body.posterUrl || "").slice(0, 500),
        fromDevice: String(body.fromDevice || (isLocal ? "Mauve PC" : "Мобильное устройство")).slice(0, 80),
        isRemoteOrigin: !isLocal,
        updatedAtEpochMs: Date.now()
      };
      return sendJson(res, 200, { ok: true, handoff: latestHandoff });
    }

    if (pathname === "/api/version" && req.method === "GET") {
      return sendJson(res, 200, { version: APP_VERSION });
    }

    // ========================
    // In-App Updater APIs (Firebase Firestore + GitHub Releases + Custom JSON + EXE Launcher)
    // ========================
    if (pathname === "/api/update/status" && req.method === "GET") {
      return sendJson(res, 200, desktopUpdater.getSnapshot());
    }

    if (pathname === "/api/update/config" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      desktopUpdater.saveConfig(body);
      return sendJson(res, 200, desktopUpdater.getSnapshot());
    }

    if (pathname === "/api/update/check" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      const snap = await desktopUpdater.checkUpdates(Boolean(body.silent));
      return sendJson(res, 200, snap);
    }

    if (pathname === "/api/update/download" && req.method === "POST") {
      try {
        const snap = desktopUpdater.startDownload();
        return sendJson(res, 200, snap);
      } catch (err) {
        return sendJson(res, 400, { error: err?.message || "Не удалось начать загрузку" });
      }
    }

    if (pathname === "/api/update/cancel" && req.method === "POST") {
      return sendJson(res, 200, desktopUpdater.cancelDownload());
    }

    if (pathname === "/api/update/install" && req.method === "POST") {
      try {
        const resLaunch = desktopUpdater.launchInstaller();
        return sendJson(res, 200, resLaunch);
      } catch (err) {
        return sendJson(res, 400, { error: err?.message || "Не удалось запустить установщик" });
      }
    }

    if (pathname === "/api/update/open-url" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      try {
        return sendJson(res, 200, desktopUpdater.openExternalUrl(body.url));
      } catch (err) {
        return sendJson(res, 400, { error: err?.message || "Некорректная ссылка" });
      }
    }

    if (pathname === "/api/search" && req.method === "GET") {
      const q = reqUrl.searchParams.get("q") || "";
      const items = await handleSearch(q);
      return sendJson(res, 200, { items });
    }

    if (pathname === "/api/streams" && req.method === "GET") {
      const kpId = reqUrl.searchParams.get("kpId") || "";
      const refresh = reqUrl.searchParams.get("refresh") === "1";
      const result = await handleGetStreams(kpId, refresh);
      return sendJson(res, 200, result);
    }

    if (pathname === "/api/hls-proxy" && req.method === "GET") {
      const targetUrl = reqUrl.searchParams.get("url") || "";
      const ref = reqUrl.searchParams.get("ref") || "";
      const pl = reqUrl.searchParams.get("pl") || "";
      return await handleHlsProxy(req, res, targetUrl, ref, pl);
    }

    if (pathname === "/api/player/external" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      const targetUrl = String(body.url || "").trim();
      const title = String(body.title || "Mauve").replace(/[\r\n]/g, " ").slice(0, 120);
      if (!isSafePublicHttpOrigin(targetUrl)) {
        return sendJson(res, 400, { error: "Некорректная ссылка потока" });
      }
      const candidates = [
        { name: "mpv", bins: ["mpv.exe", "C:\\Program Files\\mpv\\mpv.exe", path.join(process.env.LOCALAPPDATA || "", "Programs", "mpv", "mpv.exe")] },
        { name: "vlc", bins: ["vlc.exe", "C:\\Program Files\\VideoLAN\\VLC\\vlc.exe", "C:\\Program Files (x86)\\VideoLAN\\VLC\\vlc.exe"] }
      ];
      let chosen = null;
      for (const c of candidates) {
        for (const b of c.bins) {
          if (path.isAbsolute(b)) {
            if (fs.existsSync(b)) { chosen = { name: c.name, bin: b }; break; }
          } else {
            try {
              const found = execFileSync("where.exe", [b], { encoding: "utf-8", windowsHide: true, timeout: 1500 })
                .split(/\r?\n/)[0]?.trim();
              if (found && fs.existsSync(found)) { chosen = { name: c.name, bin: found }; break; }
            } catch { /* not in PATH */ }
          }
        }
        if (chosen) break;
      }
      if (!chosen) {
        return sendJson(res, 404, { error: "Не найден MPV или VLC. Установите MPV или VLC для внешнего плеера." });
      }
      const args = chosen.name === "mpv"
        ? [`--force-media-title=${title}`, "--ontop", targetUrl]
        : [`--meta-title=${title}`, targetUrl];
      const child = spawn(chosen.bin, args, { detached: true, stdio: "ignore", windowsHide: false });
      child.unref();
      return sendJson(res, 200, { launched: true, player: chosen.name });
    }

    if (pathname === "/api/proxy-mp4" && req.method === "GET") {
      const targetUrl = reqUrl.searchParams.get("url") || "";
      if (!isSafePublicHttpOrigin(targetUrl)) {
        res.writeHead(400);
        return res.end("Invalid MP4 URL");
      }
      const headers = {
        "User-Agent": IPAD_SAFARI_UA,
        Referer: "https://obrut.show/",
        ...(req.headers.range ? { Range: req.headers.range } : {})
      };
      const upstream = await fetch(targetUrl, { headers, signal: AbortSignal.timeout(25000) });
      if (!upstream.ok || !upstream.body) {
        res.writeHead(upstream.status || 502);
        return res.end("Upstream MP4 error");
      }
      const outHeaders = {
        "Content-Type": upstream.headers.get("content-type") || "video/mp4",
        "Accept-Ranges": "bytes",
        "Cache-Control": "no-store"
      };
      const cl = upstream.headers.get("content-length");
      const cr = upstream.headers.get("content-range");
      if (cl) outHeaders["Content-Length"] = cl;
      if (cr) outHeaders["Content-Range"] = cr;
      res.writeHead(upstream.status, outHeaders);
      const nodeStream = Readable.fromWeb(upstream.body);
      req.on("close", () => { try { nodeStream.destroy(); } catch { /* ignore */ } });
      nodeStream.on("error", () => { try { res.end(); } catch { /* ignore */ } });
      nodeStream.pipe(res);
      return;
    }

    if (pathname === "/api/downloads" && req.method === "GET") {
      return sendJson(res, 200, { downloads: downloadsList });
    }

    if (pathname === "/api/downloads/start" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      try {
        const entry = await startOfflineDownloadJob(body);
        return sendJson(res, 200, { download: entry });
      } catch (err) {
        return sendJson(res, 400, { error: String(err?.message || "Не удалось начать загрузку") });
      }
    }

    if (pathname === "/api/downloads/cancel" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      const id = String(body.id || "").trim();
      const ctrl = activeDownloadControllers.get(id);
      if (ctrl) {
        try { ctrl.abort(); } catch { /* ignore */ }
        activeDownloadControllers.delete(id);
      }
      downloadsList = downloadsList.filter((d) => d.id !== id);
      saveDownloadsIndex();
      return sendJson(res, 200, { ok: true, downloads: downloadsList });
    }

    if (pathname.startsWith("/api/downloads/file/") && req.method === "GET") {
      const id = decodeURIComponent(pathname.slice("/api/downloads/file/".length)).replace(/[^a-zA-Z0-9_-]/g, "");
      const item = downloadsList.find((d) => d.id === id && d.status === "completed");
      if (!item) {
        res.writeHead(404);
        return res.end("Offline file not found");
      }
      const filePath = path.join(DOWNLOADS_DIR, path.basename(item.fileName || ""));
      if (!fs.existsSync(filePath)) {
        res.writeHead(404);
        return res.end("File missing on disk");
      }
      const stat = fs.statSync(filePath);
      const total = stat.size;
      const range = req.headers.range;
      if (range) {
        const m = String(range).match(/bytes=(\d+)-(\d*)/i);
        const start = m ? Math.min(total - 1, Number(m[1]) || 0) : 0;
        const end = m && m[2] ? Math.min(total - 1, Number(m[2])) : Math.min(total - 1, start + 4 * 1024 * 1024 - 1);
        res.writeHead(206, {
          "Content-Type": "video/mp4",
          "Content-Range": `bytes ${start}-${end}/${total}`,
          "Accept-Ranges": "bytes",
          "Content-Length": end - start + 1,
          "Cache-Control": "no-store"
        });
        fs.createReadStream(filePath, { start, end }).pipe(res);
      } else {
        res.writeHead(200, {
          "Content-Type": "video/mp4",
          "Accept-Ranges": "bytes",
          "Content-Length": total,
          "Cache-Control": "no-store"
        });
        fs.createReadStream(filePath).pipe(res);
      }
      return;
    }

    if (pathname.startsWith("/api/downloads/") && req.method === "DELETE") {
      const id = decodeURIComponent(pathname.slice("/api/downloads/".length)).replace(/[^a-zA-Z0-9_-]/g, "");
      const ctrl = activeDownloadControllers.get(id);
      if (ctrl) {
        try { ctrl.abort(); } catch { /* ignore */ }
        activeDownloadControllers.delete(id);
      }
      const item = downloadsList.find((d) => d.id === id);
      if (item?.fileName) {
        const fp = path.join(DOWNLOADS_DIR, path.basename(item.fileName));
        try { if (fs.existsSync(fp)) fs.unlinkSync(fp); } catch { /* ignore */ }
        try { if (fs.existsSync(`${fp}.part`)) fs.unlinkSync(`${fp}.part`); } catch { /* ignore */ }
      }
      downloadsList = downloadsList.filter((d) => d.id !== id);
      saveDownloadsIndex();
      return sendJson(res, 200, { ok: true, downloads: downloadsList });
    }

    if (pathname === "/api/movie-details" && req.method === "GET") {
      const kpId = reqUrl.searchParams.get("kpId") || "";
      const title = reqUrl.searchParams.get("title") || "";
      const year = reqUrl.searchParams.get("year") || "";
      const result = await handleMovieDetails(kpId, title, year);
      return sendJson(res, 200, result);
    }

    if (pathname === "/api/recommendations/live" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      const result = await handleLiveRecommendations(
        Array.isArray(body.seeds) ? body.seeds : [],
        Array.isArray(body.excludeIds) ? body.excludeIds : [],
        Number(body.refreshSalt) || 0
      );
      return sendJson(res, 200, result);
    }

    if (pathname === "/player-frame" && req.method === "GET") {
      const targetUrl = reqUrl.searchParams.get("url") || "";
      const type = (reqUrl.searchParams.get("type") || "").toUpperCase();
      if (!/^https?:\/\//i.test(targetUrl)) {
        res.writeHead(400);
        return res.end("Invalid stream URL");
      }
      res.writeHead(200, {
        "Content-Type": "text/html; charset=utf-8",
        "Cache-Control": "no-store"
      });
      return res.end(buildCleanPlayerFrameHtml(targetUrl, type));
    }

    if (pathname === "/api/ocr" && req.method === "POST") {
      const raw = (await readBody(req)).toString("utf-8");
      const { imageDataUrl } = JSON.parse(raw || "{}");
      if (!imageDataUrl) return sendJson(res, 400, { error: "Изображение не передано" });
      const text = await handleOcr(imageDataUrl);
      if (!text) return sendJson(res, 422, { error: "Не удалось распознать текст на скриншоте" });
      return sendJson(res, 200, { text });
    }

    if (pathname === "/api/ai/gemini" && req.method === "POST") {
      const raw = (await readBody(req)).toString("utf-8");
      const { prompt, apiKey } = JSON.parse(raw || "{}");
      if (!prompt || !apiKey) return sendJson(res, 400, { error: "Missing prompt or apiKey" });
      const result = await handleGeminiAi(prompt, apiKey);
      if (!result) return sendJson(res, 502, { error: "Gemini unavailable" });
      return sendJson(res, 200, result);
    }

    // ========================
    // Firebase Auth, Remembered Device & Cloud Firestore Sync (Spark Free Tier)
    // ========================
    if (pathname === "/api/auth/session" && req.method === "GET") {
      const devState = getOrCreateDeviceState();
      let session = devState.session;
      if (session && session.refreshToken && (!session.expiresAtMs || Date.now() >= session.expiresAtMs - 60_000)) {
        try {
          const refreshed = await authRefresh({ refreshToken: session.refreshToken });
          session = {
            ...session,
            idToken: refreshed.idToken,
            refreshToken: refreshed.refreshToken || session.refreshToken,
            expiresAtMs: refreshed.expiresAtMs
          };
          if (devState.rememberDevice) {
            persistDeviceSession(session, true);
          }
        } catch {
          // Offline or expired: keep cached session so offline mode still works
        }
      }
      const ownerId = session?.uid || "guest";
      const ownerData = loadOwnerDiskData(ownerId);
      return sendJson(res, 200, {
        device: {
          deviceId: devState.deviceId,
          deviceName: devState.deviceName,
          platform: devState.platform,
          rememberDevice: devState.rememberDevice
        },
        session,
        ownerData
      });
    }

    if (pathname === "/api/auth/register" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      try {
        const user = await authRegister(body);
        const remember = body.rememberDevice !== false;
        const dev = persistDeviceSession(remember ? { ...user, createdAtMs: Date.now() } : null, remember);
        return sendJson(res, 200, {
          user,
          device: { deviceId: dev.deviceId, deviceName: dev.deviceName, platform: dev.platform, rememberDevice: dev.rememberDevice }
        });
      } catch (err) {
        return sendJson(res, err.status || 400, { error: err.message });
      }
    }

    if (pathname === "/api/auth/signin" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      try {
        const user = await authSignIn(body);
        const remember = body.rememberDevice !== false;
        const dev = persistDeviceSession(remember ? { ...user, createdAtMs: Date.now() } : null, remember);
        const ownerData = loadOwnerDiskData(user.uid);
        return sendJson(res, 200, {
          user,
          ownerData,
          device: { deviceId: dev.deviceId, deviceName: dev.deviceName, platform: dev.platform, rememberDevice: dev.rememberDevice }
        });
      } catch (err) {
        return sendJson(res, err.status || 400, { error: err.message });
      }
    }

    if (pathname === "/api/auth/remember" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      const remember = Boolean(body.rememberDevice);
      const cur = getOrCreateDeviceState();
      let sessionToSave = null;
      if (remember) {
        const incoming = body.session;
        if (incoming && typeof incoming === "object" && typeof incoming.uid === "string" && incoming.uid.trim() && typeof incoming.refreshToken === "string" && incoming.refreshToken.trim()) {
          sessionToSave = {
            uid: incoming.uid.trim(),
            email: typeof incoming.email === "string" ? incoming.email : "",
            displayName: typeof incoming.displayName === "string" ? incoming.displayName : "",
            idToken: typeof incoming.idToken === "string" ? incoming.idToken : "",
            refreshToken: incoming.refreshToken.trim(),
            expiresAtMs: Number(incoming.expiresAtMs) || 0,
            createdAtMs: Number(incoming.createdAtMs) || Date.now()
          };
        } else if (cur.session && cur.session.uid && cur.session.refreshToken) {
          sessionToSave = cur.session;
        } else {
          return sendJson(res, 400, { error: "Некорректные данные сессии для запоминания устройства" });
        }
      }
      const dev = persistDeviceSession(sessionToSave, remember);
      return sendJson(res, 200, {
        device: { deviceId: dev.deviceId, deviceName: dev.deviceName, platform: dev.platform, rememberDevice: dev.rememberDevice }
      });
    }

    if (pathname === "/api/auth/logout" && req.method === "POST") {
      clearDeviceSession();
      const guestData = loadOwnerDiskData("guest");
      return sendJson(res, 200, { ok: true, guestData });
    }

    if (pathname === "/api/auth/refresh" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      try {
        const refreshed = await authRefresh(body);
        const cur = getOrCreateDeviceState();
        if (cur.rememberDevice && cur.session && cur.session.uid === refreshed.uid) {
          persistDeviceSession({
            ...cur.session,
            idToken: refreshed.idToken,
            refreshToken: refreshed.refreshToken || cur.session.refreshToken,
            expiresAtMs: refreshed.expiresAtMs
          }, true);
        }
        return sendJson(res, 200, refreshed);
      } catch (err) {
        return sendJson(res, err.status || 401, { error: err.message });
      }
    }

    if (pathname === "/api/auth/reset" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      try {
        await authSendPasswordReset(body);
        return sendJson(res, 200, { ok: true });
      } catch (err) {
        return sendJson(res, err.status || 400, { error: err.message });
      }
    }

    if (pathname === "/api/auth/profile" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      try {
        const updated = await authUpdateDisplayName(body);
        const cur = getOrCreateDeviceState();
        if (cur.rememberDevice && cur.session) {
          persistDeviceSession({ ...cur.session, displayName: updated.displayName }, true);
        }
        return sendJson(res, 200, updated);
      } catch (err) {
        return sendJson(res, err.status || 400, { error: err.message });
      }
    }

    if (pathname === "/api/sync/local-save" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      if (body.ownerId && body.payload) {
        saveOwnerDiskData(body.ownerId, body.payload);
      }
      return sendJson(res, 200, { ok: true });
    }

    if (pathname === "/api/sync/pull" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      try {
        const snapshot = await firestorePullSnapshot(body);
        return sendJson(res, 200, snapshot);
      } catch (err) {
        return sendJson(res, err.status || 502, { error: err.message });
      }
    }

    if (pathname === "/api/sync/push" && req.method === "POST") {
      const body = JSON.parse((await readBody(req)).toString("utf-8") || "{}");
      try {
        const result = await firestorePushChanges(body);
        return sendJson(res, 200, result);
      } catch (err) {
        return sendJson(res, err.status || 502, { error: err.message });
      }
    }

    // Static assets
    let filePath = path.join(PUBLIC_DIR, pathname === "/" ? "index.html" : pathname);
    if (!filePath.startsWith(PUBLIC_DIR)) {
      res.writeHead(403);
      return res.end("Forbidden");
    }
    if (!fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
      filePath = path.join(PUBLIC_DIR, "index.html");
    }
    const ext = path.extname(filePath).toLowerCase();
    res.writeHead(200, { "Content-Type": MIME_TYPES[ext] || "application/octet-stream" });
    fs.createReadStream(filePath).pipe(res);
  } catch (err) {
    sendJson(res, 500, { error: err?.message || "Internal error" });
  }
});

function openDesktopWindow(url) {
  const candidates = [
    "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe",
    "C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe",
    "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe"
  ];
  const browser = candidates.find((p) => fs.existsSync(p));
  if (browser) {
    spawn(browser, [`--app=${url}`, "--window-size=1280,820"], {
      detached: true,
      stdio: "ignore"
    }).unref();
  } else {
    spawn("cmd", ["/c", "start", "", url], { detached: true, stdio: "ignore" }).unref();
  }
}

server.listen(PORT, "0.0.0.0", () => {
  const url = `http://127.0.0.1:${PORT}`;
  const lanIps = getLanIpv4Addresses();
  console.log(`Mauve Desktop running at ${url}` + (lanIps.length ? ` (LAN Handoff: http://${lanIps[0]}:${PORT}, PIN ${handoffPin})` : ""));
  if (process.argv.includes("--open-app")) {
    openDesktopWindow(url);
  }
});
