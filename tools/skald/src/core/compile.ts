// The front end in one call: source text to IR and diagnostics. It knows no game; vocabularies are passed in.
import { check, factsOf, type Diagnostic } from "./check.ts";
import { checkLaws } from "./laws.ts";
import type { IrFact, IrFile, IrPackage } from "./ir.ts";
import { SkaldError } from "./lex.ts";
import { lower } from "./lower.ts";
import { parseSource } from "./parse.ts";
import { resolve, type Context, type PatchFile, type Resolved } from "./patch.ts";
import type { FactRule, RewardDecl, Vocabulary } from "./vocabulary.ts";

export type { FactRule, Vocabulary } from "./vocabulary.ts";

export interface Compiled {
  ir: IrFile | null;
  diagnostics: Diagnostic[];
}

export function compile(source: string, vocabularies: readonly Vocabulary[]): Compiled {
  const rewards = new Set(vocabularies.flatMap((v) => v.rewards.map((r) => r.word)));
  try {
    const file = parseSource(source, rewards);
    const ir = lower(file);
    if (ir.$ === "patch") return { ir, diagnostics: [] };
    const diagnostics = diagnose(ir, vocabularies, file.line);
    return { ir, diagnostics };
  } catch (e) {
    if (e instanceof SkaldError) return { ir: null, diagnostics: [{ severity: "error", line: e.line, message: e.message.replace(/^line \d+: /, "") }] };
    throw e;
  }
}

/** Every check on a package's IR: the gates, the laws, its facts and its words. The same for a base and for a patched result (L7). */
export function diagnose(ir: IrPackage, vocabularies: readonly Vocabulary[], line = 1): Diagnostic[] {
  const byName = new Map(vocabularies.map((v) => [v.name, v]));
  const diagnostics: Diagnostic[] = ir.uses
    .filter((u) => !byName.has(u))
    .map((u) => ({ severity: "error", line, message: `no vocabulary \`${u}\` is known` }));
  const used = ir.uses.map((u) => byName.get(u)).filter((v): v is Vocabulary => v !== undefined);
  diagnostics.push(...check(ir), ...checkLaws(ir, used), ...checkFacts(ir, used), ...checkVocabulary(ir, used));
  diagnostics.sort((a, b) => a.line - b.line);
  return diagnostics;
}

/**
 * Patches applied for a context, then the result held to every check the base passed (L7): a patch cannot leave a
 * quest with one road or a verb with no target. A failed check is a problem at the base's line, said to be the
 * patches' doing.
 */
export function resolveChecked(base: IrPackage, patches: readonly PatchFile[], context: Context, vocabularies: readonly Vocabulary[]): Resolved {
  const r = resolve(base, patches, context);
  if (r.ir === null) return r;
  const errors = diagnose(r.ir, vocabularies).filter((d) => d.severity === "error");
  if (errors.length === 0) return r;
  const by = r.applied.join(", ") || "no patch";
  return { ir: null, applied: [], problems: errors.map((d) => ({ file: base.name, line: d.line, message: `after ${by}: ${d.message}` })) };
}

/**
 * Resolves every word a package takes from its vocabularies: events (and the word an event takes), role sources,
 * tones, tenors, goal verbs, cue kinds, deeds, and reward words with their arguments. Each miss is an error at the
 * line that wrote it. A package that uses no known vocabulary is not resolved (the missing `use` is the error).
 */
