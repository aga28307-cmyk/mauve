import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import crypto from "node:crypto";
import { execFileSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));

// Persistent per-PC storage directory (survives port changes, WebView2 resets, and .exe upgrades)
const DATA_DIR = path.join(
  process.env.LOCALAPPDATA || process.env.APPDATA || os.homedir(),
  "Mauve"
);
const DEVICE_STATE_PATH = path.join(DATA_DIR, "device-session.json");
const DPAPI_KEY_PATH = path.join(DATA_DIR, "device.dpapi.key");

let cachedSessionAesKey = null;

function ensureDataDir() {
  try {
    fs.mkdirSync(DATA_DIR, { recursive: true });
  } catch {
    // ignore
  }
}

function getOrCreateSessionAesKey() {
  if (cachedSessionAesKey) return cachedSessionAesKey;
  ensureDataDir();
  if (process.platform === "win32") {
    try {
      if (fs.existsSync(DPAPI_KEY_PATH)) {
        const b64 = fs.readFileSync(DPAPI_KEY_PATH, "utf8").trim();
        if (b64) {
          const ps = [
            "Add-Type -AssemblyName System.Security;",
            `$raw=[Convert]::FromBase64String('${b64.replace(/'/g, "")}');`,
            "$dec=[Security.Cryptography.ProtectedData]::Unprotect($raw,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser);",
            "[Console]::Write([Convert]::ToBase64String($dec))"
          ].join(" ");
          const plainB64 = execFileSync("powershell.exe", ["-NoProfile", "-NonInteractive", "-Command", ps], {
            encoding: "utf8",
            windowsHide: true,
            timeout: 8000
          }).trim();
          const buf = Buffer.from(plainB64, "base64");
          if (buf.length === 32) {
            cachedSessionAesKey = buf;
            return buf;
          }
        }
      }
      const key = crypto.randomBytes(32);
      const keyB64 = key.toString("base64");
      const ps = [
        "Add-Type -AssemblyName System.Security;",
        `$raw=[Convert]::FromBase64String('${keyB64}');`,
        "$enc=[Security.Cryptography.ProtectedData]::Protect($raw,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser);",
        "[Console]::Write([Convert]::ToBase64String($enc))"
      ].join(" ");
      const encB64 = execFileSync("powershell.exe", ["-NoProfile", "-NonInteractive", "-Command", ps], {
        encoding: "utf8",
        windowsHide: true,
        timeout: 8000
      }).trim();
      if (encB64) {
        fs.writeFileSync(DPAPI_KEY_PATH, encB64, "utf8");
        cachedSessionAesKey = key;
        return key;
      }
    } catch {
      // Fallback below if DPAPI unavailable in restricted shell
    }
  }
  const fallbackMaterial = `${os.hostname()}|${os.userInfo().username}|mauve-local-v1`;
  cachedSessionAesKey = crypto.createHash("sha256").update(fallbackMaterial).digest();
  return cachedSessionAesKey;
}

function encryptSessionObject(session) {
  if (!session || typeof session !== "object") return null;
  try {
    const key = getOrCreateSessionAesKey();
    const iv = crypto.randomBytes(12);
    const cipher = crypto.createCipheriv("aes-256-gcm", key, iv);
    const plain = JSON.stringify(session);
    const encrypted = Buffer.concat([cipher.update(plain, "utf8"), cipher.final()]);
    const tag = cipher.getAuthTag();
    return {
      __enc: "dpapi-aes-256-gcm-v1",
      iv: iv.toString("base64"),
      tag: tag.toString("base64"),
      data: encrypted.toString("base64")
    };
  } catch {
    return null;
  }
}

