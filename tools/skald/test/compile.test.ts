import { describe, expect, test } from "bun:test";
import curve, { type CurveCond, type CurveOver } from "../curve/skald.mjs";
import { requires } from "../src/core/check.ts";
import { compile, hasErrors, type Compiled } from "../src/core/compile.ts";
import type { IrPackage, IrPatch } from "../src/core/ir.ts";
import { days } from "../src/core/parse.ts";
import { readVocabulary, VocabularyError } from "../src/core/vocabulary.ts";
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
    expect(ir.facts[2]).toEqual({ id: 2, words: ["town.fed", "town"], cmp: "<", value: "600" });
  });

  test("the gate opens only on yes: unknown keeps it shut", () => {
    const t = ir.triggers[0];
    const cond = ir.conds[t?.when ?? -1]?.cond;
    if (cond === undefined) throw new Error("no condition");
    const known = (hungry: "Yes" | "No" | "Dunno", players: "Yes" | "No" | "Dunno") =>
      curve["ir:eval"](cond, { $: "Known", id: 2, v: { $: hungry }, rest: { $: "Known", id: 3, v: { $: players }, rest: { $: "End" } } }).$;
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
    const never = sample.replace("  when town.player town is no\n", "  when town.player town is no\n  when town.player town is yes\n");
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

  test("every table matches the Java enums in libs/exile-rules (the JUnit twin is SkaldVocabularyTest)", async () => {
    const lower = (names: string[]) => names.map((n) => n.toLowerCase()).sort();
    const sorted = (names: readonly string[]) => [...names].sort();
    expect(sorted(realm.verbs.map((v) => v.name))).toEqual(lower(await enumNames("Verb.java", /enum Verb\s*\{([\s\S]*?)\}/)));
    expect(sorted(realm.deeds)).toEqual((await enumNames("Deed.java", /enum Kind\s*\{([\s\S]*?)\}/)).sort());
    expect(sorted(realm.roles)).toEqual(lower(await enumNames("Role.java", /enum Role\s*\{([\s\S]*?)\}/)));
    expect(sorted(realm.tones)).toEqual(lower(await enumNames("Mood.java", /enum Mood\s*\{([\s\S]*?)\}/)));
    expect(sorted(realm.tenors.map((t) => t.name))).toEqual(lower(await enumNames("Tenor.java", /enum Tenor\s*\{([\s\S]*?)\}/)));
    expect(sorted(realm.tables["leads"] ?? [])).toEqual((await enumNames("Hook.java", /enum Kind\s*\{([\s\S]*?)\}/)).sort());
    expect(sorted(realm.ranks)).toEqual((await enumNames("Reward.java", /enum Rank\s*\{([\s\S]*?)\}/)).sort());
    const rewardTypes = [...(await Bun.file(new URL("Reward.java", rulesDir)).text()).matchAll(/record (\w+)\([^)]*\) implements Reward/g)].map((m) => m[1] ?? "");
    expect([...new Set(realm.rewards.map((r) => r.type))].sort()).toEqual(rewardTypes.sort());
    expect(realm.deeds).toContain("DEAD_LAID");
    expect(realm.deeds).toContain("SITE_PLUNDERED");
  });

  test("a role source `lead.<role>` names a declared role, and every sample is clean", () => {
    for (const source of realm.roleSources.filter((s) => s.startsWith("lead.") && s !== "lead.claim" && s !== "lead.house")) {
      expect(realm.roles).toContain(source.slice("lead.".length));
    }
    expect(build(sample).diagnostics).toEqual([]);
    expect(build(delve).diagnostics).toEqual([]);
  });

  test("rejects unknown verbs, deeds, events and role sources in delve scripts", () => {
    expect(errors(delve.replace("goal talk dead", "goal dance dead"))).toEqual(["25: unknown goal verb `dance`"]);
    expect(errors(delve.replace("deed DEAD_LAID dead place", "deed DEAD_FORGOTTEN dead place"))).toEqual(["26: unknown deed `DEAD_FORGOTTEN`"]);
    expect(errors(delve.replace("on delve.entered", "on delve.vanished"))).toEqual(["4: unknown event `delve.vanished` in quest `restless_dead`"]);
    expect(errors(delve.replace("role dead    delve.risen", "role dead    delve.ghost"))).toEqual(["4: unknown role source `delve.ghost` for role `dead`"]);
  });
});

