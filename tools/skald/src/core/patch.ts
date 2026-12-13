// Patches (P5, #1722): localized changes to a package for a context, resolved without regard to the order they are
// given in. Each change has a key (a part's field, or a part's being there at all); for each key the most specific
// context wins (L8), two different values at the same level are a conflict that stops the build and names both
// places, and the pick itself is Curve's `ir:patch_ask`, whose commutation on different keys is proven (L6).
import curve, { type CurveOver } from "../../curve/skald.mjs";
import { cueParts, type IrCond, type IrFact, type IrPackage, type IrPatch, type PartTable } from "./ir.ts";
import { contentHash, flowOf } from "./lower.ts";
import { days } from "./parse.ts";
import { SkaldError } from "./lex.ts";
import { PERIODS } from "./laws.ts";
import type { PatchOp } from "./syntax.ts";

/** Contexts, lowest to highest: a patch for a later one wins over a patch for an earlier one. */
export const CONTEXTS = ["package", "datapack", "ring", "culture", "realm", "house", "server", "world"] as const;

/** Where a run is: the value of each context kind that applies (`{ culture: "frostmarch", house: "h12" }`). */
export type Context = Readonly<Record<string, string>>;

export interface PatchFile {
  file: string;
  patch: IrPatch;
}

export interface Problem {
  file: string;
  line: number;
  message: string;
}

export interface Resolved {
  /** The package with the patches applied, or null when a problem stopped it. */
  ir: IrPackage | null;
  problems: Problem[];
  /** The patches that applied, in the order they were resolved (lowest context first). */
  applied: string[];
}

/** `1.0` is that version; `1.*` any with that prefix; `>=1.0` that or later; `1.0-1.4` a range, ends included. */
export function versionFits(range: string, version: string): boolean {
  const num = (v: string): number[] => v.split(".").map(Number);
  const cmp = (a: string, b: string): number => {
    const [x, y] = [num(a), num(b)];
    for (let i = 0; i < Math.max(x.length, y.length); i++) {
      const d = (x[i] ?? 0) - (y[i] ?? 0);
      if (d !== 0) return d;
    }
    return 0;
  };
  if (range.endsWith(".*")) return version === range.slice(0, -2) || version.startsWith(range.slice(0, -1));
  if (range.startsWith(">=")) return cmp(version, range.slice(2)) >= 0;
  const dash = range.indexOf("-");
  if (dash > 0) return cmp(version, range.slice(0, dash)) >= 0 && cmp(version, range.slice(dash + 1)) <= 0;
  return cmp(version, range) === 0;
}

/** Whether a patch is for this package in this context. A value of `*` is for every value of its kind. */
export function applies(base: IrPackage, patch: IrPatch, context: Context): boolean {
  if (patch.target !== base.name || !versionFits(patch.version, base.version)) return false;
  if (patch.context.kind === "package") return true;
  const here = context[patch.context.kind];
  return here !== undefined && (patch.context.value === "*" || patch.context.value === here);
}

interface Claim {
  key: string;
  op: PatchOp;
  file: string;
  level: number;
}

/**
 * Applies every patch that is for this package in this context. The result does not depend on the order of
 * `patches`. Problems: an unknown context kind, a part or field that is not there, a value its field cannot take,
 * and conflicts. The caller checks the result with the package checks (L7); see `compile.ts`'s `resolveChecked`.
 */