function decryptSessionObject(rawSession) {
  if (!rawSession || typeof rawSession !== "object") return null;
  if (rawSession.__enc === "dpapi-aes-256-gcm-v1") {
    try {
      const key = getOrCreateSessionAesKey();
      const iv = Buffer.from(String(rawSession.iv || ""), "base64");
      const tag = Buffer.from(String(rawSession.tag || ""), "base64");
      const data = Buffer.from(String(rawSession.data || ""), "base64");
      const decipher = crypto.createDecipheriv("aes-256-gcm", key, iv);
      decipher.setAuthTag(tag);
      const plain = Buffer.concat([decipher.update(data), decipher.final()]).toString("utf8");
      const parsed = JSON.parse(plain);
      return parsed && parsed.uid ? parsed : null;
    } catch {
      return null;
    }
  }
  // Legacy plaintext migration support
  return rawSession.uid ? rawSession : null;
}

function readJsonSafe(filePath) {
  if (!fs.existsSync(filePath)) return { exists: false, data: null };
  try {
    return { exists: true, data: JSON.parse(fs.readFileSync(filePath, "utf8")) };
  } catch {
    return { exists: true, data: null, error: true };
  }
}

function writeJsonSafe(filePath, data) {
  try {
    ensureDataDir();
    const tmp = `${filePath}.tmp`;
    fs.writeFileSync(tmp, JSON.stringify(data, null, 2), "utf8");
    fs.renameSync(tmp, filePath);
  } catch {
    try {
      fs.writeFileSync(filePath, JSON.stringify(data, null, 2), "utf8");
    } catch {
      // ignore
    }
  }
}

export function getOrCreateDeviceState() {
  const res = readJsonSafe(DEVICE_STATE_PATH);
  const existing = res.data;
  const hostName = os.hostname() || "Windows PC";
  if (existing && existing.deviceId) {
    const decryptedSession = decryptSessionObject(existing.session);
    return {
      deviceId: String(existing.deviceId),
      deviceName: existing.deviceName || hostName,
      platform: `Windows ${os.release()}`,
      rememberDevice: existing.rememberDevice !== false,
      session: decryptedSession
    };
  }
  const fresh = {
    deviceId: crypto.randomUUID(),
    deviceName: hostName,
    platform: `Windows ${os.release()}`,
    rememberDevice: true,
    session: null
  };
  // Never overwrite an existing unreadable/locked file with a blank session
  if (!res.exists) {
    writeJsonSafe(DEVICE_STATE_PATH, fresh);
  }
  return fresh;
}

export function persistDeviceSession(session, rememberDevice = true) {
  const cur = getOrCreateDeviceState();
  const nextPlain = {
    ...cur,
    rememberDevice: Boolean(rememberDevice),
    session: rememberDevice && session ? session : null,
    updatedAtMs: Date.now()
  };
  const nextDisk = {
    ...nextPlain,
    session: nextPlain.session ? encryptSessionObject(nextPlain.session) : null
  };
  writeJsonSafe(DEVICE_STATE_PATH, nextDisk);
  return nextPlain;
}

export function clearDeviceSession() {
  const cur = getOrCreateDeviceState();
  const next = {
    ...cur,
    session: null,
    updatedAtMs: Date.now()
  };
  writeJsonSafe(DEVICE_STATE_PATH, next);
  return next;
}

export function loadOwnerDiskData(ownerId) {
  const safe = String(ownerId || "guest").replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 80);
  return readJsonSafe(path.join(DATA_DIR, `owner_${safe}.json`));
}

export function saveOwnerDiskData(ownerId, payload) {
  if (!payload || typeof payload !== "object") return;
  const safe = String(ownerId || "guest").replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 80);
  writeJsonSafe(path.join(DATA_DIR, `owner_${safe}.json`), payload);
}

/**
 * Loads Firebase project configuration (Spark free tier) matching Android app's google-services.json.
 */
function loadFirebaseConfig() {
  const fallback = {
    projectId: process.env.MAUVE_FIREBASE_PROJECT_ID || "mauve-2facb",
    apiKey: process.env.MAUVE_FIREBASE_API_KEY || "AIzaSyCK9hXuOe69nx49mifngNJR1jzDwHe7yOM"
  };
  const candidates = [
    path.join(__dirname, "firebase-config.json"),
    path.join(__dirname, "..", "app", "google-services.json")
  ];
  for (const file of candidates) {
    try {
      if (!fs.existsSync(file)) continue;
      const json = JSON.parse(fs.readFileSync(file, "utf8"));
      if (json.projectId && json.apiKey) {
        return { projectId: String(json.projectId), apiKey: String(json.apiKey) };
      }
      const projId = json?.project_info?.project_id;
      const apiKey = json?.client?.[0]?.api_key?.[0]?.current_key;
      if (projId && apiKey) {
        return { projectId: String(projId), apiKey: String(apiKey) };
      }
    } catch {
      // use fallback
    }
  }
  return fallback;
}

