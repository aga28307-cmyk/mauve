// ===============================================================
// Mauve Desktop In-App Updater (Zero external dependencies)
// Supports Firebase Firestore (app_config/updates), GitHub Releases,
// and Custom JSON manifest (update.json) + streaming EXE downloader
// ===============================================================

import fs from "node:fs";
import path from "node:path";
import os from "node:os";
import { spawn } from "node:child_process";

const FIREBASE_PROJECT_ID = "mauve-2facb";
const DEFAULT_GITHUB_REPO = "aga28307-cmyk/mauve";
const DATA_DIR = path.join(
  process.env.LOCALAPPDATA || path.join(os.homedir(), ".mauve"),
  "Mauve"
);
const CONFIG_FILE = path.join(DATA_DIR, "update-config.json");
const UPDATES_DIR = path.join(DATA_DIR, "updates");

function ensureDir(dir) {
  try {
    fs.mkdirSync(dir, { recursive: true });
  } catch {
    // ignore
  }
}

export function normalizeVersion(raw) {
  return String(raw || "")
    .trim()
    .replace(/^[vV]/, "")
    .split("+")[0]
    .split("-")[0]
    .trim();
}

export function compareSemver(remote, current) {
  const rParts = normalizeVersion(remote).split(".").map((s) => parseInt(s, 10) || 0);
  const cParts = normalizeVersion(current).split(".").map((s) => parseInt(s, 10) || 0);
  const len = Math.max(rParts.length, cParts.length);
  for (let i = 0; i < len; i++) {
    const r = rParts[i] || 0;
    const c = cParts[i] || 0;
    if (r !== c) return r > c ? 1 : -1;
  }
  return 0;
}