function checkVocabulary(ir: IrPackage, vocabularies: readonly Vocabulary[]): Diagnostic[] {
  if (vocabularies.length === 0) return [];
  const all = <T>(pick: (v: Vocabulary) => readonly T[]): T[] => vocabularies.flatMap(pick);
  const events = new Map(all((v) => v.events.map((e) => [e.name, e.takes === undefined ? null : { table: e.takes, words: new Set(v.tables[e.takes] ?? []) }] as const)));
  const roleSources = new Set(all((v) => v.roleSources));
  const verbs = new Set(all((v) => v.verbs.map((x) => x.name)));
  const cues = new Set(all((v) => v.cues));
  const deeds = new Set(all((v) => v.deeds));
  const tones = new Set(all((v) => v.tones));
  const tenors = new Set(all((v) => v.tenors.map((t) => t.name)));
  const ranks = new Set(all((v) => v.ranks));
  const rewards = new Map<string, RewardDecl>(all((v) => v.rewards.map((r) => [r.word, r] as const)));
  const out: Diagnostic[] = [];
  const err = (line: number, message: string): void => void out.push({ severity: "error", line, message });

  const event = (on: readonly string[], line: number, where: string): void => {
    const name = on[0] ?? "";
    const takes = events.get(name);
    if (takes === undefined) return err(line, `unknown event \`${name}\` in ${where}`);
    const extra = on.slice(1);
    if (takes === null) {
      if (extra.length > 0) err(line, `event \`${name}\` takes no word after it, found \`${extra.join(" ")}\` in ${where}`);
    } else if (extra.length !== 1) {
      err(line, `event \`${name}\` takes one of its ${takes.table} after it in ${where}`);
    } else if (!takes.words.has(extra[0] ?? "")) {
      err(line, `\`${extra[0]}\` is none of the ${takes.table} event \`${name}\` takes, in ${where}`);
    }
  };
  for (const q of ir.quests) {
    event(q.on, q.line, `quest \`${q.name}\``);
    for (const r of q.cast) {
      if (!roleSources.has(r.source)) err(q.line, `unknown role source \`${r.source}\` for role \`${r.name}\``);
    }
    for (const t of q.tones) {
      if (!tones.has(t)) err(q.line, `unknown tone \`${t}\` in quest \`${q.name}\``);
    }
    for (const t of q.tenors) {
      if (!tenors.has(t)) err(q.line, `unknown tenor \`${t}\` in quest \`${q.name}\``);
    }
  }
  for (const t of ir.triggers) event(t.on, t.line, `trigger \`${t.name}\``);
  for (const s of ir.steps) {
    const first = s.args[0] ?? "";
    if (s.kind === "goal") {
      if (!verbs.has(first)) err(s.line, `unknown goal verb \`${first}\``);
    } else if (s.kind === "cue") {
      if (!cues.has(first)) err(s.line, `unknown cue \`${first}\`; a cue is one of: ${[...cues].join(", ")}`);
      else if (s.args.length < (first === "letter" ? 4 : 3)) err(s.line, first === "letter" ? "write `cue letter <from> <to> <text key> [roles...]`" : `write \`cue ${first} <to> <text key> [roles...]\``);
    } else if (s.kind === "deed") {
      if (!deeds.has(first)) err(s.line, `unknown deed \`${first}\``);
      else if (s.args.length < 2 || s.args.length > 3) err(s.line, `write \`deed ${first} <subject> [object]\``);
    } else {
      const reward = rewards.get(s.kind);
      if (reward === undefined) {
        err(s.line, `unknown reward \`${s.kind}\``);
        continue;
      }
      const form = `${reward.word} ${reward.args.map((a) => `<${a}>`).join(" ")}`;
      if (s.args.length !== reward.args.length) err(s.line, `write \`${form}\`, found \`${[s.kind, ...s.args].join(" ")}\``);
      else {
        reward.args.forEach((a, i) => {
          const word = s.args[i] ?? "";
          if (a === "rank" && !ranks.has(word)) err(s.line, `\`${word}\` is no rank; \`${reward.word}\` takes one of: ${[...ranks].join(", ")}`);
        });
      }
    }
  }
  return out;
}

const NUMBER = /^-?\d+$/;

/**
 * Each fact a condition reads, resolved against the used vocabularies, at the condition's line: the fact must be
 * declared (`cast <role>` is the language's own), carry its subjects, and be asked the way it answers (a number is
 * compared with a whole number, a yes-or-no fact is not compared); a gate is read by its rule.
 */
function checkFacts(ir: IrPackage, vocabularies: readonly Vocabulary[]): Diagnostic[] {
  if (vocabularies.length === 0) return [];
  const decls = new Map(vocabularies.flatMap((v) => v.facts.map((f) => [f.name, { decl: f, rule: v.rules[f.name] }] as const)));
  const out: Diagnostic[] = [];
  for (const c of ir.conds) {
    for (const id of factsOf(c.cond)) {
      const fact = ir.facts[id];
      if (fact === undefined) continue;
      const message = factMessage(fact, decls);
      if (message !== null) out.push({ severity: "error", line: c.line, message });
    }
  }
  return out;
}

function factMessage(fact: IrFact, decls: ReadonlyMap<string, { decl: Vocabulary["facts"][number]; rule: FactRule | undefined }>): string | null {
  const word = fact.words[0] ?? "";
  if (word === "cast") return null;
  const known = decls.get(word);
  if (known === undefined) return `unknown fact \`${word}\``;
  const { decl, rule } = known;
  if (decl.answer === "gate") return rule === undefined ? null : rule(fact);
  const form = [decl.name, ...decl.subjects.map((s) => `<${s}>`)].join(" ");
  if (fact.words.length - 1 !== decl.subjects.length) return `write \`${form}\`, found \`${fact.words.join(" ")}\``;
  if (decl.answer === "number") {
    if (fact.cmp === null) return `\`${decl.name}\` is a number: compare it, as \`${form} >= 10\``;
    if (!NUMBER.test(fact.value ?? "")) return `\`${decl.name}\` is compared with a whole number, not \`${fact.value ?? ""}\``;
    return null;
  }
  return fact.cmp === null ? null : `\`${decl.name}\` answers yes or no: write \`${form}\` or \`${form} is no\``;
}

export function hasErrors(c: Compiled): boolean {
  return c.ir === null || c.diagnostics.some((d) => d.severity === "error");
}

export function formatDiagnostics(file: string, ds: readonly Diagnostic[]): string {
  return ds.map((d) => `${file}:${d.line}: ${d.severity}: ${d.message}`).join("\n");
}
