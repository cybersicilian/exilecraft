// The vector corpus (P3, #1722): cases every implementation answers the same way. This file writes them, asking the
// Curve module for each answer (conditions, flows, overlays) and the TypeScript interpreter, which evaluates through
// Curve, for plays, firings and patches. JUnit (`SkaldVectorsTest`) runs the same cases against the Java
// interpreter, the Java patches and the generated Java conditions. `skald vectors --check` fails when the file is stale.
import curve, { type CurveFacts, type CurveOver, type CurveTri } from "../curve/skald.mjs";
import { factsOf } from "./core/check.ts";
import { resolveChecked, type Vocabulary } from "./core/compile.ts";
import type { IrPackage, IrPatch } from "./core/ir.ts";
import type { Context } from "./core/patch.ts";
import { fire, simulate, type Action, type Fired, type World } from "./core/sim.ts";

export const VECTORS_SCHEMA = "skald.vectors/0";
const TRIS: readonly CurveTri["$"][] = ["Yes", "No", "Dunno"];
/** Past this many facts a condition is swept over yes and no only (2^n), not all three answers (3^n). */
const FULL = 4;

export interface Plays {
  package: string;
  quest: string;
  world: World;
  script: Action[];
}

export interface Firings {
  package: string;
  event: string[];
  world: World;
  days: number[];
}

export interface Patching {
  name: string;
  base: string;
  patches: Array<{ file: string; patch: IrPatch }>;
  context: Context;
}

export interface Inputs {
  packages: ReadonlyMap<string, IrPackage>;
  plays: readonly Plays[];
  firings: readonly Firings[];
  patchings: readonly Patching[];
  vocabularies: readonly Vocabulary[];
}

function table(ids: readonly number[], answers: readonly CurveTri["$"][]): CurveFacts {
  return ids.reduceRight<CurveFacts>((rest, id, i) => ({ $: "Known", id, v: { $: answers[i] ?? "Dunno" }, rest }), { $: "End" });
}

/** The corpus as a JSON value. The same inputs always give the same value. */
export function vectors(input: Inputs): object {
  const conds: object[] = [];
  const flows: object[] = [];
  for (const [name, ir] of input.packages) {
    for (const row of ir.conds) {
      const ids = factsOf(row.cond);
      const values = ids.length <= FULL ? TRIS : TRIS.slice(0, 2);
      const total = values.length ** ids.length;
      for (let n = 0; n < total; n++) {
        const answers = ids.map((_, i) => values[Math.floor(n / values.length ** i) % values.length] ?? "Dunno");
        conds.push({ package: name, cond: row.id, facts: Object.fromEntries(ids.map((id, i) => [String(id), answers[i]])), answer: curve["ir:eval"](row.cond, table(ids, answers)).$ });
      }
      // With nothing known every fact is unknown, whatever the sweep above listed.
      conds.push({ package: name, cond: row.id, facts: {}, answer: curve["ir:eval"](row.cond, { $: "End" }).$ });
    }
    for (const q of ir.quests) flows.push({ package: name, quest: q.name, ends: curve["ir:ends"](q.flow) });
  }
  const overs: object[] = [];
  const sets: Array<Array<[number, number]>> = [[], [[1, 10]], [[1, 10], [2, 20]], [[2, 20], [1, 10]], [[1, 10], [1, 11]], [[3, 7], [1, 10], [3, 8], [2, 20]]];
  for (const list of sets) {
    const over = list.reduceRight<CurveOver>((rest, [k, v]) => ({ $: "Set", k, v, rest }), { $: "Base0" });
    for (const k of [0, 1, 2, 3]) overs.push({ sets: list, base: 99, k, answer: curve["ir:patch_ask"](over, 99, k) });
  }
  const pkg = (name: string): IrPackage => {
    const ir = input.packages.get(name);
    if (ir === undefined) throw new Error(`no package ${name} for the vectors`);
    return ir;
  };
  const runs = input.plays.map((p) => {
    const run = simulate(pkg(p.package), p.quest, p.world, p.script);
    return { ...p, state: run.state, day: run.day, road: run.road, log: run.log };
  });
  const fires = input.firings.map((f) => {
    const fired: Fired = new Map();
    return { ...f, logs: f.days.map((day) => fire(pkg(f.package), f.event, f.world, day, fired)) };
  });
  const patches = input.patchings.map((p) => {
    const r = resolveChecked(pkg(p.base), p.patches, p.context, input.vocabularies);
    // The hash is the compiler's; Java marks a patched package instead, so the corpus leaves it out.
    const result = r.ir === null ? null : { ...r.ir, hash: "" };
    // What stopped it: a patch's own problem (a conflict, a part that is gone), or the checks on the result (L7).
    const stopped = r.ir !== null ? null : r.problems.every((x) => x.file === p.base) ? "checks" : "patch";
    return { ...p, result, applied: r.applied, stopped, problems: r.problems.map(({ file, line }) => ({ file, line })) };
  });
  return { schema: VECTORS_SCHEMA, conds, flows, overs, runs, fires, patches };
}