describe("resolve (#1970): every word a package takes from its vocabulary", () => {
  test("an event, and the word it takes", () => {
    expect(errors(sample.replace("on lead HEIRLOOM_LOST", "on lead HEIRLOOM_MISLAID"))).toEqual([
      "4: `HEIRLOOM_MISLAID` is none of the leads event `lead` takes, in quest `lost_heirloom`",
    ]);
    expect(errors(sample.replace("on lead HEIRLOOM_LOST", "on lead"))).toEqual(["4: event `lead` takes one of its leads after it in quest `lost_heirloom`"]);
    expect(errors(sample.replace("on season.turn", "on season.turn early"))).toEqual([
      "58: event `season.turn` takes no word after it, found `early` in trigger `bad_harvest`",
    ]);
    expect(errors(sample.replace("on season.turn", "on harvest.home"))).toEqual(["58: unknown event `harvest.home` in trigger `bad_harvest`"]);
  });

  test("a cue kind", () => {
    expect(errors(sample.replace("cue letter patron", "cue telegram patron"))).toEqual([
      "12: unknown cue `telegram`; a cue is one of: letter, talk, rumour, journal, scene, pin, sound",
    ]);
    expect(errors(sample.replace("cue rumour town rumour.bad_harvest town", "cue rumour town"))).toEqual(["62: write `cue rumour <to> <text key> [roles...]`"]);
  });

  test("a deed and its arguments", () => {
    expect(errors(sample.replace("deed ARTIFACT_KEPT prize", "deed ARTIFACT_SOLD prize"))).toEqual(["27: unknown deed `ARTIFACT_SOLD`"]);
    expect(errors(sample.replace("deed ARTIFACT_KEPT prize", "deed ARTIFACT_KEPT"))).toEqual(["27: write `deed ARTIFACT_KEPT <subject> [object]`"]);
  });

  test("a reward word's arguments and a title's rank", () => {
    expect(errors(sample.replace("      heirloom prize\n", "      heirloom\n"))[0]).toStartWith("28: expected `heirloom <args...>");
    expect(errors(sample.replace("      heirloom prize\n", "      heirloom prize patron\n"))).toEqual(["28: write `heirloom <ref>`, found `heirloom prize patron`"]);
    expect(errors(sample.replace("title CHAMPION patron.house\n    road keep", "title EMPEROR patron.house\n    road keep"))).toEqual([
      "24: `EMPEROR` is no rank; `title` takes one of: FRIEND, WARDEN, CHAMPION, ENVOY, REEVE, LEAD",
    ]);
    expect(errors(sample.replace("      heirloom prize\n", "      place place\n"))).toEqual([]);
  });

  test("a tone and a tenor", () => {
    const toned = (line: string) => sample.replace("quest lost_heirloom on lead HEIRLOOM_LOST\n", `quest lost_heirloom on lead HEIRLOOM_LOST\n${line}\n`);
    expect(errors(toned("  tone jolly"))).toEqual(["4: unknown tone `jolly` in quest `lost_heirloom`"]);
    expect(errors(toned("  tenor spite"))[0]).toBe("4: unknown tenor `spite` in quest `lost_heirloom`");
  });

  test("a fact word, its subjects, and how it answers", () => {
    expect(errors(sample.replace("when town.fed town < 600", "when unrest town >= 60"))).toEqual(["59: unknown fact `unrest`"]);
    expect(errors(sample.replace("when town.fed town < 600", "when town.fed < 600"))).toEqual(["59: write `town.fed <town>`, found `town.fed`"]);
    expect(errors(sample.replace("when town.fed town < 600", "when town.fed town"))).toEqual(["59: `town.fed` is a number: compare it, as `town.fed <town> >= 10`"]);
    expect(errors(sample.replace("when town.fed town < 600", "when town.fed town < plenty"))).toEqual(["59: `town.fed` is compared with a whole number, not `plenty`"]);
    expect(errors(sample.replace("when town.player town is no", "when town.player town = 1"))).toEqual([
      "59: `town.player` answers yes or no: write `town.player <town>` or `town.player <town> is no`",
    ]);
  });
});

