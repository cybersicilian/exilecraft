// `skald fmt` (#1722): the one canonical spelling of a source file, printed from its syntax tree, so an edit changes
// only the lines it means to. Comments are not kept in the tree, so `fmt` refuses a file that has any.
import type { CondAst, PackageFile, PatchFile, Quest, SourceFile, Step, Trigger } from "./syntax.ts";

function cond(c: CondAst): string {
  if (c.$ === "test") return c.cmp === null ? c.words.join(" ") : `${c.words.join(" ")} ${c.cmp} ${c.value ?? ""}`;
  if (c.$ === "not") return c.c.$ === "test" && c.c.cmp === null ? `${c.c.words.join(" ")} is no` : `not ${cond(c.c)}`;
  throw new Error("a nested condition has no one-line form");
}

/** `when` lines for a trigger: `all` and `any` take their parts indented under them. */
function whenLines(c: CondAst, indent: string): string[] {
  if (c.$ === "all" || c.$ === "any") return [`${indent}when ${c.$}`, ...c.cs.flatMap((x) => whenLines(x, `${indent}  `))];
  return [`${indent}when ${cond(c)}`];
}

function step(s: Step, indent: string): string {
  return `${indent}${s.kind} ${s.args.join(" ")}${s.when === null ? "" : ` when ${cond(s.when)}`}`;
}

function quest(q: Quest): string[] {
  const out = [`quest ${q.name} on ${q.on.join(" ")}`];
  if (q.tones.length > 0) out.push(`  tone ${q.tones.join(" ")}`);
  if (q.tenors.length > 0) out.push(`  tenor ${q.tenors.join(" ")}`);
  if (q.variantOf !== null) out.push(`  variant of ${q.variantOf}`);
  if (q.cast.length > 0) {
    out.push("  cast");
    const wide = Math.max(...q.cast.map((r) => r.name.length));
    for (const r of q.cast) out.push(`    role ${r.name.padEnd(wide)} ${r.source}${r.optional ? " optional" : ""}`);
  }
  for (const b of q.beats) out.push(`  beat ${b.name}`, ...b.steps.map((s) => step(s, "    ")));
  if (q.choose !== null) {
    out.push("  choose");
    for (const r of q.choose.roads) {
      const tenors = r.tenors.length === 0 ? "" : ` for ${r.tenors.join(" ")}`;
      out.push(`    road ${r.name}${tenors}${r.when === null ? "" : ` when ${cond(r.when)}`}`, ...r.steps.map((s) => step(s, "      ")));
    }
  }
  if (q.lapse !== null) out.push(`  lapse after ${q.lapse.text}`);
  return out;
}

function trigger(t: Trigger): string[] {
  const out = [`trigger ${t.name} on ${t.on.join(" ")}`];
  // A trigger's top-level `when` lines are joined by `all`; they print back as the lines they were.
  if (t.when !== null) out.push(...(t.when.$ === "all" ? t.when.cs : [t.when]).flatMap((c) => whenLines(c, "  ")));
  if (t.limit !== null) out.push(t.limit.per === null ? "  limit once" : `  limit ${t.limit.scope === null ? "" : `${t.limit.scope} `}${t.limit.count} per ${t.limit.per}`);
  out.push(...t.steps.map((s) => step(s, "  ")));
  return out;
}

function pkg(f: PackageFile): string {
  const blocks = [[`package ${f.name} ${f.version}`, ...f.uses.map((u) => `use ${u}`)], ...f.quests.map(quest), ...f.triggers.map(trigger)];
  return `${blocks.map((b) => b.join("\n")).join("\n\n")}\n`;
}

function patch(f: PatchFile): string {
  const ops = f.ops.map((o) => (o.op === "set" ? `  set ${o.path} ${o.value ?? ""}` : `  disable ${o.path}`));
  return `${[`patch ${f.target} ${f.version} for ${f.context.kind} ${f.context.value}`, ...ops].join("\n")}\n`;
}

export function format(file: SourceFile): string {
  return file.$ === "package" ? pkg(file) : patch(file);
}

/** Whether the source has a comment line, which the tree does not keep. */
export function hasComments(source: string): boolean {
  return source.split("\n").some((l) => l.trimStart().startsWith("#"));
}