export function resolve(base: IrPackage, patches: readonly PatchFile[], context: Context): Resolved {
  const problems: Problem[] = [];
  const claims: Claim[] = [];
  const applied: Array<{ file: string; level: number }> = [];
  for (const { file, patch } of patches) {
    const level = (CONTEXTS as readonly string[]).indexOf(patch.context.kind);
    if (level < 0) {
      problems.push({ file, line: 1, message: `\`${patch.context.kind}\` is no context; a patch is for one of: ${CONTEXTS.join(", ")}` });
      continue;
    }
    if (!applies(base, patch, context)) continue;
    applied.push({ file, level });
    for (const op of patch.ops) claims.push({ key: op.op === "disable" ? `${op.path}/@off` : op.path, op, file, level });
  }
  // L8: per key, the highest level wins; two different values there are a conflict.
  const byKey = new Map<string, Claim[]>();
  for (const c of claims) byKey.set(c.key, [...(byKey.get(c.key) ?? []), c]);
  const keys = [...byKey.keys()].sort();
  const values: string[] = [];
  const valueId = (v: string): number => {
    const at = values.indexOf(v);
    return at >= 0 ? at : values.push(v) - 1;
  };
  let over: CurveOver = { $: "Base0" };
  const winners = new Map<number, Claim>();
  keys.forEach((key, k) => {
    const all = byKey.get(key) ?? [];
    const top = Math.max(...all.map((c) => c.level));
    const best = all.filter((c) => c.level === top).sort((a, b) => (a.file === b.file ? a.op.line - b.op.line : a.file < b.file ? -1 : 1));
    const first = best[0];
    if (first === undefined) return;
    const other = best.find((c) => (c.op.value ?? "") !== (first.op.value ?? ""));
    if (other !== undefined) {
      problems.push({
        file: other.file, line: other.op.line,
        message: `conflict on \`${key.replace("/@off", "")}\`: \`${first.op.value ?? "disable"}\` at ${first.file}:${first.op.line} and \`${other.op.value ?? "disable"}\` here, both for ${CONTEXTS[top] ?? "?"}; a tie is not broken silently`,
      });
      return;
    }
    over = { $: "Set", k, v: valueId(first.op.value ?? ""), rest: over };
    winners.set(k, first);
  });
  if (problems.length > 0) return { ir: null, problems, applied: [] };

  const ir: IrPackage = structuredClone(base);
  const off = new Set<string>();
  const NONE = 0xffffffff;
  keys.forEach((key, k) => {
    const claim = winners.get(k);
    if (claim === undefined) return;
    // The value for this key, by Curve's overlay lookup.
    const picked = curve["ir:patch_ask"](over, NONE, k);
    const value = picked === NONE ? null : (values[picked] ?? null);
    try {
      if (claim.op.op === "disable") {
        if (!(claim.op.path in ir.parts)) throw new SkaldError(claim.op.line, `\`${claim.op.path}\` is no part of ${base.name} ${base.version}`);
        off.add(claim.op.path);
      } else {
        set(ir, claim.op.path, value ?? "", claim.op.line);
      }
    } catch (e) {
      if (!(e instanceof SkaldError)) throw e;
      problems.push({ file: claim.file, line: e.line, message: e.message.replace(/^line \d+: /, "") });
    }
  });
  if (problems.length > 0) return { ir: null, problems, applied: [] };
  const out = off.size === 0 ? ir : without(ir, off);
  for (const q of out.quests) q.flow = flowOf(q.beats, q.endings);
  out.hash = contentHash(out);
  return { ir: out, problems, applied: applied.sort((a, b) => a.level - b.level || (a.file < b.file ? -1 : 1)).map((a) => a.file) };
}

const WORDS = /^[a-z_]+(,[a-z_]+)*$/;

