import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import os from "node:os";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_DIR = path.resolve(__dirname, "repo");
const PORT = Number(process.env.PORT || 4179);

const MIME_TYPES = {
  ".deb": "application/octet-stream",
  ".bz2": "application/x-bzip2",
  ".gz": "application/gzip",
  ".png": "image/png",
  ".txt": "text/plain; charset=utf-8"
};

function getContentType(filePath) {
  const base = path.basename(filePath);
  if (base === "Packages" || base === "Release") {
    return "text/plain; charset=utf-8";
  }
  const ext = path.extname(filePath).toLowerCase();
  return MIME_TYPES[ext] || "application/octet-stream";
}

const server = http.createServer((req, res) => {
  try {
    if (req.method !== "GET" && req.method !== "HEAD") {
      res.writeHead(405, { "Content-Type": "text/plain; charset=utf-8" });
      return res.end("Method Not Allowed");
    }

    const reqUrl = new URL(req.url || "/", `http://127.0.0.1:${PORT}`);
    let relPath = reqUrl.pathname.replace(/^\/+/, "");
    try {
      relPath = decodeURIComponent(relPath);
    } catch {
      res.writeHead(400);
      return res.end("Bad Request");
    }

    if (!relPath) {
      const files = fs.existsSync(REPO_DIR) ? fs.readdirSync(REPO_DIR) : [];
      res.writeHead(200, { "Content-Type": "text/plain; charset=utf-8" });
      return res.end(
        "Mauve Local Cydia Repo\nAdd this URL in Cydia -> Sources -> Edit -> Add.\n\nFiles:\n" +
          files.join("\n") +
          "\n"
      );
    }

    const filePath = path.resolve(REPO_DIR, relPath);
    if (filePath !== REPO_DIR && !filePath.startsWith(REPO_DIR + path.sep)) {
      res.writeHead(403);
      return res.end("Forbidden");
    }

    if (!fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
      res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
      return res.end("Not Found");
    }

    const stat = fs.statSync(filePath);
    const headers = {
      "Content-Type": getContentType(filePath),
      "Content-Length": String(stat.size),
      "Cache-Control": "no-cache"
    };

    res.writeHead(200, headers);
    if (req.method === "HEAD") {
      return res.end();
    }

    const stream = fs.createReadStream(filePath);
    stream.on("error", () => {
      if (!res.headersSent) {
        res.writeHead(500);
        res.end("Read error");
      } else {
        res.destroy();
      }
    });
    stream.pipe(res);
  } catch (err) {
    console.error("[repo-server error]", err);
    if (!res.headersSent) {
      res.writeHead(500, { "Content-Type": "text/plain; charset=utf-8" });
      res.end("Internal Server Error");
    }
  }
});

function getLanIps() {
  const nets = os.networkInterfaces();
  const ips = [];
  for (const name of Object.keys(nets)) {
    for (const iface of nets[name] || []) {
      if (iface && iface.family === "IPv4" && !iface.internal) {
        ips.push({ name, address: iface.address });
      }
    }
  }
  return ips;
}

server.listen(PORT, "0.0.0.0", () => {
  console.log("");
  console.log("================================================");
  console.log("  Mauve Local Cydia Repository (iPad iOS 9)");
  console.log("================================================");
  if (!fs.existsSync(path.join(REPO_DIR, "Packages"))) {
    console.log("  ВНИМАНИЕ: папка repo/ ещё пуста! Сначала выполните сборку (build.sh).");
  }
  console.log(`  Локально:   http://127.0.0.1:${PORT}/`);
  const lans = getLanIps();
  if (lans.length > 0) {
    console.log("  Добавьте этот источник в Cydia на iPad:");
    for (const item of lans) {
      console.log(`    -> http://${item.address}:${PORT}/   (${item.name})`);
    }
  } else {
    console.log("  Сетевые интерфейсы не найдены. Подключите ПК к Wi-Fi.");
  }
  console.log("================================================");
  console.log("  После установки пакета в Cydia это окно можно закрыть.");
  console.log("");
});
