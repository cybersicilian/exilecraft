#!/usr/bin/env bun
// skald check [--coverage] <file.skald>...        parse, lower and check; print diagnostics; exit 1 on an error
// skald build <file.skald> [-o out]               the same, then write the IR as JSON (stdout without -o)
// skald fmt [--check] <file.skald>...             rewrite each file in its canonical spelling (or say which are not)
// skald explain <file.skald> <world.json> [part]  why each `when` (or one part's) is yes, no or unknown in a world
// skald sim <file.skald> <fixture.json>           play a quest against a fixture world; print what happens
// skald patch apply|diff <base.skald> <patch.skald>... [--for kind=value]... [-o out]
// skald pack <file.skald>... -o <dir>             write each file's IR under <dir>/data/<namespace>/skald/
// skald gen [--check]                             the repository's generated Java, TypeScript, IR files and vectors
// skald keys [--check]                            which key rules can never apply at once (pack/tools/keybinds/disjoint.json)
import { compile, formatDiagnostics, hasErrors, resolveChecked } from "./core/compile.ts";
import { explain } from "./core/explain.ts";
import { format, hasComments } from "./core/fmt.ts";
import type { IrPackage, IrPatch } from "./core/ir.ts";
import { coverage } from "./core/laws.ts";
import { parseSource } from "./core/parse.ts";
import { diff, type Context, type PatchFile } from "./core/patch.ts";
import { fire, simulate, type Action, type Fired, type World } from "./core/sim.ts";
import { SkaldError } from "./core/lex.ts";
import { generate, VOCABULARIES } from "./project.ts";
import { TABLE, writeTable } from "./keys.ts";

const USAGE = `usage:
  skald check [--coverage] <file.skald>...
  skald build <file.skald> [-o <out.json>]
  skald fmt [--check] <file.skald>...
  skald explain <file.skald> <world.json> [part]
  skald sim <file.skald> <fixture.json>
  skald patch apply|diff <base.skald> <patch.skald>... [--for kind=value]... [-o <out.json>]
  skald pack <file.skald>... -o <dir>
  skald gen [--check]
  skald keys [--check]`;

const REWARDS = new Set(VOCABULARIES.flatMap((v) => v.rewards.map((r) => r.word)));

/** Compiles a file; prints its diagnostics; null when it has errors. */
async function load(path: string): Promise<IrPackage | IrPatch | null> {
  const result = compile(await Bun.file(path).text(), VOCABULARIES);
  if (result.diagnostics.length > 0) console.error(formatDiagnostics(path, result.diagnostics));
  return hasErrors(result) ? null : result.ir;
}

async function loadPackage(path: string): Promise<IrPackage | null> {
  const ir = await load(path);
  if (ir !== null && ir.$ !== "package") console.error(`${path}: a patch, where a package is needed`);
  return ir?.$ === "package" ? ir : null;
}

/** Takes `-o <value>` and every `--for k=v` out of the arguments. */
function options(args: string[]): { rest: string[]; out: string | undefined; context: Record<string, string>; flags: Set<string> } {
  const rest: string[] = [];
  const context: Record<string, string> = {};
  const flags = new Set<string>();
  let out: string | undefined;
  for (let i = 0; i < args.length; i++) {
    const a = args[i] ?? "";
    if (a === "-o") out = args[++i];
    else if (a === "--for") {
      const [k, v] = (args[++i] ?? "").split("=");
      if (k !== undefined && v !== undefined) context[k] = v;
    } else if (a.startsWith("--")) flags.add(a);
    else rest.push(a);
  }
  return { rest, out, context, flags };
}

async function emit(text: string, out: string | undefined): Promise<void> {
  if (out === undefined) process.stdout.write(text);
  else await Bun.write(out, text);
}

