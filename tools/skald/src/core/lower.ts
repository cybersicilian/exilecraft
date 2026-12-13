// Lowering: the syntax tree into IR tables. Names become stable paths; facts and conditions are interned.
import { createHash } from "node:crypto";
import type { CurveCond, CurveFlow } from "../../curve/skald.mjs";
import { SkaldError } from "./lex.ts";
import { IR_SCHEMA, type IrFact, type IrFile, type IrPackage, type IrPatch, type PartTable } from "./ir.ts";
import type { CondAst, PackageFile, PatchFile, Quest, SourceFile, Step, Trigger } from "./syntax.ts";

export function lower(file: SourceFile): IrFile {
  return file.$ === "package" ? lowerPackage(file) : lowerPatch(file);
}

function lowerPatch(p: PatchFile): IrPatch {
  const ir: IrPatch = { $: "patch", schema: IR_SCHEMA, target: p.target, version: p.version, context: p.context, ops: p.ops, hash: "" };
  ir.hash = contentHash(ir);
  return ir;
}

function lowerPackage(file: PackageFile): IrPackage {
  const ir: IrPackage = {
    $: "package", schema: IR_SCHEMA, name: file.name, version: file.version, uses: file.uses,
    facts: [], conds: [], steps: [], beats: [], endings: [], quests: [], triggers: [], parts: {}, hash: "",
  };
  const factIds = new Map<string, number>();
  const part = (path: string, table: PartTable, id: number, line: number): string => {
    if (path in ir.parts) throw new SkaldError(line, `\`${path}\` is named twice`);
    ir.parts[path] = { table, id };
    return path;
  };
  const fact = (words: string[], cmp: IrFact["cmp"], value: string | null): number => {
    const key = JSON.stringify([words, cmp, value]);
    const known = factIds.get(key);
    if (known !== undefined) return known;
    const id = ir.facts.length;
    ir.facts.push({ id, words, cmp, value });
    factIds.set(key, id);
    return id;
  };
  const curve = (c: CondAst): CurveCond => {
    switch (c.$) {
      case "test":
        return { $: "Fact", id: fact(c.words, c.cmp, c.value) };
      case "not":
        return { $: "Not", c: curve(c.c) };
      default:
        return c.cs.map(curve).reduceRight((b, a) => ({ $: c.$ === "all" ? "All" : "Any", a, b }));
    }
  };
  const cond = (c: CondAst | null): number | null => {
    if (c === null) return null;
    const id = ir.conds.length;
    ir.conds.push({ id, cond: curve(c), line: c.line });
    return id;
  };
  const steps = (parent: string, list: Step[]): number[] =>
    list.map((s) => {
      const id = ir.steps.length;
      const base = `${parent}/${s.kind === "goal" || s.kind === "cue" ? (s.args[0] ?? s.kind) : s.kind}`;
      let path = base;
      for (let n = 2; path in ir.parts; n++) path = `${base}.${n}`;
      ir.steps.push({ id, path: part(path, "steps", id, s.line), kind: s.kind, args: s.args, when: cond(s.when), line: s.line });
      return id;
    });

  const quest = (q: Quest): void => {
    const id = ir.quests.length;
    const path = part(q.name, "quests", id, q.line);
    const beats = q.beats.map((b) => {
      const bid = ir.beats.length;
      const bpath = part(`${path}/${b.name}`, "beats", bid, b.line);
      ir.beats.push({ id: bid, path: bpath, name: b.name, steps: [], line: b.line });
      const beat = ir.beats[bid];
      if (beat !== undefined) beat.steps = steps(bpath, b.steps);
      return bid;
    });
    const endings = (q.choose?.roads ?? []).map((r) => {
      const eid = ir.endings.length;
      const epath = part(`${path}/${r.name}`, "endings", eid, r.line);
      ir.endings.push({ id: eid, path: epath, name: r.name, tenors: r.tenors, when: cond(r.when), steps: [], line: r.line });
      const ending = ir.endings[eid];
      if (ending !== undefined) ending.steps = steps(epath, r.steps);
      return eid;
    });
    if (q.lapse !== null) part(`${path}/lapse`, "quests", id, q.lapse.line);
    ir.quests.push({
      id, path, name: q.name, on: q.on, tones: q.tones, tenors: q.tenors, variantOf: q.variantOf,
      cast: q.cast.map(({ name, source, optional }) => ({ name, source, optional })),
      beats, endings, lapseDays: q.lapse?.days ?? null, flow: flowOf(beats, endings), line: q.line,
    });
  };
  const trigger = (t: Trigger): void => {
    const id = ir.triggers.length;
    const path = part(t.name, "triggers", id, t.line);
    const limit = t.limit === null ? null : { scope: t.limit.scope, count: t.limit.count, per: t.limit.per };
    ir.triggers.push({ id, path, name: t.name, on: t.on, when: cond(t.when), limit, steps: steps(path, t.steps), line: t.line });
  };

  file.quests.forEach(quest);
  file.triggers.forEach(trigger);
  ir.hash = contentHash(ir);
  return ir;
}

/** The beats in order, then a choice over the endings (a chain of binary choices). */
export function flowOf(beats: number[], endings: number[]): CurveFlow {
  const roads = endings.map((id): CurveFlow => ({ $: "Ending", id }));
  const choice = roads.length === 0 ? ({ $: "Lapse" } as CurveFlow) : roads.reduceRight((right, left) => ({ $: "Choice", left, right }));
  return beats.reduceRight<CurveFlow>((next, id) => ({ $: "Beat", id, next }), choice);
}

/** sha256 of canonical JSON (sorted keys), leaving out source positions and the hash itself. */
export function contentHash(value: object): string {
  return createHash("sha256").update(canonical(value)).digest("hex");
}

function canonical(v: unknown): string {
  if (Array.isArray(v)) return `[${v.map(canonical).join(",")}]`;
  if (v !== null && typeof v === "object") {
    const entries = Object.entries(v)
      .filter(([k]) => k !== "line" && k !== "hash")
      .sort(([a], [b]) => (a < b ? -1 : a > b ? 1 : 0));
    return `{${entries.map(([k, x]) => `${JSON.stringify(k)}:${canonical(x)}`).join(",")}}`;
  }
  return JSON.stringify(v);
}
