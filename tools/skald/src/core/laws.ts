// The checker's laws beyond the P0 gates (P2, #1722): L4 (every run ends), L5 (every choice has an open road), L10
// (two conditions called disjoint cannot both be yes), the static half of Java's `Checks`, and V10 (no two quests
// tell the same flow and roads). Condition meaning is still Curve's: every sweep here asks `ir:eval`.
import curve, { type CurveCond } from "../../curve/skald.mjs";
import { factsOf, factTable, type Diagnostic } from "./check.ts";
import type { IrEnding, IrFact, IrPackage, IrQuest, IrStep } from "./ir.ts";
import type { Vocabulary, VerbDecl } from "./vocabulary.ts";

/** The most undertakings a questline holds (`Checks`: one to seven). */
export const MAX_BEATS = 7;
/** Past this many facts in a sweep, the answer is the safe one (not disjoint; nothing claimed). */
const SWEEP_LIMIT = 14;

type Report = (line: number, message: string) => void;

/**
 * Whether one yes/no answer to every fact can be true of a world at once. Facts on the same words with number
 * comparisons are one number: `town.fed x < 600` and `town.fed x > 700` cannot both be yes. Anything else is free.
 */
export function consistent(facts: readonly IrFact[], answers: ReadonlyArray<readonly [number, boolean]>): boolean {
  const groups = new Map<string, Array<{ cmp: NonNullable<IrFact["cmp"]>; value: number; yes: boolean }>>();
  for (const [id, yes] of answers) {
    const f = facts[id];
    if (f === undefined || f.cmp === null || f.value === null || !/^-?\d+$/.test(f.value)) continue;
    const key = f.words.join(" ");
    const rows = groups.get(key) ?? [];
    rows.push({ cmp: f.cmp, value: Number(f.value), yes });
    groups.set(key, rows);
  }
  for (const rows of groups.values()) {
    if (rows.length < 2) continue;
    // Whole numbers: some point beside or on one of the bounds satisfies every row, or none does.
    const points = rows.flatMap((r) => [r.value - 1, r.value, r.value + 1]);
    if (!points.some((x) => rows.every((r) => holds(x, r.cmp, r.value) === r.yes))) return false;
  }
  return true;
}

function holds(x: number, cmp: NonNullable<IrFact["cmp"]>, v: number): boolean {
  switch (cmp) {
    case ">=": return x >= v;
    case "<=": return x <= v;
    case ">": return x > v;
    case "<": return x < v;
    case "=": return x === v;
    case "!=": return x !== v;
  }
}

/**
 * Every consistent yes/no answer to the facts of the given conditions, or null when there are too many facts to
 * sweep. By L2 (`learn_keeps`) yes/no answers are enough: an answer with unknowns that gives yes still gives yes
 * once the unknowns are learned.
 */
export function* worlds(facts: readonly IrFact[], conds: readonly CurveCond[]): Generator<ReadonlyArray<readonly [number, boolean]>> {
  const ids = conds.reduce<number[]>((into, c) => factsOf(c, into), []);
  for (let mask = 0; mask < 2 ** ids.length; mask++) {
    const answers = ids.map((id, i) => [id, ((mask >> i) & 1) === 1] as const);
    if (consistent(facts, answers)) yield answers;
  }
}

export function sweepable(conds: readonly CurveCond[]): boolean {
  return conds.reduce<number[]>((into, c) => factsOf(c, into), []).length <= SWEEP_LIMIT;
}

/**
 * L10: true only when no world makes both conditions yes. It errs to false: past the sweep limit, or when the only
 * thing keeping two facts apart is something the IR does not say, the answer is "not known disjoint".
 */
export function disjoint(facts: readonly IrFact[], a: CurveCond, b: CurveCond): boolean {
  if (!sweepable([a, b])) return false;
  for (const answers of worlds(facts, [a, b])) {
    const table = factTable(answers);
    if (curve["ir:eval"](a, table).$ === "Yes" && curve["ir:eval"](b, table).$ === "Yes") return false;
  }
  return true;
}

/** A world in which both are yes, as `fact = yes|no` lines, or null when they are disjoint (or too big to sweep). */
export function witness(facts: readonly IrFact[], a: CurveCond, b: CurveCond): string[] | null {
  if (!sweepable([a, b])) return null;
  for (const answers of worlds(facts, [a, b])) {
    const table = factTable(answers);
    if (curve["ir:eval"](a, table).$ === "Yes" && curve["ir:eval"](b, table).$ === "Yes") {
      return answers.map(([id, yes]) => `${factText(facts[id])} = ${yes ? "yes" : "no"}`);
    }
  }
  return null;
}

export function factText(f: IrFact | undefined): string {
  if (f === undefined) return "?";
  return f.cmp === null ? f.words.join(" ") : `${f.words.join(" ")} ${f.cmp} ${f.value ?? ""}`;
}