async function main(argv: string[]): Promise<number> {
  const [command, ...args] = argv;
  const { rest, out, context, flags } = options(args);
  if (command === "check" && rest.length > 0) {
    const packages: IrPackage[] = [];
    let failed = false;
    for (const path of rest) {
      const ir = await load(path);
      failed ||= ir === null;
      if (ir?.$ === "package") packages.push(ir);
    }
    if (flags.has("--coverage")) console.log(coverage(packages, VOCABULARIES));
    return failed ? 1 : 0;
  }
  if (command === "build" && rest.length === 1) {
    const ir = await load(rest[0] ?? "");
    if (ir === null) return 1;
    await emit(`${JSON.stringify(ir, null, 2)}\n`, out);
    return 0;
  }
  if (command === "fmt" && rest.length > 0) {
    let unformatted = false;
    for (const path of rest) {
      const source = await Bun.file(path).text();
      if (hasComments(source)) {
        console.error(`${path}: has comment lines, which fmt would drop; left as it is`);
        continue;
      }
      try {
        const text = format(parseSource(source, REWARDS));
        if (text === source) continue;
        unformatted = true;
        if (flags.has("--check")) console.error(`${path}: not in canonical form`);
        else await Bun.write(path, text);
      } catch (e) {
        if (!(e instanceof SkaldError)) throw e;
        console.error(`${path}:${e.line}: error: ${e.message.replace(/^line \d+: /, "")}`);
        return 1;
      }
    }
    return flags.has("--check") && unformatted ? 1 : 0;
  }
  if (command === "explain" && (rest.length === 2 || rest.length === 3)) {
    const ir = await loadPackage(rest[0] ?? "");
    if (ir === null) return 1;
    const world = (await Bun.file(rest[1] ?? "").json()) as World;
    console.log(explain(ir, rest[2] ?? null, world).join("\n"));
    return 0;
  }
  if (command === "sim" && rest.length === 2) {
    const ir = await loadPackage(rest[0] ?? "");
    if (ir === null) return 1;
    // A fixture: { quest, world, script } to play a quest, or { event, world, days } to fire triggers.
    const fixture = (await Bun.file(rest[1] ?? "").json()) as { quest?: string; event?: string[]; world?: World; script?: Action[]; days?: number[] };
    if (fixture.quest !== undefined) {
      const run = simulate(ir, fixture.quest, fixture.world ?? {}, fixture.script ?? []);
      console.log(run.log.join("\n"));
      console.log(`-- ${run.state}${run.road === null ? "" : ` by ${run.road}`}, day ${run.day}`);
      return 0;
    }
    if (fixture.event !== undefined) {
      const fired: Fired = new Map();
      for (const day of fixture.days ?? [0]) {
        console.log(`day ${day}`);
        for (const line of fire(ir, fixture.event, fixture.world ?? {}, day, fired)) console.log(`  ${line}`);
      }
      return 0;
    }
    console.error("a fixture names a `quest` to play or an `event` to fire");
    return 2;
  }
  if (command === "patch" && (rest[0] === "apply" || rest[0] === "diff") && rest.length >= 3) {
    const base = await loadPackage(rest[1] ?? "");
    if (base === null) return 1;
    const patches: PatchFile[] = [];
    for (const path of rest.slice(2)) {
      const ir = await load(path);
      if (ir === null) return 1;
      if (ir.$ !== "patch") {
        console.error(`${path}: a package, where a patch is needed`);
        return 1;
      }
      patches.push({ file: path, patch: ir });
    }
    const resolved = resolveChecked(base, patches, context as Context, VOCABULARIES);
    for (const p of resolved.problems) console.error(`${p.file}:${p.line}: error: ${p.message}`);
    if (resolved.ir === null) return 1;
    if (rest[0] === "diff") console.log(diff(base, resolved.ir).join("\n"));
    else await emit(`${JSON.stringify(resolved.ir, null, 2)}\n`, out);
    return 0;
  }
  if (command === "pack" && rest.length > 0 && out !== undefined) {
    for (const path of rest) {
      const ir = await load(path);
      if (ir === null) return 1;
      // A package `exile.heirlooms` is data/exile/skald/heirlooms.json; a patch sits beside its target, named for its context.
      const name = ir.$ === "package" ? ir.name : ir.target;
      const [namespace = "skald", ...tail] = name.split(".");
      const leaf = ir.$ === "package" ? tail.join(".") || namespace : `${tail.join(".") || namespace}.${ir.context.kind}.${ir.context.value.replace(/[^a-z0-9_]/g, "_")}.patch`;
      await Bun.write(`${out}/data/${namespace}/skald/${leaf}.json`, `${JSON.stringify(ir, null, 2)}\n`);
    }
    return 0;
  }
  if (command === "gen" && rest.length === 0) {
    const stale = await generate(flags.has("--check"));
    for (const path of stale) console.error(`${flags.has("--check") ? "stale" : "wrote"}: ${path}`);
    return flags.has("--check") && stale.length > 0 ? 1 : 0;
  }
  if (command === "keys" && rest.length === 0) {
    const same = await writeTable(flags.has("--check"));
    if (!same) console.error(`${flags.has("--check") ? "stale" : "wrote"}: ${TABLE}`);
    return flags.has("--check") && !same ? 1 : 0;
  }
  console.error(USAGE);
  return 2;
}

process.exit(await main(process.argv.slice(2)));