export function normalizeGithubRepo(raw) {
  const cleaned = String(raw || "")
    .trim()
    .replace(/^https?:\/\/github\.com\//i, "")
    .replace(/^github\.com\//i, "")
    .replace(/\.git$/i, "")
    .replace(/^\/+|\/+$/g, "");
  const parts = cleaned.split("/").filter(Boolean);
  return parts.length >= 2 ? `${parts[0]}/${parts[1]}` : "";
}

function defaultConfig() {
  return {
    sourceType: "AUTO", // AUTO | GITHUB | FIREBASE | CUSTOM_JSON
    githubRepo: DEFAULT_GITHUB_REPO,
    customManifestUrl: "",
    autoCheckOnLaunch: true,
    autoDownload: true,
    dismissedVersion: ""
  };
}

export function loadUpdateConfig() {
  try {
    const raw = JSON.parse(fs.readFileSync(CONFIG_FILE, "utf8"));
    const merged = { ...defaultConfig(), ...(raw || {}) };
    if (!merged.githubRepo) merged.githubRepo = DEFAULT_GITHUB_REPO;
    return merged;
  } catch {
    return defaultConfig();
  }
}

export function saveUpdateConfig(patch) {
  ensureDir(DATA_DIR);
  const current = loadUpdateConfig();
  const next = {
    ...current,
    ...(patch || {}),
    githubRepo:
      patch && patch.githubRepo !== undefined
        ? normalizeGithubRepo(patch.githubRepo) || String(patch.githubRepo || "").trim()
        : current.githubRepo,
    customManifestUrl:
      patch && patch.customManifestUrl !== undefined
        ? String(patch.customManifestUrl || "").trim()
        : current.customManifestUrl
  };
  fs.writeFileSync(CONFIG_FILE, JSON.stringify(next, null, 2), "utf8");
  return next;
}

function decodeFsValue(val) {
  if (!val || typeof val !== "object") return null;
  if ("stringValue" in val) return val.stringValue;
  if ("integerValue" in val) return Number(val.integerValue);
  if ("doubleValue" in val) return Number(val.doubleValue);
  if ("booleanValue" in val) return Boolean(val.booleanValue);
  if ("mapValue" in val) {
    const out = {};
    const fields = val.mapValue?.fields || {};
    for (const [k, v] of Object.entries(fields)) {
      out[k] = decodeFsValue(v);
    }
    return out;
  }
  return null;
}

function isDirectWindowsInstaller(url) {
  const lower = String(url || "").toLowerCase();
  return lower.includes(".exe") || lower.includes(".msi") || lower.includes("/releases/download/");
}

function parseFirestoreDoc(doc) {
  const fields = doc?.fields;
  if (!fields || typeof fields !== "object") return null;
  const plain = {};
  for (const [k, v] of Object.entries(fields)) {
    plain[k] = decodeFsValue(v);
  }
  const win = plain.windows && typeof plain.windows === "object" ? plain.windows : plain;
  const versionName = normalizeVersion(
    win.versionName || win.version || plain.windowsVersionName || plain.versionName || ""
  );
  if (!versionName) return null;
  const downloadUrl = String(
    win.downloadUrl || win.exeUrl || plain.windowsDownloadUrl || ""
  ).trim();
  return {
    versionName,
    downloadUrl,
    isDirectInstaller: isDirectWindowsInstaller(downloadUrl),
    releaseNotes: String(win.releaseNotes || plain.releaseNotes || "").trim(),
    publishedAt: String(win.publishedAt || plain.publishedAt || "").trim().slice(0, 10),
    isMandatory: Boolean(win.mandatory ?? plain.mandatory ?? false),
    fileSizeBytes: Number(win.fileSizeBytes || 0) || 0,
    sourceLabel: "Firebase"
  };
}

function parseGithubRelease(json, repo) {
  const versionName = normalizeVersion(json?.tag_name || json?.name || "");
  if (!versionName) return null;
  const assets = Array.isArray(json?.assets) ? json.assets : [];
  const exeAsset = assets.find(
    (a) => typeof a?.name === "string" && /\.(exe|msi)$/i.test(a.name) && a.browser_download_url
  );
  const downloadUrl = String(exeAsset?.browser_download_url || json?.html_url || "").trim();
  const notes = String(json?.body || "").trim();
  return {
    versionName,
    downloadUrl,
    isDirectInstaller: isDirectWindowsInstaller(downloadUrl),
    releaseNotes: notes,
    publishedAt: String(json?.published_at || "").slice(0, 10),
    isMandatory: /\[mandatory\]/i.test(notes),
    fileSizeBytes: Number(exeAsset?.size || 0) || 0,
    sourceLabel: `GitHub (${repo})`
  };
}

function parseCustomManifest(json) {
  const win = json?.windows && typeof json.windows === "object" ? json.windows : json;
  const versionName = normalizeVersion(
    win?.versionName || win?.version || json?.versionName || json?.version || ""
  );
  if (!versionName) return null;
  const downloadUrl = String(win?.downloadUrl || win?.exeUrl || win?.url || "").trim();
  return {
    versionName,
    downloadUrl,
    isDirectInstaller: isDirectWindowsInstaller(downloadUrl),
    releaseNotes: String(win?.releaseNotes || json?.releaseNotes || "").trim(),
    publishedAt: String(win?.publishedAt || json?.publishedAt || "").trim().slice(0, 10),
    isMandatory: Boolean(win?.mandatory ?? win?.isMandatory ?? json?.mandatory ?? false),
    fileSizeBytes: Number(win?.fileSizeBytes || 0) || 0,
    sourceLabel: "update.json"
  };
}

async function fetchFirebase() {
  const url = `https://firestore.googleapis.com/v1/projects/${FIREBASE_PROJECT_ID}/databases/(default)/documents/app_config/updates`;
  try {
    const resp = await fetch(url, {
      headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(10000)
    });
    if (resp.status === 404 || resp.status === 403) return { kind: "NOT_PRESENT" };
    if (!resp.ok) return { kind: "ERROR", message: `Firebase вернул HTTP ${resp.status}` };
    const doc = await resp.json();
    const release = parseFirestoreDoc(doc);
    return release ? { kind: "FOUND", release } : { kind: "NOT_PRESENT" };
  } catch (err) {
    return { kind: "ERROR", message: `Нет связи с Firebase: ${err.message}` };
  }
}

async function fetchGithub(repo) {
  const url = `https://api.github.com/repos/${repo}/releases/latest`;
  try {
    const resp = await fetch(url, {
      headers: {
        Accept: "application/vnd.github+json",
        "User-Agent": "MauveDesktop-Updater"
      },
      signal: AbortSignal.timeout(10000)
    });
    if (resp.status === 404) return { kind: "NOT_PRESENT" };
    if (resp.status === 403) return { kind: "ERROR", message: "Лимит запросов GitHub API, попробуйте позже" };
    if (!resp.ok) return { kind: "ERROR", message: `GitHub вернул HTTP ${resp.status}` };
    const json = await resp.json();
    const release = parseGithubRelease(json, repo);
    return release ? { kind: "FOUND", release } : { kind: "NOT_PRESENT" };
  } catch (err) {
    return { kind: "ERROR", message: `Ошибка GitHub: ${err.message}` };
  }
}

async function fetchCustomJson(url) {
  try {
    const resp = await fetch(url, {
      headers: { Accept: "application/json", "User-Agent": "MauveDesktop-Updater" },
      signal: AbortSignal.timeout(10000)
    });
    if (!resp.ok) return { kind: "ERROR", message: `Сервер обновлений вернул HTTP ${resp.status}` };
    const json = await resp.json();
    const release = parseCustomManifest(json);
    return release ? { kind: "FOUND", release } : { kind: "NOT_PRESENT" };
  } catch (err) {
    return { kind: "ERROR", message: `Ошибка манифеста: ${err.message}` };
  }
}

export function createDesktopUpdater(currentVersion) {
  let state = {
    currentVersion,
    status: "IDLE", // IDLE | CHECKING | UP_TO_DATE | AVAILABLE | DOWNLOADING | READY_TO_INSTALL | ERROR
    release: null,
    downloadProgress: 0,
    downloadedBytes: 0,
    totalBytes: 0,
    downloadedFilePath: "",
    errorMessage: "",
    statusHint: "",
    lastCheckedAtMs: 0
  };
  let activeAbort = null;

  function getSnapshot() {
    return {
      ...state,
      config: loadUpdateConfig()
    };
  }

  async function checkUpdates(silent = false) {
    if (state.status === "DOWNLOADING" || state.status === "CHECKING") {
      return getSnapshot();
    }
    const cfg = loadUpdateConfig();
    const repo = normalizeGithubRepo(cfg.githubRepo);
    const customUrl = String(cfg.customManifestUrl || "").trim();

    if (!silent) {
      state = { ...state, status: "CHECKING", errorMessage: "", statusHint: "" };
    }

    const candidates =
      cfg.sourceType === "FIREBASE"
        ? ["FIREBASE"]
        : cfg.sourceType === "GITHUB"
          ? ["GITHUB"]
          : cfg.sourceType === "CUSTOM_JSON"
            ? ["CUSTOM_JSON"]
            : [...(repo ? ["GITHUB"] : []), "FIREBASE", ...(customUrl ? ["CUSTOM_JSON"] : [])];

    let lastError = "";
    let anyConfigured = false;
    let lastUpToDateSource = "";

    const handleNewerRelease = (release) => {
      const safeVer = normalizeVersion(release.versionName).replace(/[^0-9A-Za-z._-]/g, "_") || "latest";
      const ext = release.downloadUrl.toLowerCase().includes(".msi") ? ".msi" : ".exe";
      const expectedFile = path.join(UPDATES_DIR, `Mauve-Setup-${safeVer}${ext}`);
      const alreadyDownloaded =
        fs.existsSync(expectedFile) &&
        fs.statSync(expectedFile).size >= Math.max(50_000, release.fileSizeBytes || 0);

      if (alreadyDownloaded) {
        state = {
          ...state,
          status: "READY_TO_INSTALL",
          release,
          downloadedBytes: fs.statSync(expectedFile).size,
          totalBytes: fs.statSync(expectedFile).size,
          downloadProgress: 1,
          downloadedFilePath: expectedFile,
          errorMessage: "",
          statusHint: "",
          lastCheckedAtMs: Date.now()
        };
        return getSnapshot();
      }

      state = {
        ...state,
        status: "AVAILABLE",
        release,
        errorMessage: "",
        statusHint: "",
        lastCheckedAtMs: Date.now()
      };

      // PC version: automatically start downloading new Windows installer in background
      if (cfg.autoDownload !== false && release.isDirectInstaller && release.downloadUrl) {
        try {
          return startDownload();
        } catch {
          return getSnapshot();
        }
      }
      return getSnapshot();
    };

    for (const src of candidates) {
      if (src === "FIREBASE") {
        const res = await fetchFirebase();
        if (res.kind === "FOUND") {
          anyConfigured = true;
          if (compareSemver(res.release.versionName, currentVersion) > 0) {
            return handleNewerRelease(res.release);
          }
          lastUpToDateSource = "Firebase";
        } else if (res.kind === "ERROR") {
          lastError = res.message;
        }
      } else if (src === "GITHUB") {
        if (!repo) {
          if (cfg.sourceType === "GITHUB") {
            state = {
              ...state,
              status: "IDLE",
              statusHint: "Укажите GitHub-репозиторий в формате owner/repo",
              lastCheckedAtMs: Date.now()
            };
            return getSnapshot();
          }
          continue;
        }
        anyConfigured = true;
        const res = await fetchGithub(repo);
        if (res.kind === "FOUND") {
          if (compareSemver(res.release.versionName, currentVersion) > 0) {
            return handleNewerRelease(res.release);
          }
          lastUpToDateSource = `GitHub (${repo})`;
        } else if (res.kind === "NOT_PRESENT") {
          lastUpToDateSource = `GitHub (${repo})`;
        } else if (res.kind === "ERROR") {
          lastError = res.message;
        }
      } else if (src === "CUSTOM_JSON") {
        if (!customUrl) {
          if (cfg.sourceType === "CUSTOM_JSON") {
            state = {
              ...state,
              status: "IDLE",
              statusHint: "Укажите прямую HTTPS-ссылку на update.json",
              lastCheckedAtMs: Date.now()
            };
            return getSnapshot();
          }
          continue;
        }
        anyConfigured = true;
        const res = await fetchCustomJson(customUrl);
        if (res.kind === "FOUND") {
          if (compareSemver(res.release.versionName, currentVersion) > 0) {
            return handleNewerRelease(res.release);
          }
          lastUpToDateSource = "update.json";
        } else if (res.kind === "ERROR") {
          lastError = res.message;
        }
      }
    }

    if (lastUpToDateSource) {
      state = {
        ...state,
        status: "UP_TO_DATE",
        release: null,
        errorMessage: "",
        statusHint: `Источник: ${lastUpToDateSource}`,
        lastCheckedAtMs: Date.now()
      };
    } else if (!anyConfigured && !lastError) {
      if (!silent) {
        state = {
          ...state,
          status: "IDLE",
          release: null,
          errorMessage: "",
          statusHint:
            "Источник обновлений ещё не настроен: создайте документ app_config/updates в Firebase или укажите GitHub-репозиторий.",
          lastCheckedAtMs: Date.now()
        };
      }
    } else if (!silent) {
      state = {
        ...state,
        status: "ERROR",
        errorMessage: lastError || "Не удалось проверить обновления",
        lastCheckedAtMs: Date.now()
      };
    }
    return getSnapshot();
  }

  function startDownload() {
    const release = state.release;
    if (!release || !release.downloadUrl) {
      throw new Error("Нет доступной ссылки для скачивания");
    }
    if (state.status === "DOWNLOADING") return getSnapshot();

    ensureDir(UPDATES_DIR);
    try {
      for (const f of fs.readdirSync(UPDATES_DIR)) {
        if (f.endsWith(".exe") || f.endsWith(".msi") || f.endsWith(".tmp")) {
          fs.unlinkSync(path.join(UPDATES_DIR, f));
        }
      }
    } catch {
      // ignore cleanup errors
    }

    const safeVer = normalizeVersion(release.versionName).replace(/[^0-9A-Za-z._-]/g, "_") || "latest";
    const ext = release.downloadUrl.toLowerCase().includes(".msi") ? ".msi" : ".exe";
    const tmpFile = path.join(UPDATES_DIR, `Mauve-Setup-${safeVer}${ext}.tmp`);
    const finalFile = path.join(UPDATES_DIR, `Mauve-Setup-${safeVer}${ext}`);

    const controller = new AbortController();
    activeAbort = controller;

    state = {
      ...state,
      status: "DOWNLOADING",
      downloadProgress: 0,
      downloadedBytes: 0,
      totalBytes: release.fileSizeBytes || 0,
      downloadedFilePath: "",
      errorMessage: ""
    };

    (async () => {
      try {
        const resp = await fetch(release.downloadUrl, {
          headers: { "User-Agent": `MauveDesktop/${currentVersion}` },
          signal: controller.signal
        });
        if (!resp.ok || !resp.body) {
          throw new Error(`Ошибка загрузки установщика (HTTP ${resp.status})`);
        }
        const ct = String(resp.headers.get("content-type") || "").toLowerCase();
        if (ct.includes("text/html")) {
          throw new Error("Ссылка ведёт на HTML-страницу, а не на EXE-установщик");
        }
        const total = Number(resp.headers.get("content-length")) || release.fileSizeBytes || 0;
        state = { ...state, totalBytes: total };

        const out = fs.createWriteStream(tmpFile);
        let downloaded = 0;
        const reader = resp.body.getReader();
        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          downloaded += value.byteLength;
          out.write(Buffer.from(value));
          state = {
            ...state,
            downloadedBytes: downloaded,
            totalBytes: total,
            downloadProgress: total > 0 ? Math.min(1, downloaded / total) : 0
          };
        }
        await new Promise((resolve, reject) => {
          out.end((err) => (err ? reject(err) : resolve()));
        });

        if (downloaded < 50_000) {
          try { fs.unlinkSync(tmpFile); } catch { /* ignore */ }
          throw new Error("Скачанный установщик повреждён или слишком мал");
        }
        if (fs.existsSync(finalFile)) fs.unlinkSync(finalFile);
        fs.renameSync(tmpFile, finalFile);

        state = {
          ...state,
          status: "READY_TO_INSTALL",
          downloadedBytes: downloaded,
          totalBytes: Math.max(total, downloaded),
          downloadProgress: 1,
          downloadedFilePath: finalFile,
          errorMessage: ""
        };
      } catch (err) {
        try { if (fs.existsSync(tmpFile)) fs.unlinkSync(tmpFile); } catch { /* ignore */ }
        if (controller.signal.aborted) {
          state = {
            ...state,
            status: state.release ? "AVAILABLE" : "IDLE",
            downloadProgress: 0,
            downloadedBytes: 0,
            errorMessage: ""
          };
        } else {
          state = {
            ...state,
            status: "ERROR",
            errorMessage: err?.message || "Не удалось скачать установщик"
          };
        }
      } finally {
        if (activeAbort === controller) activeAbort = null;
      }
    })();

    return getSnapshot();
  }

  function cancelDownload() {
    if (activeAbort) {
      activeAbort.abort();
      activeAbort = null;
    }
    state = {
      ...state,
      status: state.release ? "AVAILABLE" : "IDLE",
      downloadProgress: 0,
      downloadedBytes: 0
    };
    return getSnapshot();
  }

  function launchInstaller() {
    const filePath = state.downloadedFilePath;
    if (filePath && fs.existsSync(filePath)) {
      ensureDir(UPDATES_DIR);
      const hostPid = Number(process.env.MAUVE_HOST_PID || 0);
      const helperScript = path.join(UPDATES_DIR, "apply-update.cmd");
      const safeInstaller = filePath.replace(/"/g, "");
      const killLines = hostPid > 0
        ? `taskkill /PID ${hostPid} /T /F >nul 2>&1\r\ntaskkill /IM Mauve.exe /T /F >nul 2>&1`
        : `taskkill /IM Mauve.exe /T /F >nul 2>&1`;

      // Detached update helper: waits for HTTP response to flush, cleanly closes Mauve.exe,
      // runs the installer silently with auto-relaunch, then cleans itself up.
      const bat = [
        "@echo off",
        "chcp 65001 >nul 2>&1",
        "ping 127.0.0.1 -n 2 >nul",
        killLines,
        "ping 127.0.0.1 -n 2 >nul",
        `start "" "${safeInstaller}" /SILENT /CLOSEAPPLICATIONS /FORCECLOSEAPPLICATIONS /NORESTART`,
        "del \"%~f0\" >nul 2>&1"
      ].join("\r\n");

      fs.writeFileSync(helperScript, bat, "utf8");

      // Spawn helper via cmd.exe detached (breaks away from MauveHost Job Object via SilentBreakawayOk)
      spawn("cmd.exe", ["/c", "start", "", "/min", "cmd.exe", "/c", helperScript], {
        detached: true,
        stdio: "ignore",
        windowsHide: true
      }).unref();

      return { launched: true, mode: "installer", closing: true, filePath };
    }
    const url = state.release?.downloadUrl;
    if (url && /^https?:\/\//i.test(url)) {
      spawn("cmd", ["/c", "start", "", url], { detached: true, stdio: "ignore" }).unref();
      return { launched: true, mode: "browser", url };
    }
    throw new Error("Файл обновления не найден");
  }

  function openExternalUrl(url) {
    if (!url || !/^https?:\/\//i.test(url)) {
      throw new Error("Некорректная ссылка");
    }
    spawn("cmd", ["/c", "start", "", url], { detached: true, stdio: "ignore" }).unref();
    return { ok: true };
  }

  return {
    getSnapshot,
    checkUpdates,
    startDownload,
    cancelDownload,
    launchInstaller,
    openExternalUrl,
    saveConfig: saveUpdateConfig
  };
}