/** Sets one field of one part. The field is the path's last name; the part is what comes before it. */
function set(ir: IrPackage, path: string, value: string, line: number): void {
  const cut = path.lastIndexOf("/");
  const partPath = cut < 0 ? "" : path.slice(0, cut);
  const field = path.slice(cut + 1);
  const part = ir.parts[partPath];
  if (part === undefined) throw new SkaldError(line, `\`${partPath}\` is no part of ${ir.name} ${ir.version}; a patch to a part that is gone is an error`);
  const bad = (fields: string): SkaldError => new SkaldError(line, `\`${partPath}\` has no field \`${field}\`; it has: ${fields}`);
  const list = (): string[] => {
    if (!WORDS.test(value)) throw new SkaldError(line, `\`${field}\` takes words joined by commas, as \`tender,eerie\`, not \`${value}\``);
    return value.split(",");
  };
  if (part.table === "steps") {
    const step = ir.steps[part.id];
    if (step === undefined) return;
    const cue = cueParts(step.args).at;
    const at = step.kind === "cue" ? { to: cue.to, key: cue.key }[field] : step.kind === "goal" ? { target: 1 }[field] : undefined;
    if (at === undefined || step.args[at] === undefined) throw bad(step.kind === "cue" ? "to, key" : step.kind === "goal" ? "target" : "none a patch may set");
    step.args[at] = value;
  } else if (part.table === "quests") {
    const quest = ir.quests[part.id];
    if (quest === undefined) return;
    if (partPath.endsWith("/lapse")) {
      if (field !== "after") throw bad("after");
      quest.lapseDays = days(value, line);
    } else if (field === "tone") quest.tones = list();
    else if (field === "tenor") quest.tenors = list();
    else throw bad("tone, tenor");
  } else if (part.table === "endings") {
    const ending = ir.endings[part.id];
    if (ending === undefined) return;
    if (field !== "for") throw bad("for");
    ending.tenors = list();
  } else if (part.table === "triggers") {
    const trigger = ir.triggers[part.id];
    if (trigger === undefined) return;
    if (field !== "limit") throw bad("limit");
    // `once`, or `<count>/<period>`, keeping the trigger's scope.
    const m = /^(\d+)\/([a-z]+)$/.exec(value);
    if (value === "once") trigger.limit = { scope: null, count: 1, per: null };
    else if (m !== null && Number(m[1]) >= 1 && PERIODS.has(m[2] ?? "")) trigger.limit = { scope: trigger.limit?.scope ?? null, count: Number(m[1]), per: m[2] ?? null };
    else throw new SkaldError(line, `\`limit\` takes \`once\` or \`<count>/<period>\`, as \`1/year\`, not \`${value}\``);
  } else {
    throw bad("none a patch may set");
  }
}