const FB = loadFirebaseConfig();
const AUTH_BASE = "https://identitytoolkit.googleapis.com/v1";
const TOKEN_BASE = "https://securetoken.googleapis.com/v1";
const FIRESTORE_DOC_ROOT = `https://firestore.googleapis.com/v1/projects/${FB.projectId}/databases/(default)/documents`;
const FIRESTORE_COMMIT_URL = `https://firestore.googleapis.com/v1/projects/${FB.projectId}/databases/(default)/documents:commit`;
const FIRESTORE_DOC_PREFIX = `projects/${FB.projectId}/databases/(default)/documents`;

const EMAIL_RE = /^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/;

function mapFirebaseError(rawMsg) {
  const code = String(rawMsg || "").toUpperCase();
  if (code.includes("EMAIL_EXISTS")) return "Аккаунт с таким email уже зарегистрирован.";
  if (code.includes("EMAIL_NOT_FOUND")) return "Аккаунт с таким email не найден.";
  if (code.includes("INVALID_PASSWORD") || code.includes("INVALID_LOGIN_CREDENTIALS")) {
    return "Неверный email или пароль.";
  }
  if (code.includes("WEAK_PASSWORD")) return "Пароль должен содержать минимум 6 символов.";
  if (code.includes("INVALID_EMAIL")) return "Введите корректный адрес электронной почты.";
  if (code.includes("USER_DISABLED")) return "Этот аккаунт временно отключён.";
  if (code.includes("TOO_MANY_ATTEMPTS")) return "Слишком много попыток. Подождите немного и попробуйте снова.";
  if (code.includes("CONFIGURATION_NOT_FOUND")) {
    return "Authentication ещё не включён в Firebase Console (mauve-2facb).";
  }
  if (code.includes("PERMISSION_DENIED")) {
    return "Нет прав доступа в Cloud Firestore. Проверьте правила firestore.rules.";
  }
  if (code.includes("NOT_FOUND") && code.includes("DATABASE")) {
    return "База Cloud Firestore ещё не создана в Firebase Console (тариф Spark).";
  }
  if (code.includes("TOKEN_EXPIRED") || code.includes("INVALID_ID_TOKEN")) {
    return "Сессия истекла. Повторите вход.";
  }
  return rawMsg || "Ошибка подключения к Firebase.";
}

async function postJson(url, body, headers = {}) {
  const resp = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json", ...headers },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(12000)
  });
  const text = await resp.text();
  let json = {};
  try {
    json = text ? JSON.parse(text) : {};
  } catch {
    json = {};
  }
  if (!resp.ok) {
    const msg = json?.error?.message || `HTTP ${resp.status}`;
    const err = new Error(mapFirebaseError(msg));
    err.status = resp.status;
    err.rawCode = msg;
    throw err;
  }
  return json;
}

// ========================
// Firebase Auth REST
// ========================

export async function authRegister({ email, password, displayName }) {
  const cleanEmail = String(email || "").trim().toLowerCase();
  const cleanPass = String(password || "");
  const cleanName = String(displayName || "").trim().slice(0, 80);

  if (!EMAIL_RE.test(cleanEmail)) throw new Error("Введите корректный адрес электронной почты.");
  if (cleanPass.length < 6) throw new Error("Пароль должен содержать минимум 6 символов.");

  const reg = await postJson(`${AUTH_BASE}/accounts:signUp?key=${FB.apiKey}`, {
    email: cleanEmail,
    password: cleanPass,
    returnSecureToken: true
  });

  let finalName = cleanName;
  if (cleanName) {
    try {
      const upd = await postJson(`${AUTH_BASE}/accounts:update?key=${FB.apiKey}`, {
        idToken: reg.idToken,
        displayName: cleanName,
        returnSecureToken: false
      });
      finalName = upd.displayName || cleanName;
    } catch {
      // ignore displayName update failure
    }
  }

  return {
    uid: reg.localId,
    email: reg.email || cleanEmail,
    displayName: finalName,
    idToken: reg.idToken,
    refreshToken: reg.refreshToken,
    expiresAtMs: Date.now() + Math.max(300, Number(reg.expiresIn || 3600) - 60) * 1000
  };
}

