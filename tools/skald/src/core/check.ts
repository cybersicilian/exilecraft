// The checks. Condition meaning and flow endings are computed by the Curve-emitted module (curve/skald.mjs),
// whose laws are proven in curve/PROOF.curve; this file only asks it questions and words the answers.
import curve, { type CurveCond, type CurveFacts, type CurveFlow } from "../../curve/skald.mjs";
import type { IrPackage, IrQuest, IrStep } from "./ir.ts";
import { flowOf } from "./lower.ts";

export interface Diagnostic {
  severity: "error" | "warning";
  line: number;
  message: string;
}

/** Past this many facts in one condition, the yes/no sweep is skipped (2^n assignments). */
const SWEEP_LIMIT = 12;

export function check(ir: IrPackage): Diagnostic[] {
  const out: Diagnostic[] = [];
  const error = (line: number, message: string): void => void out.push({ severity: "error", line, message });
  const warn = (line: number, message: string): void => void out.push({ severity: "warning", line, message });
  ir.conds.forEach((c) => checkCond(c.cond, c.line, error, warn));
  ir.quests.forEach((q) => checkQuest(ir, q, error));
  for (const t of ir.triggers) {
    if (t.limit === null) error(t.line, `trigger \`${t.name}\` needs a limit (\`limit once\` or \`limit <count> per <period>\`)`);
    if (t.when === null) warn(t.line, `trigger \`${t.name}\` has no \`when\`: it fires on every \`${t.on.join(" ")}\``);
  }
  return out.sort((a, b) => a.line - b.line);
}

type Report = (line: number, message: string) => void;

/** Facts the condition reads, in order of first use. */
export function factsOf(c: CurveCond, into: number[] = []): number[] {
  if (c.$ === "Fact") {
    if (!into.includes(c.id)) into.push(c.id);
  } else if (c.$ === "Not") factsOf(c.c, into);
  else factsOf(c.b, factsOf(c.a, into));
  return into;
}

/** A fact table where each listed fact has the given answer; the rest are unknown. */
export function factTable(answers: ReadonlyArray<readonly [number, boolean]>): CurveFacts {
  return answers.reduceRight<CurveFacts>((rest, [id, yes]) => ({ $: "Known", id, v: { $: yes ? "Yes" : "No" }, rest }), { $: "End" });
}

/**
 * A gate that no answer can open is a mistake; one every answer opens is probably one.
 * Sweeping yes/no answers is enough: by L2 (`learn_keeps`), an answer with unknowns that gives yes
 * keeps giving yes once its unknowns are learned, so some all-known answer gives yes too.
 */
function checkCond(c: CurveCond, line: number, error: Report, warn: Report): void {
  if (curve["ir:eval"](c, { $: "End" }).$ === "Yes") error(line, "this condition is yes with nothing known");
  const facts = factsOf(c);
  if (facts.length > SWEEP_LIMIT) return;
  let yes = 0;
  const total = 2 ** facts.length;
  for (let mask = 0; mask < total; mask++) {
    const answers = facts.map((id, i) => [id, ((mask >> i) & 1) === 1] as const);
    if (curve["ir:eval"](c, factTable(answers)).$ === "Yes") yes++;
  }
  if (yes === 0) error(line, "this condition can never be yes, whatever the facts");
  else if (yes === total) warn(line, "this condition is yes whatever the facts");
}

