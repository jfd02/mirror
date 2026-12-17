import { appendFileSync, readFileSync, readdirSync } from "node:fs";
import { join } from "node:path";

const [module, sources] = process.argv.slice(2);
const names = readdirSync(sources).filter(name => name.endsWith(".cpp")).sort()
    .flatMap(name => Array.from(readFileSync(join(sources, name), "utf8")
        .matchAll(/EMSCRIPTEN_KEEPALIVE\s+[^\n(]+?\b(at_\w+)\s*\(/g), match => match[1]));
if (new Set(names).size !== names.length || names.length === 0) throw new Error("Invalid Android text export list");
appendFileSync(module, "\n" + names.map(name =>
    `export const ${name} = (...args) => loadedWasm._.${name}(...args);`).join("\n") + "\n");