export async function authSignIn({ email, password }) {
  const cleanEmail = String(email || "").trim().toLowerCase();
  const cleanPass = String(password || "");
  if (!EMAIL_RE.test(cleanEmail)) throw new Error("Введите корректный адрес электронной почты.");
  if (!cleanPass) throw new Error("Введите пароль.");

  const res = await postJson(`${AUTH_BASE}/accounts:signInWithPassword?key=${FB.apiKey}`, {
    email: cleanEmail,
    password: cleanPass,
    returnSecureToken: true
  });

  return {
    uid: res.localId,
    email: res.email || cleanEmail,
    displayName: res.displayName || "",
    idToken: res.idToken,
    refreshToken: res.refreshToken,
    expiresAtMs: Date.now() + Math.max(300, Number(res.expiresIn || 3600) - 60) * 1000
  };
}

export async function authRefresh({ refreshToken }) {
  const token = String(refreshToken || "").trim();
  if (!token) throw new Error("Отсутствует refreshToken.");
  const res = await postJson(`${TOKEN_BASE}/token?key=${FB.apiKey}`, {
    grant_type: "refresh_token",
    refresh_token: token
  });
  return {
    uid: res.user_id,
    idToken: res.id_token,
    refreshToken: res.refresh_token || token,
    expiresAtMs: Date.now() + Math.max(300, Number(res.expires_in || 3600) - 60) * 1000
  };
}

export async function authSendPasswordReset({ email }) {
  const cleanEmail = String(email || "").trim().toLowerCase();
  if (!EMAIL_RE.test(cleanEmail)) throw new Error("Введите корректный адрес электронной почты.");
  await postJson(`${AUTH_BASE}/accounts:sendOobCode?key=${FB.apiKey}`, {
    requestType: "PASSWORD_RESET",
    email: cleanEmail
  });
  return { ok: true };
}

export async function authUpdateDisplayName({ idToken, displayName }) {
  const cleanName = String(displayName || "").trim().slice(0, 80);
  if (!cleanName) throw new Error("Имя не может быть пустым.");
  const res = await postJson(`${AUTH_BASE}/accounts:update?key=${FB.apiKey}`, {
    idToken,
    displayName: cleanName,
    returnSecureToken: false
  });
  return { displayName: res.displayName || cleanName };
}

// ========================
// Firestore Value Codecs (100% compatible with Android & firestore.rules)
// ========================

function toFsVal(v) {
  if (typeof v === "boolean") return { booleanValue: v };
  if (typeof v === "number") {
    return Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v };
  }
  if (Array.isArray(v)) {
    return { arrayValue: { values: v.map((item) => toFsVal(item)) } };
  }
  return { stringValue: String(v ?? "") };
}

function fromFsVal(obj) {
  if (!obj || typeof obj !== "object") return undefined;
  if ("stringValue" in obj) return obj.stringValue;
  if ("booleanValue" in obj) return Boolean(obj.booleanValue);
  if ("integerValue" in obj) return Number(obj.integerValue);
  if ("doubleValue" in obj) return Number(obj.doubleValue);
  if ("arrayValue" in obj) {
    return (obj.arrayValue?.values || []).map(fromFsVal);
  }
  if ("nullValue" in obj) return null;
  return undefined;
}

function decodeDocument(doc) {
  if (!doc || !doc.fields) return null;
  const out = {};
  for (const [k, v] of Object.entries(doc.fields)) {
    out[k] = fromFsVal(v);
  }
  const nameParts = String(doc.name || "").split("/");
  out._docId = nameParts[nameParts.length - 1] || "";
  return out;
}

