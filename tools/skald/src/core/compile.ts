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

/** What a package may `use`: its reward words and the facts it checks now; verbs, deeds, roles and cues in P1. */
export interface Vocabulary {
  name: string;
  rewards: readonly string[];
  facts?: Readonly<Record<string, FactRule>>;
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
    const known = new Set(vocabularies.map((v) => v.name));
    const diagnostics: Diagnostic[] = ir.uses
      .filter((u) => !known.has(u))
      .map((u) => ({ severity: "error", line: file.line, message: `no vocabulary \`${u}\` is known` }));
    diagnostics.push(...check(ir), ...checkFacts(ir, vocabularies));
    diagnostics.sort((a, b) => a.line - b.line);
    return { ir, diagnostics };
  } catch (e) {
    if (e instanceof SkaldError) return { ir: null, diagnostics: [{ severity: "error", line: e.line, message: e.message.replace(/^line \d+: /, "") }] };
    throw e;
  }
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