describe("the IR files the Java codec reads (#1970, SkaldIrTest)", () => {
  test("are what `skald build` writes for the samples today", async () => {
    for (const [source, name] of [[sample, "heirlooms"], [delve, "delve"], [patchText, "frostmarch.patch"]] as const) {
      const built = `${JSON.stringify(build(source).ir, null, 2)}\n`;
      expect(await Bun.file(new URL(`../samples/${name}.ir.json`, import.meta.url)).text()).toBe(built);
    }
  });
});

describe("the vocabulary file (#1970)", () => {
  const file = async (): Promise<Record<string, unknown>> => JSON.parse(await Bun.file(new URL("../vocab/exile.realm.json", import.meta.url)).text());

  test("reads into the tables the compiler resolves against", async () => {
    const v = readVocabulary(await file(), { tag_gate: () => null });
    expect(v.name).toBe("exile.realm");
    expect(v.events.find((e) => e.name === "lead")?.takes).toBe("leads");
    expect(v.rewards.find((r) => r.word === "title")?.args).toEqual(["rank", "ref"]);
    expect(v.facts.find((f) => f.name === "town.fed")).toEqual({ name: "town.fed", subjects: ["town"], answer: "number" });
  });

  test("a bad file is refused with what is wrong", async () => {
    const bad = async (change: (v: Record<string, unknown>) => void): Promise<string> => {
      const v = await file();
      change(v);
      try {
        readVocabulary(v, { tag_gate: () => null });
      } catch (e) {
        if (e instanceof VocabularyError) return e.message;
        throw e;
      }
      return "read";
    };
    expect(await bad((v) => void (v["schema"] = "skald.vocabulary/9"))).toBe("a vocabulary's `schema` is `skald.vocabulary/0`");
    expect(await bad((v) => void delete v["deeds"])).toBe("vocabulary `exile.realm` needs a list `deeds`");
    expect(await bad((v) => void (v["deeds"] as string[]).push("ARTIFACT_KEPT"))).toBe("deed `ARTIFACT_KEPT` is declared twice");
    expect(await bad((v) => void delete v["leads"])).toBe("vocabulary `exile.realm` needs a list `leads`");
    expect(await bad((v) => void (v["facts"] as object[]).push({ name: "cast", subjects: ["role"], answer: "yesno" }))).toBe(
      "`cast` is the language's own fact; a vocabulary cannot declare it",
    );
    expect(await bad((v) => void (v["facts"] as object[]).push({ name: "moon.full", subjects: [], answer: "gate", rule: "moon" }))).toBe(
      "gate fact `moon.full` names rule `moon`, which the host does not supply",
    );
    expect(await bad((v) => void (v["tenors"] as object[]).push({ name: "spite", tones: ["sour"] }))).toBe("tenor `spite` names tone `sour`, which is not declared");
    expect(await bad((v) => void (v["rewards"] as object[]).push({ word: "xp", type: "Xp", args: ["amount"] }))).toBe(
      "reward `xp`: an argument is `ref` or `rank`, not `amount`",
    );
  });
});

describe("the Curve module's guard", () => {
  test("rejects a value outside its types", () => {
    const bad = { $: "Fact", id: -1 } as unknown as Parameters<(typeof curve)["ir:eval"]>[0];
    expect(() => curve["ir:eval"](bad, { $: "End" })).toThrow();
  });
});