/** The package without the named parts (and everything under them), its tables renumbered. */
function without(ir: IrPackage, off: ReadonlySet<string>): IrPackage {
  const gone = (path: string): boolean => [...off].some((o) => path === o || path.startsWith(`${o}/`));
  const stepMap = new Map<number, number>();
  const condMap = new Map<number, number>();
  const factMap = new Map<number, number>();
  const facts: IrFact[] = [];
  const conds: IrCond[] = [];
  const fact = (id: number): number => {
    const known = factMap.get(id);
    if (known !== undefined) return known;
    const row = ir.facts[id];
    const to = facts.length;
    if (row !== undefined) facts.push({ ...row, id: to });
    factMap.set(id, to);
    return to;
  };
  const renumber = (c: IrCond["cond"]): IrCond["cond"] =>
    c.$ === "Fact" ? { $: "Fact", id: fact(c.id) } : c.$ === "Not" ? { $: "Not", c: renumber(c.c) } : { $: c.$, a: renumber(c.a), b: renumber(c.b) };
  const cond = (id: number | null): number | null => {
    if (id === null) return null;
    const known = condMap.get(id);
    if (known !== undefined) return known;
    const row = ir.conds[id];
    if (row === undefined) return null;
    const to = conds.length;
    conds.push({ id: to, cond: renumber(row.cond), line: row.line });
    condMap.set(id, to);
    return to;
  };
  const steps: IrPackage["steps"] = [];
  const keepSteps = (ids: readonly number[]): number[] =>
    ids.flatMap((id) => {
      const s = ir.steps[id];
      if (s === undefined || gone(s.path)) return [];
      const to = steps.length;
      steps.push({ ...s, id: to, when: cond(s.when) });
      stepMap.set(id, to);
      return [to];
    });
  const beats: IrPackage["beats"] = [];
  const endings: IrPackage["endings"] = [];
  const quests: IrPackage["quests"] = [];
  for (const q of ir.quests) {
    if (gone(q.path)) continue;
    const id = quests.length;
    const itsBeats = q.beats.flatMap((b) => {
      const beat = ir.beats[b];
      if (beat === undefined || gone(beat.path)) return [];
      const to = beats.length;
      beats.push({ ...beat, id: to, steps: [] });
      const row = beats[to];
      if (row !== undefined) row.steps = keepSteps(beat.steps);
      return [to];
    });
    const itsEndings = q.endings.flatMap((e) => {
      const ending = ir.endings[e];
      if (ending === undefined || gone(ending.path)) return [];
      const to = endings.length;
      endings.push({ ...ending, id: to, when: cond(ending.when), steps: [] });
      const row = endings[to];
      if (row !== undefined) row.steps = keepSteps(ending.steps);
      return [to];
    });
    quests.push({ ...q, id, beats: itsBeats, endings: itsEndings, lapseDays: gone(`${q.path}/lapse`) ? null : q.lapseDays });
  }
  const triggers: IrPackage["triggers"] = [];
  for (const t of ir.triggers) {
    if (gone(t.path)) continue;
    triggers.push({ ...t, id: triggers.length, when: cond(t.when), steps: keepSteps(t.steps) });
  }
  const parts: IrPackage["parts"] = {};
  const put = (path: string, table: PartTable, id: number): void => void (parts[path] = { table, id });
  quests.forEach((q) => {
    put(q.path, "quests", q.id);
    if (q.lapseDays !== null && `${q.path}/lapse` in ir.parts) put(`${q.path}/lapse`, "quests", q.id);
  });
  beats.forEach((b) => put(b.path, "beats", b.id));
  endings.forEach((e) => put(e.path, "endings", e.id));
  steps.forEach((s) => put(s.path, "steps", s.id));
  triggers.forEach((t) => put(t.path, "triggers", t.id));
  const sorted: IrPackage["parts"] = {};
  // Keep the base's order of paths, so a patched package reads like its base.
  for (const path of Object.keys(ir.parts)) {
    const p = parts[path];
    if (p !== undefined) sorted[path] = p;
  }
  return { ...ir, facts, conds, steps, beats, endings, quests, triggers, parts: sorted };
}

/** What a patch set changes, part by part: `path: before -> after`, for `skald patch diff`. */
export function diff(base: IrPackage, patched: IrPackage): string[] {
  const out: string[] = [];
  const show = (ir: IrPackage, path: string): string | null => {
    const part = ir.parts[path];
    if (part === undefined) return null;
    if (part.table === "steps") {
      const s = ir.steps[part.id];
      return s === undefined ? null : [s.kind, ...s.args].join(" ");
    }
    if (part.table === "quests") {
      const q = ir.quests[part.id];
      if (q === undefined) return null;
      return path.endsWith("/lapse") ? `lapse after ${q.lapseDays ?? "never"}d` : `tone ${q.tones.join(",") || "-"} tenor ${q.tenors.join(",") || "-"}`;
    }
    if (part.table === "endings") return `for ${ir.endings[part.id]?.tenors.join(",") || "every tenor"}`;
    if (part.table === "triggers") {
      const l = ir.triggers[part.id]?.limit;
      return l === null || l === undefined ? "no limit" : l.per === null ? "limit once" : `limit ${l.scope === null ? "" : `${l.scope} `}${l.count} per ${l.per}`;
    }
    return "";
  };
  for (const path of Object.keys(base.parts)) {
    const before = show(base, path);
    const after = show(patched, path);
    if (after === null) out.push(`- ${path}`);
    else if (before !== after) out.push(`~ ${path}: ${before ?? ""} -> ${after}`);
  }
  return out;
}
