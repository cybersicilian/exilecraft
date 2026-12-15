// bun bench/syntax.ts [--write]
// Times parsing of the sample quest in each candidate surface, and checks all of them lower to the same IR.
// --write regenerates samples/heirlooms.sexp and the two JSON spellings from samples/heirlooms.skald.
// Token counts come from bench/tokens.py (a local tokenizer); docs/quest-script.md has the table.
import { readLines } from "../src/core/lex.ts";
import { lower } from "../src/core/lower.ts";
import { parseLines } from "../src/core/parse.ts";
import type { SourceFile } from "../src/core/syntax.ts";
import { realm } from "../src/vocab/realm.ts";
import { readSexpr, toJson, toSexpr } from "./forms.ts";

const dir = new URL("../samples/", import.meta.url);
const rewards = new Set(realm.rewards.map((r) => r.word));
const text = await Bun.file(new URL("heirlooms.skald", dir)).text();
const ast = parseLines(readLines(text), rewards);

if (process.argv.includes("--write")) {
  await Bun.write(new URL("heirlooms.sexp", dir), `${toSexpr(readLines(text))}\n`);
  await Bun.write(new URL("heirlooms.min.json", dir), `${toJson(ast)}\n`);
  await Bun.write(new URL("heirlooms.json", dir), `${toJson(ast, 2)}\n`);
}

const sexpr = await Bun.file(new URL("heirlooms.sexp", dir)).text();
const jsonMin = await Bun.file(new URL("heirlooms.min.json", dir)).text();
const jsonPretty = await Bun.file(new URL("heirlooms.json", dir)).text();

type Form = { name: string; source: string; parse: (s: string) => SourceFile };
const forms: Form[] = [
  { name: "indented keywords (.skald)", source: text, parse: (s) => parseLines(readLines(s), rewards) },
  { name: "S-expressions", source: sexpr, parse: (s) => parseLines(readSexpr(s), rewards) },
  { name: "JSON, minified", source: jsonMin, parse: (s) => JSON.parse(s) as SourceFile },
  { name: "JSON, indented", source: jsonPretty, parse: (s) => JSON.parse(s) as SourceFile },
];

const expected = lower(ast).hash;
const RUNS = 20_000;
console.log(`| Form | Bytes | Parse, µs (median of ${RUNS / 1000}k) | Same IR |`);
console.log("| --- | ---: | ---: | --- |");
for (const f of forms) {
  const same = lower(f.parse(f.source)).hash === expected;
  for (let i = 0; i < 2000; i++) f.parse(f.source);
  const times: number[] = [];
  for (let i = 0; i < RUNS; i++) {
    const t0 = Bun.nanoseconds();
    f.parse(f.source);
    times.push(Bun.nanoseconds() - t0);
  }
  times.sort((a, b) => a - b);
  const median = (times[RUNS >> 1] ?? 0) / 1000;
  console.log(`| ${f.name} | ${new TextEncoder().encode(f.source).length} | ${median.toFixed(1)} | ${same ? "yes" : "NO"} |`);
}
