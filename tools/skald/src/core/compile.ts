// The front end in one call: source text to IR and diagnostics. It knows no game; vocabularies are passed in.
import { check, type Diagnostic } from "./check.ts";
import type { IrFile } from "./ir.ts";
import { SkaldError } from "./lex.ts";
import { lower } from "./lower.ts";
import { parseSource } from "./parse.ts";

/** What a package may `use`: its reward words now; verbs, deeds, roles, facts and cues in P1. */
export interface Vocabulary {
  name: string;
  rewards: readonly string[];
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
    diagnostics.push(...check(ir));
    return { ir, diagnostics };
  } catch (e) {
    if (e instanceof SkaldError) return { ir: null, diagnostics: [{ severity: "error", line: e.line, message: e.message.replace(/^line \d+: /, "") }] };
    throw e;
  }
}

export function hasErrors(c: Compiled): boolean {
  return c.ir === null || c.diagnostics.some((d) => d.severity === "error");
}

export function formatDiagnostics(file: string, ds: readonly Diagnostic[]): string {
  return ds.map((d) => `${file}:${d.line}: ${d.severity}: ${d.message}`).join("\n");
}
