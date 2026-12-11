import { describe, expect, test } from "bun:test";
import curve, { type CurveCond, type CurveOver } from "../curve/skald.mjs";
import { requires } from "../src/core/check.ts";
import { compile, hasErrors, type Compiled } from "../src/core/compile.ts";
import type { IrPackage, IrPatch } from "../src/core/ir.ts";
import { days } from "../src/core/parse.ts";
import { realm } from "../src/vocab/realm.ts";

const sample = await Bun.file(new URL("../samples/heirlooms.skald", import.meta.url)).text();
const patchText = await Bun.file(new URL("../samples/frostmarch.patch.skald", import.meta.url)).text();
const delve = await Bun.file(new URL("../samples/delve.skald", import.meta.url)).text();

function build(source: string): Compiled {
  return compile(source, [realm]);
}

function pkg(source: string): IrPackage {
  const c = build(source);
  if (c.ir?.$ !== "package") throw new Error(`not a package: ${JSON.stringify(c.diagnostics)}`);
  return c.ir;
}

/** The messages for a source, as `line: message`. */
function errors(source: string): string[] {
  return build(source).diagnostics.filter((d) => d.severity === "error").map((d) => `${d.line}: ${d.message}`);
}

describe("the sample (docs/quest-script.md)", () => {
  const c = build(sample);
  const ir = pkg(sample);

  test("compiles with no diagnostics", () => {
    expect(c.diagnostics).toEqual([]);
    expect(hasErrors(c)).toBe(false);
  });

  test("lowers to flat tables", () => {
    expect(ir.quests.map((q) => q.name)).toEqual(["lost_heirloom", "taken_heirloom"]);
    expect(ir.endings.map((e) => e.path)).toEqual([
      "lost_heirloom/return", "lost_heirloom/keep", "taken_heirloom/steal", "taken_heirloom/ransom",
    ]);
    expect(ir.quests[0]?.lapseDays).toBe(12);
    expect(ir.quests[0]?.cast.filter((r) => r.optional).map((r) => r.name)).toEqual(["home", "site"]);
    expect(ir.triggers[0]?.limit).toEqual({ scope: "town", count: 1, per: "year" });
  });

  test("the flow is the beats, then a choice over the endings, and Curve counts two endings", () => {
    const q = ir.quests[0];
    expect(q?.flow).toEqual({
      $: "Beat", id: 0, next: { $: "Beat", id: 1, next: { $: "Choice", left: { $: "Ending", id: 0 }, right: { $: "Ending", id: 1 } } },
    });
    for (const quest of ir.quests) expect(curve["ir:ends"](quest.flow)).toBe(2);
  });

  test("the trigger's two `when` lines are one condition, interned facts and all", () => {
    const t = ir.triggers[0];
    const cond = t?.when === null || t === undefined ? undefined : ir.conds[t.when]?.cond;
    expect(cond).toEqual({ $: "All", a: { $: "Fact", id: 2 }, b: { $: "Not", c: { $: "Fact", id: 3 } } });
    expect(ir.facts[2]).toEqual({ id: 2, words: ["unrest", "town"], cmp: ">=", value: "60" });
  });

  test("the gate opens only on yes: unknown keeps it shut", () => {
    const t = ir.triggers[0];
    const cond = ir.conds[t?.when ?? -1]?.cond;
    if (cond === undefined) throw new Error("no condition");
    const known = (unrest: "Yes" | "No" | "Dunno", failed: "Yes" | "No" | "Dunno") =>
      curve["ir:eval"](cond, { $: "Known", id: 2, v: { $: unrest }, rest: { $: "Known", id: 3, v: { $: failed }, rest: { $: "End" } } }).$;
    expect(known("Yes", "No")).toBe("Yes");
    expect(known("Yes", "Yes")).toBe("No");
    expect(known("Yes", "Dunno")).toBe("Dunno");
    expect(known("No", "Dunno")).toBe("No");
  });

  test("the content hash ignores comments, blank lines and alignment", () => {
    const reflowed = sample.replace("role prize  lead.prize", "role prize lead.prize").replace("use exile.realm", "use exile.realm\n\n# a comment");
    const again = pkg(reflowed);
    expect(again.hash).toBe(ir.hash);
    expect(pkg(sample.replace("lapse after 12d", "lapse after 13d")).hash).not.toBe(ir.hash);
  });
});

