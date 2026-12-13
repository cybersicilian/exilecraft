// `skald explain` (P4, #1722): why a condition is yes, no or unknown in a world, as an indented tree with each
// part's own answer. The answers are the Curve module's; this file only words them.
import curve, { type CurveCond } from "../../curve/skald.mjs";
import type { IrPackage, IrQuest } from "./ir.ts";
import { factText } from "./laws.ts";
import { answer, ask, tableFor, type Answer, type World } from "./sim.ts";

function tri(ir: IrPackage, c: CurveCond, quest: IrQuest | null, world: World): Answer {
  const t = curve["ir:eval"](c, tableFor(ir, c, quest, world)).$;
  return t === "Yes" ? "yes" : t === "No" ? "no" : "unknown";
}

/** The condition's tree, one line a node: its answer, what it is, and for a fact what the world says. */
export function explainCond(ir: IrPackage, c: CurveCond, quest: IrQuest | null, world: World, depth = 0): string[] {
  const pad = "  ".repeat(depth);
  const a = tri(ir, c, quest, world);
  if (c.$ === "Fact") {
    const fact = ir.facts[c.id];
    if (fact === undefined) return [`${pad}${a}: fact ${c.id}, which the package does not hold`];
    const said = world.facts?.[fact.words.join(" ")];
    const why = fact.words[0] === "cast" && fact.cmp === null
      ? (ask(fact, quest, world) === "yes" ? "the role is cast" : "the role is not cast")
      : said === undefined ? "the world does not say" : `the world says ${String(said)}`;
    return [`${pad}${a}: ${factText(fact)} (${why})`];
  }
  if (c.$ === "Not") return [`${pad}${a}: not`, ...explainCond(ir, c.c, quest, world, depth + 1)];
  const word = c.$ === "All" ? "all of" : "any of";
  const decided = c.$ === "All" ? "no" : "yes";
  const note = a === decided ? ` (one is ${decided})` : a === "unknown" ? " (none decides it and one is unknown)" : "";
  return [`${pad}${a}: ${word}${note}`, ...explainCond(ir, c.a, quest, world, depth + 1), ...explainCond(ir, c.b, quest, world, depth + 1)];
}

/**
 * Explains the `when` of a named part (a step, a road or a trigger), or of every part that has one when `path` is
 * null. A gate opens only on yes; unknown never opens it.
 */
export function explain(ir: IrPackage, path: string | null, world: World): string[] {
  const out: string[] = [];
  const questOf = (p: string): IrQuest | null => ir.quests.find((q) => p === q.path || p.startsWith(`${q.path}/`)) ?? null;
  const one = (p: string, when: number | null): void => {
    if (when === null) {
      if (path !== null) out.push(`${p}: no \`when\`; it is always yes`);
      return;
    }
    const cond = ir.conds[when]?.cond;
    if (cond === undefined) return;
    const quest = questOf(p);
    const a = answer(ir, when, quest, world);
    out.push(`${p}: ${a}${a === "yes" ? "" : ", so the gate stays shut"}`, ...explainCond(ir, cond, quest, world, 1));
  };
  const parts = path === null ? Object.keys(ir.parts) : [path];
  for (const p of parts) {
    const part = ir.parts[p];
    if (part === undefined) {
      out.push(`${p}: no such part in ${ir.name}`);
      continue;
    }
    if (part.table === "steps") one(p, ir.steps[part.id]?.when ?? null);
    else if (part.table === "endings") one(p, ir.endings[part.id]?.when ?? null);
    else if (part.table === "triggers") one(p, ir.triggers[part.id]?.when ?? null);
    else if (path !== null) out.push(`${p}: a ${part.table.slice(0, -1)} has no \`when\``);
  }
  return out;
}
