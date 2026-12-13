// The pack's key rules under L10 (docs/quest-script.md P2, #1722): two bindings on one key are apart when their
// rules' conditions are disjoint. `pack/tools/keybinds/keybinds.py` used to prove that with a hand-written copy of
// Java's `KeyCondition.disjoint`; now this file lowers each rule's `when` into the IR's condition algebra, sweeps
// every moment a player can be in with Curve's `ir:eval`, and writes the verdicts to a table the Python reads
// (`pack/tools/keybinds/disjoint.json`). The Python has no proof of its own, and needs no Bun: the table carries
// the hash of the rule files it was made from, and a stale table fails the check.
import { createHash } from "node:crypto";
import { readdirSync, readFileSync } from "node:fs";
import curve, { type CurveCond } from "../curve/skald.mjs";
import { factsOf, factTable } from "./core/check.ts";

export const RULES_DIR = "../../mods/exile-core/src/main/resources/assets/exile_core/exile_keys";
export const TABLE = "../../pack/tools/keybinds/disjoint.json";

/** Past this many atoms in two rules together the answer is the safe one: not known disjoint. */
const SWEEP_LIMIT = 16;
const HANDS = ["MAIN", "OFF"] as const;
const SLOTS = ["HEAD", "CHEST", "LEGS", "FEET"] as const;

/** A rule's `when`, as the game's `exile_keys/*.json` writes it. */
export type When = { readonly [key: string]: unknown };

/**
 * One thing a moment answers yes or no. `group` is what can be only one thing at a time (a hand, an armour slot,
 * the vehicle ridden) with the id pattern asked of it; a flag has no group.
 */
export interface Atom {
  readonly kind: "hold" | "wear" | "ride" | "airborne" | "falling" | "screen" | "held";
  readonly group: string | null;
  readonly pattern: string | null;
}

/** The atoms of the rules being compared; an atom's place is its fact id. */
export class Atoms {
  readonly list: Atom[] = [];
  private readonly ids = new Map<string, number>();

  fact(kind: Atom["kind"], group: string | null = null, pattern: string | null = null): CurveCond {
    const key = `${kind}|${group ?? ""}|${pattern ?? ""}`;
    let id = this.ids.get(key);
    if (id === undefined) {
      id = this.list.length;
      this.ids.set(key, id);
      this.list.push({ kind, group, pattern });
    }
    return { $: "Fact", id };
  }
}

function fold(op: "All" | "Any", parts: CurveCond[], what: string): CurveCond {
  const [first, ...rest] = parts;
  if (first === undefined) throw new Error(`an empty ${what} in a key rule`);
  return rest.reduce<CurveCond>((a, b) => ({ $: op, a, b }), first);
}

function strings(v: unknown, what: string): string[] {
  if (!Array.isArray(v) || v.length === 0 || !v.every((x) => typeof x === "string")) throw new Error(`\`${what}\` takes a list of ids`);
  return v as string[];
}

/** A flag written `true` or `false`. */
function flag(v: unknown, c: CurveCond): CurveCond {
  return v === false ? { $: "Not", c } : c;
}

/**
 * A rule's `when` in the IR's algebra, as `KeyRuleLoader` reads it: the keys of one object all hold; `holding`
 * and `wearing` list ids, any of which will do, in the hand or slot the object names (either hand, any slot when
 * it names none); `riding` is a list of vehicles, or true or false for any vehicle at all.
 */