function sanitizeUrl(url) {
  const s = String(url || "").trim().slice(0, 500);
  return /^https?:\/\//i.test(s) ? s : "";
}

function sanitizeMediaType(t) {
  return String(t || "").toUpperCase() === "SERIES" ? "SERIES" : "FILM";
}

function encodeFields(obj) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    fields[k] = toFsVal(v);
  }
  return fields;
}

function isValidFsDocId(id, maxLen) {
  return Boolean(
    id &&
    id.length >= 1 &&
    id.length <= maxLen &&
    !id.includes("/") &&
    id !== "." &&
    id !== ".."
  );
}

function buildProfileFields(uid, profile) {
  const createdAtMs = Math.max(1, Math.floor(Number(profile.createdAtMs) || 1));
  const updatedAtMs = Math.max(0, Math.floor(Number(profile.updatedAtMs) || 0));
  return encodeFields({
    uid: String(uid).slice(0, 128),
    email: String(profile.email || "").trim().slice(0, 254),
    displayName: String(profile.displayName || "").trim().slice(0, 80),
    createdAtMs,
    updatedAtMs
  });
}

function buildMovieFields(rec) {
  const kpId = String(rec.kpId || "").trim().slice(0, 32);
  const genres = (Array.isArray(rec.genres) ? rec.genres : [])
    .map((g) => String(g || "").trim().slice(0, 40))
    .filter(Boolean)
    .slice(0, 10);
  const ratingKp = Math.max(0, Math.min(10, Number(rec.ratingKp) || 0));
  const userRating = Number.isInteger(Number(rec.userRating))
    ? Math.max(0, Math.min(10, Math.floor(Number(rec.userRating))))
    : 0;
  const fields = encodeFields({
    kpId,
    title: String(rec.title || `Фильм #${kpId}`).trim().slice(0, 200) || `Фильм #${kpId}`,
    originalTitle: String(rec.originalTitle || "").trim().slice(0, 200),
    year: Math.max(0, Math.min(2100, Math.floor(Number(rec.year) || 0))),
    mediaType: sanitizeMediaType(rec.mediaType),
    genres,
    posterUrl: sanitizeUrl(rec.posterUrl),
    isFavorite: Boolean(rec.isFavorite),
    isLiked: Boolean(rec.isLiked),
    isWatched: Boolean(rec.isWatched),
    watchedAtLabel: String(rec.watchedAtLabel || "").trim().slice(0, 64),
    userRating,
    lastPlayedAtMs: Math.max(0, Math.floor(Number(rec.lastPlayedAtMs) || 0)),
    updatedAtMs: Math.max(1, Math.floor(Number(rec.updatedAtMs) || 1)),
    isDeleted: Boolean(rec.isDeleted)
  });
  // Always encode ratingKp as Firestore doubleValue so Android getDouble() never crashes on integers (C14)
  fields.ratingKp = { doubleValue: Number.isFinite(ratingKp) ? ratingKp : 0.0 };
  return fields;
}

function buildWishlistFields(item) {
  const itemId = String(item.itemId || item.id || "").trim().slice(0, 64);
  const matchedRatingKp = Math.max(0, Math.min(10, Number(item.matchedRatingKp) || 0));
  const fields = encodeFields({
    itemId,
    rawTitle: String(item.rawTitle || "Фильм").trim().slice(0, 200) || "Фильм",
    isCompleted: Boolean(item.isCompleted),
    matchedKpId: String(item.matchedKpId || "").trim().slice(0, 32),
    matchedTitle: String(item.matchedTitle || "").trim().slice(0, 200),
    matchedYear: Math.max(0, Math.min(2100, Math.floor(Number(item.matchedYear) || 0))),
    matchedMediaType: sanitizeMediaType(item.matchedMediaType),
    matchedPosterUrl: sanitizeUrl(item.matchedPosterUrl),
    updatedAtMs: Math.max(1, Math.floor(Number(item.updatedAtMs) || 1)),
    isDeleted: Boolean(item.isDeleted)
  });
  fields.matchedRatingKp = { doubleValue: Number.isFinite(matchedRatingKp) ? matchedRatingKp : 0.0 };
  return fields;
}

