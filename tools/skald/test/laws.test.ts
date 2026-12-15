// P2 (#1722): the checker's laws. Each check is failed by a seeded change to a sample, with a message that says
// what is wrong and where.
import { describe, expect, test } from "bun:test";
import { compile, type Compiled } from "../src/core/compile.ts";
import type { IrPackage } from "../src/core/ir.ts";
import { consistent, coverage, disjoint, normalForm, witness } from "../src/core/laws.ts";
import { realm } from "../src/vocab/realm.ts";

const read = (name: string): Promise<string> => Bun.file(new URL(`../${name}`, import.meta.url)).text();
const heirlooms = await read("samples/heirlooms.skald");
const recovery = await read("packages/recovery.skald");
const conds = await read("samples/conds.skald");

function build(source: string): Compiled {
  return compile(source, [realm]);
}

function pkg(source: string): IrPackage {
  const c = build(source);
  if (c.ir?.$ !== "package") throw new Error(JSON.stringify(c.diagnostics));
  return c.ir;
}

function errors(source: string): string[] {
  return build(source).diagnostics.filter((d) => d.severity === "error").map((d) => `${d.line}: ${d.message}`);
}

/** The sample with one piece of text swapped; fails the test if the piece is not there. */
function swap(source: string, from: string, to: string): string {
  expect(source).toContain(from);
  return source.replace(from, to);
}

describe("the samples and the pack's packages pass every law", () => {
  test("no diagnostics", async () => {
    for (const source of [heirlooms, recovery, conds, await read("samples/delve.skald"), await read("packages/seasons.skald")]) {
      expect(build(source).diagnostics.filter((d) => d.severity === "error")).toEqual([]);
    }
  });
});

describe("L4: every run ends", () => {
  test("a quest that never lapses", () => {
    expect(errors(heirlooms.replace("  lapse after 12d\n\nquest taken", "\nquest taken"))).toEqual([
      "4: quest `lost_heirloom` never lapses: add `lapse after <duration>`, so a run nobody finishes still ends",
    ]);
  });

  test("a quest with no beat, and with eight", () => {
    const none = heirlooms.replace(/  beat setup\n    cue letter[^\n]*\n    goal talk patron\n  beat complication\n    goal read site when cast site\n    goal reach place\n    goal recover prize\n/, "");
    expect(errors(none)).toContain("4: quest `lost_heirloom` has 0 beat(s); a quest has 1 to 7");
    const many = swap(heirlooms, "  beat complication\n    goal find rival\n", [1, 2, 3, 4, 5, 6, 7].map((n) => `  beat b${n}\n    goal find rival\n`).join(""));
    expect(errors(many)).toContain("32: quest `taken_heirloom` has 8 beat(s); a quest has 1 to 7");
  });

  test("a beat with nothing to do", () => {
    expect(errors(swap(heirlooms, "  beat complication\n    goal find rival\n", "  beat complication\n    cue talk rival story.taunt rival\n"))).toEqual([
      "40: beat `complication` has no goal, so nothing a player does ends it",
    ]);
  });
});

describe("L5 and the static Checks: roads", () => {
  test("a road decided by a goal that may not be asked", () => {
    expect(errors(swap(heirlooms, "      goal recover prize\n      deed ARTIFACT_KEPT", "      goal recover prize when cast site\n      deed ARTIFACT_KEPT"))).toEqual([
      "26: road `keep` is decided by `goal recover prize`, which has a `when`: the last goal of a road is always asked",
    ]);
  });

  test("two roads ending by one verb, in the tenor where both are open", () => {
    const bad = swap(recovery, "      goal recover prize\n      goal reach rest\n", "      goal reach rest\n      goal recover prize\n");
    expect(errors(bad)).toEqual([
      "33: in tenor `duty`, quest `lost`: roads `keep` and `lay` both end by `recover`; each road ends by a different verb",
      "33: in tenor `faith`, quest `lost`: roads `keep` and `lay` both end by `recover`; each road ends by a different verb",
    ]);
  });

  test("every road by one approach", () => {
    const bad = swap(heirlooms, "      goal talk rival\n      goal deliver rival ENVOY_OFFER\n", "      goal slay rival\n");
    expect(errors(swap(bad, "      goal reach place\n      goal take prize\n", "      goal defend place\n"))).toEqual([
      "32: quest `taken_heirloom`: every road ends by FORCE; the roads need two approaches between them",
    ]);
  });

  test("a road for a tenor in a quest that declares none", () => {
    expect(errors(swap(heirlooms, "    road keep\n", "    road keep for greed\n"))).toContain(
      "25: road `keep` opens only `for greed`, but quest `lost_heirloom` declares no tenor, so it never opens",
    );
  });

  test("a road with a `when` does not count toward the two always offered", () => {
    expect(errors(swap(heirlooms, "    road keep\n", "    road keep when cast site\n"))).toContain(
      "4: quest `lost_heirloom` has 1 road(s) that are always offered; two roads must have no `when`, so the choice is never empty",
    );
    // In the Recovery package the price road has a `when`, and debt still has return and keep.
    expect(errors(swap(recovery, "    road keep for greed debt faith duty\n", "    road keep for greed faith duty\n"))).toEqual([
      "4: in tenor `debt`, quest `lost` leaves 1 road(s) open; every tenor needs two",
      "4: in tenor `debt`, quest `lost`: every road ends by WORD; the roads need two approaches between them",
    ]);
  });

  test("goals name a target in the cast, and what they carry", () => {
    expect(errors(swap(heirlooms, "goal deliver patron HEIRLOOM prize", "goal deliver patron"))[0]).toBe(
      "20: `deliver` moves something: write `goal deliver <role> <carry> [role]`, a carry being one of: HEIRLOOM, PERSON, PETITION, ENVOY_OFFER, WEREGILD, RELIEF, LEVY, PROOF, WARNING",
    );
    expect(errors(swap(heirlooms, "goal deliver patron HEIRLOOM prize", "goal deliver patron CAKE prize"))[0]).toStartWith("20: `CAKE` is nothing `deliver` can carry");
    expect(errors(swap(heirlooms, "    goal find rival\n", "    goal find rival PROOF\n"))).toEqual(["41: `find` carries nothing: write `goal find <role>`"]);
    expect(errors(swap(heirlooms, "    goal find rival\n", "    goal find stranger\n"))).toEqual(["41: `goal find stranger`: `stranger` is no role in the cast of `taken_heirloom`"]);
  });
});