/** The laws over a whole package. `vocabularies` are the ones it uses; with none, only the game-free laws run. */
export function checkLaws(ir: IrPackage, vocabularies: readonly Vocabulary[]): Diagnostic[] {
  const out: Diagnostic[] = [];
  const error: Report = (line, message) => void out.push({ severity: "error", line, message });
  const verbs = new Map(vocabularies.flatMap((v) => v.verbs.map((x) => [x.name, x] as const)));
  const carries = new Set(vocabularies.flatMap((v) => v.carries));
  for (const q of ir.quests) {
    checkEnds(ir, q, error);
    checkRoads(ir, q, verbs, error);
    if (verbs.size > 0) checkGoals(ir, q, verbs, carries, error);
  }
  checkTriggers(ir, error);
  checkVariety(ir, error);
  return out;
}

/** L4: a run ends in an ending or a lapse, so a quest says when it lapses; and it has one to seven beats. */
function checkEnds(ir: IrPackage, q: IrQuest, error: Report): void {
  if (q.lapseDays === null) error(q.line, `quest \`${q.name}\` never lapses: add \`lapse after <duration>\`, so a run nobody finishes still ends`);
  else if (q.lapseDays < 1) error(q.line, `quest \`${q.name}\` lapses at once: \`lapse after\` needs a day or more`);
  if (q.beats.length < 1 || q.beats.length > MAX_BEATS) {
    error(q.line, `quest \`${q.name}\` has ${q.beats.length} beat(s); a quest has 1 to ${MAX_BEATS}`);
  }
  for (const b of q.beats) {
    const beat = ir.beats[b];
    if (beat !== undefined && !beat.steps.some((s) => ir.steps[s]?.kind === "goal")) {
      error(beat.line, `beat \`${beat.name}\` has no goal, so nothing a player does ends it`);
    }
  }
}

/** The verb an ending is decided by: its last goal's. Null when the road has no goal. */
export function endingVerb(ir: IrPackage, e: IrEnding): IrStep | null {
  const goals = e.steps.map((s) => ir.steps[s]).filter((s): s is IrStep => s !== undefined && s.kind === "goal");
  return goals[goals.length - 1] ?? null;
}

/**
 * L5 and `Checks`' endings: a road's deciding goal is unconditional (so an open road can always be walked), the
 * roads open together are decided by different verbs, and between them by two approaches. Checked for the quest as
 * a whole and for each tenor it declares.
 */
function checkRoads(ir: IrPackage, q: IrQuest, verbs: ReadonlyMap<string, VerbDecl>, error: Report): void {
  const roads = q.endings.map((e) => ir.endings[e]).filter((e): e is IrEnding => e !== undefined);
  for (const r of roads) {
    const last = endingVerb(ir, r);
    if (last !== null && last.when !== null) {
      error(last.line, `road \`${r.name}\` is decided by \`goal ${last.args.join(" ")}\`, which has a \`when\`: the last goal of a road is always asked`);
    }
    if (r.tenors.length > 0 && q.tenors.length === 0) {
      error(r.line, `road \`${r.name}\` opens only \`for ${r.tenors.join(" ")}\`, but quest \`${q.name}\` declares no tenor, so it never opens`);
    }
  }
  const sets: Array<{ where: string; open: IrEnding[] }> = [
    { where: `quest \`${q.name}\``, open: q.tenors.length === 0 ? roads : [] },
    ...q.tenors.map((t) => ({ where: `in tenor \`${t}\`, quest \`${q.name}\``, open: roads.filter((r) => r.tenors.length === 0 || r.tenors.includes(t)) })),
  ];
  for (const { where, open } of sets) {
    if (open.length < 2) continue; // too few roads is check.ts's message
    const by = new Map<string, string>();
    const approaches = new Set<string>();
    let known = true;
    for (const r of open) {
      const verb = endingVerb(ir, r)?.args[0];
      if (verb === undefined) continue;
      const other = by.get(verb);
      if (other !== undefined) error(r.line, `${where}: roads \`${other}\` and \`${r.name}\` both end by \`${verb}\`; each road ends by a different verb`);
      by.set(verb, r.name);
      const approach = verbs.get(verb)?.approach;
      if (approach !== undefined) approaches.add(approach);
      else known = false;
    }
    if (known && by.size >= 2 && approaches.size < 2) {
      error(q.line, `${where}: every road ends by ${[...approaches][0] ?? "one approach"}; the roads need two approaches between them`);
    }
  }
}