function buildProgressFields(p) {
  const kpId = String(p.kpId || "").trim().slice(0, 32);
  return encodeFields({
    kpId,
    positionSeconds: Math.max(0, Math.min(86400, Math.floor(Number(p.positionSeconds) || 0))),
    durationSeconds: Math.max(0, Math.min(86400, Math.floor(Number(p.durationSeconds) || 0))),
    updatedAtMs: Math.max(1, Math.floor(Number(p.updatedAtMs) || 1)),
    isDeleted: Boolean(p.isDeleted)
  });
}

async function fetchFirestoreCollection(idToken, collectionPath) {
  const docs = [];
  let pageToken = "";
  const headers = { Authorization: `Bearer ${idToken}` };
  for (let page = 0; page < 50; page++) {
    const qs = pageToken ? `?pageSize=200&pageToken=${encodeURIComponent(pageToken)}` : "?pageSize=200";
    const resp = await fetch(`${FIRESTORE_DOC_ROOT}/${collectionPath}${qs}`, {
      headers,
      signal: AbortSignal.timeout(12000)
    });
    if (resp.status === 404) return [];
    const text = await resp.text();
    const json = text ? JSON.parse(text) : {};
    if (!resp.ok) {
      throw new Error(mapFirebaseError(json?.error?.message || `HTTP ${resp.status}`));
    }
    for (const d of json.documents || []) {
      const decoded = decodeDocument(d);
      if (decoded) docs.push(decoded);
    }
    pageToken = json.nextPageToken || "";
    if (!pageToken) break;
  }
  return docs;
}

export async function firestorePullSnapshot({ idToken, uid }) {
  const cleanUid = String(uid || "").trim();
  if (!cleanUid || !idToken) throw new Error("Требуется авторизация.");

  const headers = { Authorization: `Bearer ${idToken}` };
  let profile = null;
  const profResp = await fetch(`${FIRESTORE_DOC_ROOT}/users/${encodeURIComponent(cleanUid)}`, {
    headers,
    signal: AbortSignal.timeout(12000)
  });
  if (profResp.ok) {
    const profJson = await profResp.json();
    const decoded = decodeDocument(profJson);
    if (decoded) {
      profile = {
        uid: decoded.uid || cleanUid,
        email: decoded.email || "",
        displayName: decoded.displayName || "",
        createdAtMs: Number(decoded.createdAtMs) > 0 ? Number(decoded.createdAtMs) : 1,
        updatedAtMs: Number(decoded.updatedAtMs) >= 0 ? Number(decoded.updatedAtMs) : 0
      };
    }
  } else if (profResp.status !== 404) {
    const errText = await profResp.text();
    let errMsg = `HTTP ${profResp.status}`;
    try {
      errMsg = JSON.parse(errText)?.error?.message || errMsg;
    } catch {}
    throw new Error(mapFirebaseError(errMsg));
  }

  const [rawMovies, rawWishlist, rawProgress] = await Promise.all([
    fetchFirestoreCollection(idToken, `users/${encodeURIComponent(cleanUid)}/library`),
    fetchFirestoreCollection(idToken, `users/${encodeURIComponent(cleanUid)}/wishlist`),
    fetchFirestoreCollection(idToken, `users/${encodeURIComponent(cleanUid)}/progress`)
  ]);

  const movies = rawMovies.map((d) => ({
    kpId: String(d.kpId || d._docId),
    title: String(d.title || ""),
    originalTitle: String(d.originalTitle || ""),
    year: Number(d.year) || 0,
    ratingKp: Number(d.ratingKp) || 0,
    mediaType: sanitizeMediaType(d.mediaType),
    genres: Array.isArray(d.genres) ? d.genres.map(String) : [],
    posterUrl: String(d.posterUrl || ""),
    isFavorite: Boolean(d.isFavorite),
    isLiked: Boolean(d.isLiked),
    isWatched: Boolean(d.isWatched),
    watchedAtLabel: String(d.watchedAtLabel || ""),
    userRating: Number(d.userRating) >= 1 && Number(d.userRating) <= 10 ? Number(d.userRating) : null,
    lastPlayedAtMs: Number(d.lastPlayedAtMs) || 0,
    updatedAtMs: Number(d.updatedAtMs) || 1,
    isDeleted: Boolean(d.isDeleted)
  }));

  const wishlist = rawWishlist.map((d) => ({
    itemId: String(d.itemId || d._docId),
    rawTitle: String(d.rawTitle || ""),
    isCompleted: Boolean(d.isCompleted),
    matchedKpId: String(d.matchedKpId || ""),
    matchedTitle: String(d.matchedTitle || ""),
    matchedYear: Number(d.matchedYear) || 0,
    matchedRatingKp: Number(d.matchedRatingKp) || 0,
    matchedMediaType: sanitizeMediaType(d.matchedMediaType),
    matchedPosterUrl: String(d.matchedPosterUrl || ""),
    updatedAtMs: Number(d.updatedAtMs) || 1,
    isDeleted: Boolean(d.isDeleted)
  }));

  const progress = rawProgress.map((d) => ({
    kpId: String(d.kpId || d._docId),
    positionSeconds: Number(d.positionSeconds) || 0,
    durationSeconds: Number(d.durationSeconds) || 0,
    updatedAtMs: Number(d.updatedAtMs) || 1,
    isDeleted: Boolean(d.isDeleted)
  }));

  return { profile, movies, wishlist, progress };
}