describe("the frostmarch patch", () => {
  const c = build(patchText);
  const base = pkg(sample);
  const patch = c.ir as IrPatch;

  test("parses into ops against the package", () => {
    expect(c.diagnostics).toEqual([]);
    expect(patch.$).toBe("patch");
    expect(patch.context).toEqual({ kind: "culture", value: "frostmarch" });
    expect(patch.ops.map((o) => o.op)).toEqual(["set", "set", "disable"]);
  });

  test("every op names a part the package has (its last word is the field)", () => {
    for (const op of patch.ops) {
      const part = op.op === "set" ? op.path.split("/").slice(0, -1).join("/") : op.path;
      expect(base.parts[part]).toBeDefined();
    }
  });

  test("Curve's overlay lookup resolves the lapse: 12 days becomes 30", () => {
    const keys = Object.keys(base.parts);
    const key = (path: string) => keys.indexOf(path);
    const op = patch.ops.find((o) => o.path === "lost_heirloom/lapse/after");
    const over: CurveOver = { $: "Set", k: key("lost_heirloom/lapse"), v: days(op?.value ?? "", 0), rest: { $: "Base0" } };
    expect(curve["ir:patch_ask"](over, base.quests[0]?.lapseDays ?? 0, key("lost_heirloom/lapse"))).toBe(30);
    expect(curve["ir:patch_ask"](over, 12, key("taken_heirloom/lapse"))).toBe(12);
  });
});

describe("checks", () => {
  test("a quest with one road reaches one ending", () => {
    const oneRoad = sample.replace(/    road keep\n(      .*\n)+/, "");
    expect(errors(oneRoad)).toEqual(["4: quest `lost_heirloom` reaches 1 ending(s); a quest needs `choose` with two roads or more"]);
  });

  test("an optional role needs `when cast`, and `not cast` or `any` does not guard it", () => {
    expect(errors(sample.replace("goal read site when cast site", "goal read site"))).toEqual([
      "15: `site` is an optional role: add `when cast site` to use it here",
    ]);
    expect(errors(sample.replace("when cast site", "when not cast site"))).toHaveLength(1);
    const site: CurveCond = { $: "Fact", id: 0 };
    const other: CurveCond = { $: "Fact", id: 1 };
    expect(requires({ $: "All", a: site, b: other }, 0)).toBe(true);
    expect(requires({ $: "Any", a: site, b: other }, 0)).toBe(false);
    expect(requires({ $: "Not", c: { $: "Not", c: site } }, 0)).toBe(true);
    expect(errors(sample.replace("when cast home", "when cast nobody"))).toContain("22: `cast nobody` names no role in the cast");
  });

  test("a condition that can never be yes is an error", () => {
    const never = sample.replace("  when harvest_failed town is no\n", "  when harvest_failed town is no\n  when harvest_failed town is yes\n");
    expect(errors(never)).toEqual(["59: this condition can never be yes, whatever the facts"]);
  });

  test("a trigger needs a limit", () => {
    expect(errors(sample.replace("  limit town 1 per year\n", ""))).toEqual([
      "58: trigger `bad_harvest` needs a limit (`limit once` or `limit <count> per <period>`)",
    ]);
  });

  test("every tenor leaves two roads, and a road names only declared tenors", () => {
    const withTenors = sample
      .replace("quest lost_heirloom on lead HEIRLOOM_LOST\n", "quest lost_heirloom on lead HEIRLOOM_LOST\n  tone tender wry\n  tenor greed duty\n")
      .replace("    road keep\n", "    road keep for greed fame\n");
    expect(errors(withTenors)).toEqual([
      "4: in tenor `duty`, quest `lost_heirloom` leaves 1 road(s) open; every tenor needs two",
      "27: road `keep` is for tenor `fame`, which `lost_heirloom` does not declare",
    ]);
  });

  test("syntax errors point at their line", () => {
    expect(errors(sample.replace("  lapse after 12d\n", "  lapse after soon\n"))).toEqual(["30: `soon` is not a duration like 12d or 2w"]);
    expect(errors(sample.replace("    road keep\n", "   road keep\n"))).toEqual(["25: indentation must be a multiple of 2 spaces"]);
    expect(errors(sample.replace("      heirloom prize\n", "      xp 100\n"))[0]).toStartWith("28: `xp` is not allowed here");
    expect(errors(sample.replace("use exile.realm", "use exile.nowhere"))).toEqual(["1: no vocabulary `exile.nowhere` is known"]);
  });
});

