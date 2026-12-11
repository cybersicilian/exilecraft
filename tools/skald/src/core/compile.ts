// The front end in one call: source text to IR and diagnostics. It knows no game; vocabularies are passed in.
import { check, factsOf, type Diagnostic } from "./check.ts";
import type { IrFact, IrFile, IrPackage } from "./ir.ts";
import { SkaldError } from "./lex.ts";
import { lower } from "./lower.ts";
import { parseSource } from "./parse.ts";

/**
 * A fact a vocabulary knows, by its first word: given the fact as written, a message when the fact is written wrong,
 * or null. Facts no vocabulary knows stay free words until P1.
 */
export type FactRule = (fact: IrFact) => string | null;

/** What a package may `use`: its reward words, facts, and optional checked tables of events, role sources, verbs, deeds, tones and tenors. */
export interface Vocabulary {
  name: string;
  rewards: readonly string[];
  facts?: Readonly<Record<string, FactRule>>;
  events?: readonly string[];
  roleSources?: readonly string[];
  verbs?: readonly string[];
  deeds?: readonly string[];
  tones?: readonly string[];
  tenors?: readonly string[];
}

export interface Compiled {
  ir: IrFile | null;
  diagnostics: Diagnostic[];
}

export function compile(source: string, vocabularies: readonly Vocabulary[]): Compiled {
  const rewards = new Set(vocabularies.flatMap((v) => v.rewards));
  try {
    const file = parseSource(source, rewards);
    const ir = lower(file);
    if (ir.$ === "patch") return { ir, diagnostics: [] };
    const byName = new Map(vocabularies.map((v) => [v.name, v]));
    const diagnostics: Diagnostic[] = ir.uses
      .filter((u) => !byName.has(u))
      .map((u) => ({ severity: "error", line: file.line, message: `no vocabulary \`${u}\` is known` }));
    const used = ir.uses.map((u) => byName.get(u)).filter((v): v is Vocabulary => v !== undefined);
    diagnostics.push(...check(ir), ...checkFacts(ir, used), ...checkVocabulary(ir, used));
    diagnostics.sort((a, b) => a.line - b.line);
    return { ir, diagnostics };
  } catch (e) {
    if (e instanceof SkaldError) return { ir: null, diagnostics: [{ severity: "error", line: e.line, message: e.message.replace(/^line \d+: /, "") }] };
    throw e;
  }
}

/** Checks events, role sources, goal verbs, deed kinds, tones and tenors against used vocabularies. */
function checkVocabulary(ir: IrPackage, vocabularies: readonly Vocabulary[]): Diagnostic[] {
  const collect = (pick: (v: Vocabulary) => readonly string[] | undefined): Set<string> | null => {
    const lists = vocabularies.map(pick).filter((x): x is readonly string[] => x !== undefined);
    return lists.length === 0 ? null : new Set(lists.flat());
  };
  const events = collect((v) => v.events);
  const roleSources = collect((v) => v.roleSources);
  const verbs = collect((v) => v.verbs);
  const deeds = collect((v) => v.deeds);
  const tones = collect((v) => v.tones);
  const tenors = collect((v) => v.tenors);
  const out: Diagnostic[] = [];
  const err = (line: number, message: string): void => void out.push({ severity: "error", line, message });

  for (const q of ir.quests) {
    const ev = q.on[0] ?? "";
    if (events !== null && !events.has(ev)) err(q.line, `unknown event \`${ev}\` in quest \`${q.name}\``);
    for (const r of q.cast) {
      if (roleSources !== null && !roleSources.has(r.source)) err(q.line, `unknown role source \`${r.source}\` for role \`${r.name}\``);
    }
    for (const t of q.tones) {
      if (tones !== null && !tones.has(t)) err(q.line, `unknown tone \`${t}\` in quest \`${q.name}\``);
    }
    for (const t of q.tenors) {
      if (tenors !== null && !tenors.has(t)) err(q.line, `unknown tenor \`${t}\` in quest \`${q.name}\``);
    }
  }
  for (const t of ir.triggers) {
    const ev = t.on[0] ?? "";
    if (events !== null && !events.has(ev)) err(t.line, `unknown event \`${ev}\` in trigger \`${t.name}\``);
  }
  for (const s of ir.steps) {
    if (s.kind === "goal" && verbs !== null) {
      const verb = s.args[0] ?? "";
      if (!verbs.has(verb)) err(s.line, `unknown goal verb \`${verb}\``);
    } else if (s.kind === "deed" && deeds !== null) {
      const deed = s.args[0] ?? "";
      if (!deeds.has(deed)) err(s.line, `unknown deed \`${deed}\``);
    }
  }
  return out;
}

/** Each vocabulary fact a condition reads, checked by its rule, at the condition's line. */
function checkFacts(ir: IrPackage, vocabularies: readonly Vocabulary[]): Diagnostic[] {
  const rules = new Map<string, FactRule>();
  for (const v of vocabularies) for (const [word, rule] of Object.entries(v.facts ?? {})) rules.set(word, rule);
  const out: Diagnostic[] = [];
  for (const c of ir.conds) {
    for (const id of factsOf(c.cond)) {
      const fact = ir.facts[id];
      const rule = fact === undefined ? undefined : rules.get(fact.words[0] ?? "");
      const message = fact === undefined || rule === undefined ? null : rule(fact);
      if (message !== null) out.push({ severity: "error", line: c.line, message });
    }
  }
  return out;
}

export function hasErrors(c: Compiled): boolean {
  return c.ir === null || c.diagnostics.some((d) => d.severity === "error");
}

export function formatDiagnostics(file: string, ds: readonly Diagnostic[]): string {
  return ds.map((d) => `${file}:${d.line}: ${d.severity}: ${d.message}`).join("\n");
}