export function lower(when: When, atoms: Atoms): CurveCond {
  const parts: CurveCond[] = [];
  for (const [k, v] of Object.entries(when)) {
    if (k === "holding") {
      const hand = String(when["hand"] ?? "either").toUpperCase();
      const hands = hand === "EITHER" ? HANDS : HANDS.filter((h) => h === hand);
      if (hands.length === 0) throw new Error(`unknown hand '${hand}' in a key rule`);
      parts.push(fold("Any", hands.flatMap((h) => strings(v, k).map((id) => atoms.fact("hold", h, id))), k));
    } else if (k === "wearing") {
      const slot = String(when["slot"] ?? "any").toUpperCase();
      const slots = slot === "ANY" ? SLOTS : SLOTS.filter((s) => s === slot);
      if (slots.length === 0) throw new Error(`unknown slot '${slot}' in a key rule`);
      parts.push(fold("Any", slots.flatMap((s) => strings(v, k).map((id) => atoms.fact("wear", s, id))), k));
    } else if (k === "riding") {
      if (typeof v === "boolean") parts.push(flag(v, atoms.fact("ride", "ride", "*")));
      else parts.push(fold("Any", strings(v, k).map((id) => atoms.fact("ride", "ride", id)), k));
    } else if (k === "airborne" || k === "falling" || k === "screen") {
      parts.push(flag(v, atoms.fact(k)));
    } else if (k === "held") {
      parts.push(atoms.fact("held", null, String(v)));
    } else if (k === "not") {
      parts.push({ $: "Not", c: lower(v as When, atoms) });
    } else if (k === "all" || k === "any") {
      if (!Array.isArray(v)) throw new Error(`\`${k}\` takes a list of conditions`);
      parts.push(fold(k === "all" ? "All" : "Any", v.map((c) => lower(c as When, atoms)), k));
    } else if (k !== "hand" && k !== "slot") {
      throw new Error(`unknown condition '${k}' in a key rule`);
    }
  }
  return fold("All", parts, "condition");
}

/** The namespace when it is written out in full, else null (`IdPattern.namespace`). */
function namespace(entry: string): string | null {
  const colon = entry.indexOf(":");
  if (colon < 0) return null;
  const ns = entry.slice(0, colon);
  return ns.includes("*") ? null : ns;
}

/**
 * Nothing can match both entries (`IdPattern.disjointFrom`, one pair): two different literal ids, or two entries
 * whose namespaces are written out and differ. A tag might hold anything.
 */
export function entriesApart(a: string, b: string): boolean {
  if (a.startsWith("#") || b.startsWith("#")) return false;
  if (!a.includes("*") && !b.includes("*")) return a !== b;
  const na = namespace(a);
  const nb = namespace(b);
  return na !== null && nb !== null && na !== nb;
}

/** Whatever matches `a` matches `b` too: `b` is every id, or `a` is a literal id that the glob `b` takes. */
export function entryWithin(a: string, b: string): boolean {
  if (b === "*") return true;
  if (a.startsWith("#") || b.startsWith("#") || a.includes("*")) return false;
  const re = new RegExp(`^${b.split("*").map((s) => s.replace(/[.+?^${}()|[\]\\]/g, "\\$&")).join(".*")}$`);
  return re.test(a);
}

/**
 * Whether a player can be in a moment that answers the atoms this way. What the IR does not say is said here: a
 * hand, a slot and a saddle each hold one thing, so two patterns nothing matches both of cannot both be yes there;
 * a thing that matches a pattern matches every wider one; and nobody falls with their feet on the ground.
 */
export function possible(atoms: readonly Atom[], answers: ReadonlyArray<readonly [number, boolean]>): boolean {
  const known = answers.map(([id, yes]) => ({ atom: atoms[id], yes }));
  for (const a of known) {
    if (a.atom === undefined) continue;
    if (a.atom.kind === "falling" && a.yes && known.some((b) => b.atom?.kind === "airborne" && !b.yes)) return false;
    if (!a.yes || a.atom.group === null || a.atom.pattern === null) continue;
    for (const b of known) {
      if (b === a || b.atom === undefined || b.atom.kind !== a.atom.kind || b.atom.group !== a.atom.group || b.atom.pattern === null) continue;
      if (b.yes && entriesApart(a.atom.pattern, b.atom.pattern)) return false;
      if (!b.yes && entryWithin(a.atom.pattern, b.atom.pattern)) return false;
    }
  }
  return true;
}

/**
 * L10 for two key rules: true only when no possible moment makes both conditions yes. It errs to false, as
 * `KeyCondition.disjoint` does: past the sweep limit the answer is "might overlap".
 */