function checkQuest(ir: IrPackage, q: IrQuest, error: Report): void {
  const ends = curve["ir:ends"](q.flow);
  if (ends < 2) error(q.line, `quest \`${q.name}\` reaches ${ends} ending(s); a quest needs \`choose\` with two roads or more`);
  const always = q.endings.filter((e) => ir.endings[e]?.when === null && (ir.endings[e]?.tenors.length ?? 0) === 0);
  if (ends >= 2 && q.tenors.length === 0 && always.length < 2) {
    error(q.line, `quest \`${q.name}\` has ${always.length} road(s) that are always offered; two roads must have no \`when\`, so the choice is never empty`);
  }
  for (const t of q.tenors) {
    const open = q.endings.filter((e) => {
      const ending = ir.endings[e];
      const tenors = ending?.tenors ?? [];
      // L5: a road with a `when` may be shut, so only the roads always offered count toward the two.
      return ending?.when === null && (tenors.length === 0 || tenors.includes(t));
    });
    const flow: CurveFlow = flowOf(q.beats, open);
    const n = curve["ir:ends"](flow);
    if (n < 2) error(q.line, `in tenor \`${t}\`, quest \`${q.name}\` leaves ${n} road(s) open; every tenor needs two`);
  }
  const roles = new Map(q.cast.map((r) => [r.name, r]));
  for (const e of q.endings) {
    const ending = ir.endings[e];
    if (ending === undefined) continue;
    for (const t of ending.tenors) {
      if (!q.tenors.includes(t)) error(ending.line, `road \`${ending.name}\` is for tenor \`${t}\`, which \`${q.name}\` does not declare`);
    }
    if (!ending.steps.some((s) => ir.steps[s]?.kind === "goal")) error(ending.line, `road \`${ending.name}\` has no goal; its last goal is the ending's verb`);
  }
  const stepIds = [
    ...q.beats.flatMap((b) => (ir.beats[b]?.steps ?? []).map((s) => [s, null] as const)),
    ...q.endings.flatMap((e) => (ir.endings[e]?.steps ?? []).map((s) => [s, ir.endings[e]?.when ?? null] as const)),
  ];
  for (const [s, roadWhen] of stepIds) {
    const step = ir.steps[s];
    if (step !== undefined) checkRoles(ir, step, roles, error, roadWhen);
  }
}

/** An optional role may be used only where the step's condition requires `cast <role>`; `cast <x>` must name a role. */
function checkRoles(ir: IrPackage, step: IrStep, roles: Map<string, { optional: boolean }>, error: Report, roadWhen: number | null = null): void {
  const cond = step.when === null ? undefined : ir.conds[step.when]?.cond;
  const guarded = new Set<string>();
  // A road's own `when` guards every step on it.
  const road = roadWhen === null ? undefined : ir.conds[roadWhen]?.cond;
  for (const f of road === undefined ? [] : factsOf(road)) {
    const fact = ir.facts[f];
    if (fact?.words[0] === "cast" && fact.words.length === 2 && fact.cmp === null && requires(road as CurveCond, f)) guarded.add(fact.words[1] ?? "");
  }
  for (const f of cond === undefined ? [] : factsOf(cond)) {
    const fact = ir.facts[f];
    if (fact?.words[0] !== "cast" || fact.words.length !== 2 || fact.cmp !== null) continue;
    const role = fact.words[1] ?? "";
    if (!roles.has(role)) error(step.line, `\`cast ${role}\` names no role in the cast`);
    if (cond !== undefined && requires(cond, f)) guarded.add(role);
  }
  for (const arg of step.args) {
    const name = arg.split(".")[0] ?? "";
    if (roles.get(name)?.optional === true && !guarded.has(name)) {
      error(step.line, `\`${name}\` is an optional role: add \`when cast ${name}\` to use it here`);
    }
  }
}

/**
 * Whether `c` can be yes only when `fact` is yes: no yes/no answer with `fact` no makes it yes.
 * By L2, an answer with unknowns that gives yes would give yes once they are learned, so the sweep is enough.
 */
export function requires(c: CurveCond, fact: number): boolean {
  const others = factsOf(c).filter((f) => f !== fact);
  if (others.length > SWEEP_LIMIT) return false;
  for (let mask = 0; mask < 2 ** others.length; mask++) {
    const answers = [[fact, false] as const, ...others.map((id, i) => [id, ((mask >> i) & 1) === 1] as const)];
    if (curve["ir:eval"](c, factTable(answers)).$ === "Yes") return false;
  }
  return true;
}