export async function firestorePushChanges({ idToken, uid, profile, movies = [], wishlist = [], progress = [] }) {
  const cleanUid = String(uid || "").trim();
  if (!cleanUid || !idToken || !isValidFsDocId(cleanUid, 128)) throw new Error("Требуется авторизация.");

  const encUid = encodeURIComponent(cleanUid);
  const writes = [];
  if (profile && profile.email) {
    const fields = buildProfileFields(cleanUid, profile);
    writes.push({
      update: {
        name: `${FIRESTORE_DOC_PREFIX}/users/${encUid}`,
        fields
      },
      updateMask: { fieldPaths: Object.keys(fields) }
    });
  }
  for (const m of movies) {
    const kpId = String(m.kpId || "").trim().slice(0, 32);
    if (!isValidFsDocId(kpId, 32)) continue;
    const fields = buildMovieFields({ ...m, kpId });
    writes.push({
      update: {
        name: `${FIRESTORE_DOC_PREFIX}/users/${encUid}/library/${encodeURIComponent(kpId)}`,
        fields
      },
      updateMask: { fieldPaths: Object.keys(fields) }
    });
  }
  for (const w of wishlist) {
    const itemId = String(w.itemId || w.id || "").trim().slice(0, 64);
    if (!isValidFsDocId(itemId, 64)) continue;
    const fields = buildWishlistFields({ ...w, itemId });
    writes.push({
      update: {
        name: `${FIRESTORE_DOC_PREFIX}/users/${encUid}/wishlist/${encodeURIComponent(itemId)}`,
        fields
      },
      updateMask: { fieldPaths: Object.keys(fields) }
    });
  }
  for (const p of progress) {
    const kpId = String(p.kpId || "").trim().slice(0, 32);
    if (!isValidFsDocId(kpId, 32)) continue;
    const fields = buildProgressFields({ ...p, kpId });
    writes.push({
      update: {
        name: `${FIRESTORE_DOC_PREFIX}/users/${encUid}/progress/${encodeURIComponent(kpId)}`,
        fields
      },
      updateMask: { fieldPaths: Object.keys(fields) }
    });
  }

  if (!writes.length) return { committed: 0 };

  // Batch commits in chunks of 400 (Firestore limit is 500 writes/batch)
  for (let i = 0; i < writes.length; i += 400) {
    const chunk = writes.slice(i, i + 400);
    await postJson(
      FIRESTORE_COMMIT_URL,
      { writes: chunk },
      { Authorization: `Bearer ${idToken}` }
    );
  }
  return { committed: writes.length };
}
