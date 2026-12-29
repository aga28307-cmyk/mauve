import fs from "node:fs";
import path from "node:path";
import vm from "node:vm";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const srcPath = path.resolve(__dirname, "..", "..", "pc-mauve", "public", "app.js");
const outPath = path.resolve(__dirname, "..", "Resources", "catalog.json");

const src = fs.readFileSync(srcPath, "utf8");
const start = src.indexOf("const CURATED = [");
if (start === -1) throw new Error("CURATED not found in pc-mauve/public/app.js");
const end = src.indexOf("];", start);
if (end === -1) throw new Error("CURATED end not found in pc-mauve/public/app.js");

const expr = src.slice(start, end + 2).replace(/^const CURATED\s*=/, "var CURATED =");
const curated = vm.runInNewContext(expr + "\n;CURATED;");
if (!Array.isArray(curated) || curated.length < 10) {
  throw new Error(`Expected >= 10 curated items, got ${curated?.length}`);
}

fs.mkdirSync(path.dirname(outPath), { recursive: true });
fs.writeFileSync(outPath, JSON.stringify(curated, null, 2) + "\n", "utf8");
console.log(`Wrote ${curated.length} items to ${outPath}`);