/** `Checks.fits`, as far as words say: a goal names one target, and what it carries when its verb moves something. */
function checkGoals(ir: IrPackage, q: IrQuest, verbs: ReadonlyMap<string, VerbDecl>, carries: ReadonlySet<string>, error: Report): void {
  const roles = new Set(q.cast.map((r) => r.name));
  const steps = [...q.beats.flatMap((b) => ir.beats[b]?.steps ?? []), ...q.endings.flatMap((e) => ir.endings[e]?.steps ?? [])];
  for (const id of steps) {
    const s = ir.steps[id];
    if (s === undefined || s.kind !== "goal") continue;
    const [verb = "", target, carry, what, ...extra] = s.args;
    const decl = verbs.get(verb);
    if (decl === undefined) continue; // an unknown verb is the vocabulary's message
    if (target === undefined) {
      error(s.line, `\`goal ${verb}\` names no target: write \`goal ${verb} <role>\``);
      continue;
    }
    if (!roles.has(target.split(".")[0] ?? "")) error(s.line, `\`goal ${verb} ${target}\`: \`${target}\` is no role in the cast of \`${q.name}\``);
    if (decl.carry === undefined) {
      if (carry !== undefined) error(s.line, `\`${verb}\` carries nothing: write \`goal ${verb} <role>\``);
      continue;
    }
    if (carry === undefined) {
      if (decl.carry === "required") error(s.line, `\`${verb}\` moves something: write \`goal ${verb} <role> <carry> [role]\`, a carry being one of: ${[...carries].join(", ")}`);
      continue;
    }
    if (!carries.has(carry)) error(s.line, `\`${carry}\` is nothing \`${verb}\` can carry; a carry is one of: ${[...carries].join(", ")}`);
    if (what !== undefined && !roles.has(what.split(".")[0] ?? "")) error(s.line, `\`${what}\` is no role in the cast of \`${q.name}\``);
    if (extra.length > 0) error(s.line, `write \`goal ${verb} <role> <carry> [role]\`, found \`goal ${s.args.join(" ")}\``);
  }
}

/**
 * L9's static half and L10's use: a limit counts at least once per period it names, and two triggers on the same
 * event that play the same cue must be disjoint, or one happening is told twice.
 */
function checkTriggers(ir: IrPackage, error: Report): void {
  for (const t of ir.triggers) {
    if (t.limit !== null && t.limit.per !== null && !PERIODS.has(t.limit.per)) {
      error(t.line, `trigger \`${t.name}\`: \`${t.limit.per}\` is no period; a limit is per one of: ${[...PERIODS.keys()].join(", ")}`);
    }
    if (t.steps.length === 0) error(t.line, `trigger \`${t.name}\` plays no cue, so it does nothing`);
  }
  for (let i = 0; i < ir.triggers.length; i++) {
    for (let j = i + 1; j < ir.triggers.length; j++) {
      const a = ir.triggers[i];
      const b = ir.triggers[j];
      if (a === undefined || b === undefined || a.on.join(" ") !== b.on.join(" ")) continue;
      const cueKey = (id: number): string => (ir.steps[id]?.args ?? []).join(" ");
      const shared = a.steps.map(cueKey).filter((k) => b.steps.map(cueKey).includes(k));
      if (shared.length === 0) continue;
      const ca = a.when === null ? null : (ir.conds[a.when]?.cond ?? null);
      const cb = b.when === null ? null : (ir.conds[b.when]?.cond ?? null);
      if (ca !== null && cb !== null && disjoint(ir.facts, ca, cb)) continue;
      const both = ca !== null && cb !== null ? witness(ir.facts, ca, cb) : null;
      const how = both === null ? "" : ` (both fire when ${both.join(", ")})`;
      error(b.line, `triggers \`${a.name}\` (line ${a.line}) and \`${b.name}\` both play \`cue ${shared[0] ?? ""}\` on \`${a.on.join(" ")}\` and can fire together${how}; make their conditions disjoint`);
    }
  }
}

/** The periods a trigger's limit may count over, in days. `ever` is the same as `once`, with a count. */
export const PERIODS: ReadonlyMap<string, number> = new Map([
  ["day", 1], ["week", 7], ["season", 91], ["year", 364], ["ever", Number.POSITIVE_INFINITY],
]);

/** A quest's flow and roads with every name taken out: roles become their sources, beats and roads lose their names. */
export function normalForm(ir: IrPackage, q: IrQuest): string {
  const source = new Map(q.cast.map((r) => [r.name, r.source]));
  const word = (w: string): string => {
    const [head = "", ...tail] = w.split(".");
    const s = source.get(head);
    return s === undefined ? w : [s, ...tail].join(".");
  };
  const step = (id: number): string | null => {
    const s = ir.steps[id];
    if (s === undefined || s.kind === "cue") return null; // cues are the telling, not the flow
    return [s.kind, ...s.args.map(word)].join(" ");
  };
  const steps = (ids: readonly number[]): string[] => ids.map(step).filter((s): s is string => s !== null);
  const beats = q.beats.map((b) => steps(ir.beats[b]?.steps ?? []));
  const roads = q.endings.map((e) => steps(ir.endings[e]?.steps ?? []).join("; ")).sort();
  return JSON.stringify({ on: q.on, beats, roads });
}