describe("dialogue tags (#2121)", () => {
  test("the delve sample keys a line off `player.tag` and compiles clean", () => {
    expect(build(delve).diagnostics).toEqual([]);
    expect(pkg(delve).facts.find((f) => f.words[0] === "player.tag")?.words).toEqual(["player.tag", "undying|faithful"]);
  });

  test("a tag gate must name tags the table has, in TagGate's form", () => {
    expect(errors(delve.replace("player.tag undying|faithful", "player.tag undying|wizardly"))).toEqual([
      "21: `wizardly` is no dialogue tag (exile/characters/dialogue_tags.json)",
    ]);
    expect(errors(delve.replace("player.tag undying|faithful", "player.tag soldier !notorious"))).toEqual([]);
    expect(errors(delve.replace("player.tag undying|faithful", "player.tag Soldier"))[0]).toStartWith("21: `Soldier` is not a tag gate term");
    expect(errors(delve.replace("player.tag undying|faithful", "player.tag")))
      .toEqual(["21: write `player.tag <gate>`, as `player.tag soldier` or `player.tag mage|zealot !notorious`"]);
  });
});

describe("exile.realm vocabulary (#2391)", () => {
  const rulesDir = new URL("../../../libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/story/", import.meta.url);
  const enumNames = async (file: string, header: RegExp): Promise<string[]> => {
    const src = (await Bun.file(new URL(file, rulesDir)).text())
      .replace(/\/\*[\s\S]*?\*\//g, "")
      .replace(/\/\/.*/g, "");
    const m = src.match(header);
    if (!m?.[1]) throw new Error(`could not parse enum in ${file}`);
    const body = m[1].split(";")[0] ?? "";
    return body.replace(/\([^)]*\)/g, "").split(",").map((s) => s.trim()).filter((s) => /^[A-Z][A-Z0-9_]*$/.test(s));
  };

  test("verbs, deeds, tones and tenors match the Java enums in libs/exile-rules", async () => {
    const verbs = (await enumNames("Verb.java", /enum Verb\s*\{([\s\S]*?)\}/)).map((v) => v.toLowerCase());
    const deeds = await enumNames("Deed.java", /enum Kind\s*\{([\s\S]*?)\}/);
    const moods = (await enumNames("Mood.java", /enum Mood\s*\{([\s\S]*?)\}/)).map((m) => m.toLowerCase());
    const tenors = (await enumNames("Tenor.java", /enum Tenor\s*\{([\s\S]*?)\}/)).map((t) => t.toLowerCase());
    expect([...(realm.verbs ?? [])].sort()).toEqual([...verbs].sort());
    expect([...(realm.deeds ?? [])].sort()).toEqual([...deeds].sort());
    expect([...(realm.tones ?? [])].sort()).toEqual([...moods].sort());
    expect([...(realm.tenors ?? [])].sort()).toEqual([...tenors].sort());
    expect(realm.deeds).toContain("DEAD_LAID");
    expect(realm.deeds).toContain("SITE_PLUNDERED");
  });

  test("rejects unknown verbs, deeds, events and role sources in delve scripts", () => {
    expect(errors(delve.replace("goal talk dead", "goal dance dead"))).toEqual(["25: unknown goal verb `dance`"]);
    expect(errors(delve.replace("deed DEAD_LAID dead place", "deed DEAD_FORGOTTEN dead place"))).toEqual(["26: unknown deed `DEAD_FORGOTTEN`"]);
    expect(errors(delve.replace("on delve.entered", "on delve.vanished"))).toEqual(["4: unknown event `delve.vanished` in quest `restless_dead`"]);
    expect(errors(delve.replace("role dead    delve.risen", "role dead    delve.ghost"))).toEqual(["4: unknown role source `delve.ghost` for role `dead`"]);
  });
});

describe("the Curve module's guard", () => {
  test("rejects a value outside its types", () => {
    const bad = { $: "Fact", id: -1 } as unknown as Parameters<(typeof curve)["ir:eval"]>[0];
    expect(() => curve["ir:eval"](bad, { $: "End" })).toThrow();
  });
});