export function apart(atoms: readonly Atom[], a: CurveCond, b: CurveCond): boolean {
  const ids = factsOf(b, factsOf(a));
  if (ids.length > SWEEP_LIMIT) return false;
  for (let mask = 0; mask < 2 ** ids.length; mask++) {
    const answers = ids.map((id, i) => [id, ((mask >> i) & 1) === 1] as const);
    if (!possible(atoms, answers)) continue;
    const table = factTable(answers);
    if (curve["ir:eval"](a, table).$ === "Yes" && curve["ir:eval"](b, table).$ === "Yes") return false;
  }
  return true;
}

/** Whether two `when`s can never hold at once. A rule with no `when` always applies, so it is apart from nothing. */
export function whensApart(a: When | undefined, b: When | undefined): boolean {
  if (a === undefined || b === undefined) return false;
  const atoms = new Atoms();
  return apart(atoms.list, lower(a, atoms), lower(b, atoms));
}

export interface RuleFile {
  readonly name: string;
  readonly text: string;
}

export interface DisjointTable {
  readonly _doc: string;
  /** SHA-256 of the rule files the table was made from: each file's name, a NUL, its bytes, a NUL, in name order. */
  readonly rules: string;
  readonly count: number;
  /** Pairs of rules, by their place in the files read in name order, whose conditions can never hold at once. */
  readonly disjoint: Array<[number, number]>;
}

const DOC =
  "Which key rules can never apply at once (L10, docs/quest-script.md). Written by `bun src/cli.ts keys` in tools/skald from Exile Core's exile_keys/*.json; keybinds.py reads it and proves nothing itself. Do not edit: after changing a rule file, run that command again (keybinds.py fails on a table whose `rules` hash is not the files').";

export function rulesHash(files: readonly RuleFile[]): string {
  const h = createHash("sha256");
  for (const f of [...files].sort((a, b) => (a.name < b.name ? -1 : a.name > b.name ? 1 : 0))) {
    h.update(f.name, "utf8").update("\0").update(f.text, "utf8").update("\0");
  }
  return h.digest("hex");
}

export function table(files: readonly RuleFile[]): DisjointTable {
  const sorted = [...files].sort((a, b) => (a.name < b.name ? -1 : a.name > b.name ? 1 : 0));
  const whens = sorted.flatMap((f) => (JSON.parse(f.text) as { rules: Array<{ when?: When }> }).rules.map((r) => r.when));
  const disjoint: Array<[number, number]> = [];
  for (let i = 0; i < whens.length; i++) {
    for (let j = i + 1; j < whens.length; j++) {
      if (whensApart(whens[i], whens[j])) disjoint.push([i, j]);
    }
  }
  return { _doc: DOC, rules: rulesHash(sorted), count: whens.length, disjoint };
}

/** One pair a line, so a changed rule shows as a few changed lines. */
export function tableText(t: DisjointTable): string {
  const pairs = t.disjoint.map(([i, j]) => `    [${i}, ${j}]`).join(",\n");
  return `{\n  "_doc": ${JSON.stringify(t._doc)},\n  "rules": "${t.rules}",\n  "count": ${t.count},\n  "disjoint": [\n${pairs}\n  ]\n}\n`;
}

export function ruleFiles(): RuleFile[] {
  const dir = new URL(`${RULES_DIR}/`, new URL("../", import.meta.url));
  return readdirSync(dir)
    .filter((n) => n.endsWith(".json"))
    .sort()
    .map((name) => ({ name, text: readFileSync(new URL(name, dir), "utf8") }));
}

/** Writes the table, or with `check` only says whether the one on disk is the one the rules give. */
export async function writeTable(check: boolean): Promise<boolean> {
  const text = tableText(table(ruleFiles()));
  const file = Bun.file(new URL(TABLE, new URL("../", import.meta.url)));
  const current = (await file.exists()) ? await file.text() : "";
  if (current === text) return true;
  if (!check) await Bun.write(file, text);
  return false;
}