/** V10: two quests with the same normal form are an error unless one is a `variant of` the other and differs in tone and tenor. */
function checkVariety(ir: IrPackage, error: Report): void {
  const names = new Map(ir.quests.map((q) => [q.name, q]));
  const seen = new Map<string, IrQuest>();
  for (const q of ir.quests) {
    if (q.variantOf !== null) {
      if (q.variantOf === q.name) error(q.line, `quest \`${q.name}\` is a variant of itself`);
      else if (!names.has(q.variantOf)) error(q.line, `quest \`${q.name}\` is a \`variant of ${q.variantOf}\`, which is no quest of this package`);
    }
    const form = normalForm(ir, q);
    const first = seen.get(form);
    if (first === undefined) {
      seen.set(form, q);
      continue;
    }
    const declared = q.variantOf === first.name || first.variantOf === q.name;
    if (!declared) {
      error(q.line, `quest \`${q.name}\` has the same beats and roads as \`${first.name}\` (line ${first.line}); change what is done, or say \`variant of ${first.name}\` and give it another tone and tenor`);
    } else if (sameSet(q.tones, first.tones) || sameSet(q.tenors, first.tenors)) {
      const what = sameSet(q.tones, first.tones) ? "tones" : "tenors";
      error(q.line, `quest \`${q.name}\` is a variant of \`${first.name}\` but plays the same ${what}; a variant differs in tone and in tenor`);
    }
  }
}

function sameSet(a: readonly string[], b: readonly string[]): boolean {
  return a.length === b.length && a.every((x) => b.includes(x));
}

/**
 * The coverage report (`skald check --coverage`): for each archetype (the event a quest starts on), which tones and
 * tenors its quests play, then what nobody plays. A tone and a tenor count together only where the tenor allows the
 * tone (the vocabulary's table), as the director pairs them.
 */
export function coverage(packages: readonly IrPackage[], vocabularies: readonly Vocabulary[]): string {
  const tones = [...new Set(vocabularies.flatMap((v) => v.tones))];
  const tenors = vocabularies.flatMap((v) => v.tenors);
  const allowed = new Map(tenors.map((t) => [t.name, new Set(t.tones)]));
  const played = new Map<string, Set<string>>(); // archetype -> "tone/tenor"
  const single: string[] = [];
  for (const q of packages.flatMap((p) => p.quests)) {
    const archetype = q.on.join(" ");
    const cells = played.get(archetype) ?? new Set<string>();
    for (const tenor of q.tenors) {
      for (const tone of q.tones) if (allowed.get(tenor)?.has(tone) !== false) cells.add(`${tone}/${tenor}`);
    }
    if (q.tenors.length === 0) for (const tone of q.tones) cells.add(`${tone}/`);
    played.set(archetype, cells);
  }
  const width = Math.max(10, ...tones.map((t) => t.length), ...[...played.keys()].map((a) => a.length)) + 1;
  const pad = (s: string): string => s.padEnd(width);
  const lines: string[] = [];
  for (const [archetype, cells] of [...played].sort(([a], [b]) => a.localeCompare(b))) {
    lines.push(`${archetype}`);
    lines.push(`  ${pad("tone \\ tenor")}${tenors.map((t) => t.name.slice(0, 5).padEnd(6)).join("")}`);
    for (const tone of tones) {
      const row = tenors.map((t) => (cells.has(`${tone}/${t.name}`) ? "x" : allowed.get(t.name)?.has(tone) === true ? "." : " ").padEnd(6)).join("");
      lines.push(`  ${pad(tone)}${row.trimEnd()}`);
    }
    const itsTones = new Set([...cells].map((c) => c.split("/")[0] ?? ""));
    if (itsTones.size === 1) single.push(`every \`${archetype}\` is ${[...itsTones][0] ?? ""}`);
    if (itsTones.size === 0) single.push(`\`${archetype}\` declares no tone`);
  }
  const everyCell = new Set([...played.values()].flatMap((s) => [...s]));
  const untold = tones.filter((t) => ![...everyCell].some((c) => c.startsWith(`${t}/`)));
  const unasked = tenors.map((t) => t.name).filter((t) => ![...everyCell].some((c) => c.endsWith(`/${t}`)));
  lines.push("gaps");
  if (untold.length > 0) lines.push(`  nobody plays tone: ${untold.join(", ")}`);
  if (unasked.length > 0) lines.push(`  nobody plays tenor: ${unasked.join(", ")}`);
  for (const s of single) lines.push(`  ${s}`);
  if (untold.length === 0 && unasked.length === 0 && single.length === 0) lines.push("  none");
  lines.push("(x played; . the tenor allows the tone and no quest plays it)");
  return lines.join("\n");
}