describe("L10: disjoint conditions", () => {
  const ir = pkg(conds);
  const cond = (name: string): IrPackage["conds"][number]["cond"] => {
    const t = ir.triggers.find((x) => x.name === name);
    const c = t?.when === null || t === undefined ? undefined : ir.conds[t.when]?.cond;
    if (c === undefined) throw new Error(name);
    return c;
  };

  test("numbers on one fact are one number", () => {
    // plain: fed < 600. nested: (player and fed >= 600) or not near, and population > 40.
    expect(disjoint(ir.facts, cond("plain"), cond("nested"))).toBe(false);
    expect(witness(ir.facts, cond("plain"), cond("nested"))).toContain("town.fed town < 600 = yes");
    const fed = (cmp: string, value: string): number => ir.facts.findIndex((f) => f.words[0] === "town.fed" && f.cmp === cmp && f.value === value);
    expect(consistent(ir.facts, [[fed("<", "600"), true], [fed(">=", "600"), true]])).toBe(false);
    expect(consistent(ir.facts, [[fed("<", "600"), false], [fed(">=", "600"), false]])).toBe(false);
    expect(consistent(ir.facts, [[fed("<", "600"), true], [fed(">=", "600"), false]])).toBe(true);
    expect(disjoint(ir.facts, { $: "Fact", id: fed("<", "600") }, { $: "Fact", id: fed(">=", "600") })).toBe(true);
  });

  test("a condition and its negation are disjoint; a condition and itself are not", () => {
    const c = cond("gated");
    expect(disjoint(ir.facts, c, { $: "Not", c })).toBe(true);
    expect(disjoint(ir.facts, c, c)).toBe(false);
  });

  test("two triggers that tell one thing on one event must be disjoint", () => {
    const twice = `${heirlooms}\ntrigger lean_year on season.turn\n  when town.fed town < 500\n  limit town 1 per year\n  cue rumour town rumour.bad_harvest town\n`;
    const [message] = errors(twice);
    expect(message).toStartWith("64: triggers `bad_harvest` (line 58) and `lean_year` both play `cue rumour town rumour.bad_harvest town` on `season.turn` and can fire together (both fire when ");
    const apart = twice.replace("when town.fed town < 500", "when town.fed town >= 600");
    expect(errors(apart)).toEqual([]);
  });

  test("a limit counts over a period the language has", () => {
    expect(errors(swap(heirlooms, "limit town 1 per year", "limit town 1 per fortnight"))).toEqual([
      "58: trigger `bad_harvest`: `fortnight` is no period; a limit is per one of: day, week, season, year, ever",
    ]);
  });
});

describe("V10: no two quests tell the same flow and roads", () => {
  const copy = heirlooms.slice(heirlooms.indexOf("quest taken_heirloom"), heirlooms.indexOf("trigger bad_harvest")).replace("taken_heirloom", "stolen_heirloom");
  const twice = `${heirlooms}\n${copy}`;

  test("a copy under another name is an error", () => {
    expect(errors(twice)).toEqual([
      "64: quest `stolen_heirloom` has the same beats and roads as `taken_heirloom` (line 32); change what is done, or say `variant of taken_heirloom` and give it another tone and tenor",
    ]);
    expect(normalForm(pkg(heirlooms), pkg(heirlooms).quests[0] as IrPackage["quests"][number])).not.toContain(" patron");
  });

  test("a declared variant must differ in tone and in tenor", () => {
    const same = twice.replace("quest stolen_heirloom on lead HEIRLOOM_TAKEN\n", "quest stolen_heirloom on lead HEIRLOOM_TAKEN\n  variant of taken_heirloom\n");
    expect(errors(same)).toEqual(["64: quest `stolen_heirloom` is a variant of `taken_heirloom` but plays the same tones; a variant differs in tone and in tenor"]);
    const told = same.replace("  variant of taken_heirloom\n", "  tone grim\n  tenor revenge\n  variant of taken_heirloom\n");
    expect(errors(told)).toEqual([]);
    expect(errors(told.replace("variant of taken_heirloom", "variant of nobody"))[0]).toBe("64: quest `stolen_heirloom` is a `variant of nobody`, which is no quest of this package");
  });
});

describe("the coverage report", () => {
  test("shows what is played and what nobody plays", () => {
    const report = coverage([pkg(recovery)], [realm]);
    expect(report).toContain("lead HEIRLOOM_LOST");
    expect(report).toContain("nobody plays tone: farce");
    expect(report).toContain("nobody plays tenor: ambition, truth");
    const grim = pkg(swap(recovery, "  tone tender eerie wry bitter grim hopeful grand\n", "  tone grim\n"));
    expect(coverage([grim], [realm])).toContain("every `lead HEIRLOOM_LOST` is grim");
  });
});
