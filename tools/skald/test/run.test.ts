// P3 to P6 (#1722): the generated files are current, a quest plays through, conditions explain themselves, patches
// commute and conflict, and the text has one spelling.
import { describe, expect, test } from "bun:test";
import { simulate as playRecovery } from "../gen/exile.recovery.ts";
import { fire as fireSeasons } from "../gen/exile.seasons.ts";
import { compile, resolveChecked } from "../src/core/compile.ts";
import { explain } from "../src/core/explain.ts";
import { format } from "../src/core/fmt.ts";
import type { IrPackage, IrPatch } from "../src/core/ir.ts";
import { lower } from "../src/core/lower.ts";
import { parseSource } from "../src/core/parse.ts";
import { applies, diff, resolve, versionFits, type PatchFile } from "../src/core/patch.ts";
import { fire, simulate, type Fired } from "../src/core/sim.ts";
import { compiled, className } from "../src/emit/java.ts";
import { generate, PACKAGES, SAMPLES } from "../src/project.ts";
import { realm } from "../src/vocab/realm.ts";

const read = (name: string): Promise<string> => Bun.file(new URL(`../${name}`, import.meta.url)).text();
const rewards = new Set(realm.rewards.map((r) => r.word));

async function pkg(name: string): Promise<IrPackage> {
  const c = compile(await read(name), [realm]);
  if (c.ir?.$ !== "package") throw new Error(JSON.stringify(c.diagnostics));
  return c.ir;
}

async function patch(name: string): Promise<PatchFile> {
  const c = compile(await read(name), [realm]);
  if (c.ir?.$ !== "patch") throw new Error(name);
  return { file: name, patch: c.ir };
}

function inline(file: string, source: string): PatchFile {
  const c = compile(source, [realm]);
  if (c.ir?.$ !== "patch") throw new Error(file);
  return { file, patch: c.ir as IrPatch };
}

describe("what the repository keeps generated (skald gen)", () => {
  test("the Java classes, TypeScript modules, IR files and vector corpus are current", async () => {
    expect(await generate(true)).toEqual([]);
  });

  test("a condition compiles to a Java expression over Tri", async () => {
    const ir = await pkg("samples/conds.skald");
    const nested = ir.conds[ir.triggers.find((t) => t.name === "nested")?.when ?? -1]?.cond;
    if (nested === undefined) throw new Error("nested");
    expect(compiled(nested)).toBe("f.ask(1).and(f.ask(2)).or(f.ask(3).not()).and(f.ask(4))");
    expect(className("exile.recovery")).toBe("ExileRecovery");
  });
});

describe("simulate (P4)", () => {
  test("the generated module plays Recovery to each road, typed by its quests", () => {
    const cast = { patron: "p1", prize: "a1", place: "l1", rest: "l2", home: "t1" };
    const back = playRecovery("lost", { cast, tenor: "duty" }, [
      { do: "talk", target: "patron" }, { do: "reach", target: "place" }, { do: "recover", target: "prize" }, { do: "deliver", target: "patron" },
    ]);
    expect(back.state).toBe("ended");
    expect(back.road).toBe("return");
    expect(back.log.slice(-4)).toEqual(["deed ARTIFACT_RETURNED a1 p1.house", "reward gain p1.house", "reward title CHAMPION p1.house", "reward coin t1"]);
    const laid = playRecovery("lost", { cast: { ...cast, home: null }, tenor: "grief" }, [
      { do: "talk", target: "patron" }, { do: "reach", target: "place" }, { do: "recover", target: "prize" }, { do: "recover", target: "prize" }, { do: "reach", target: "rest" },
    ]);
    expect(laid.road).toBe("lay");
    // Without a home town there is no coin, and the price road is not offered.
    expect(laid.log).toContain("choice return lay");
  });

  test("a quest nobody finishes lapses, and nothing after it counts", async () => {
    const ir = await pkg("samples/heirlooms.skald");
    const run = simulate(ir, "lost_heirloom", { cast: { patron: "p1", prize: "a1", place: "l1" } }, [{ do: "talk", target: "patron" }, { wait: 12 }, { do: "reach", target: "place" }]);
    expect(run.state).toBe("lapsed");
    expect(run.log[run.log.length - 1]).toBe("lapse day 12");
  });

  test("L5: a choice with no road open says why", async () => {
    const ir = await pkg("packages/recovery.skald");
    const run = simulate(ir, "taken", { cast: { patron: "p1", rival: "p2", prize: "a1", place: "l1" }, tenor: "faith" }, [{ do: "talk", target: "patron" }, { do: "find", target: "rival" }]);
    expect(run.state).toBe("choice");
    expect(run.log).toContain("  road duel: shut, it is for revenge, duty and this is told in faith");
  });

  test("L9: once fires once; a count per period holds, for each scope", async () => {
    const fired: Fired = new Map();
    const hungry = { facts: { "town.fed town": 100, "town.player town": "no" as const } };
    const at = (town: string, day: number): string[] => fireSeasons(["season.turn"], { ...hungry, scope: { town } }, day, fired);
    expect(at("t1", 0)).toEqual(["fire bad_harvest", "cue rumour to t1 rumour.bad_harvest t1"]);
    expect(at("t1", 200)).toEqual(["held bad_harvest"]);
    expect(at("t2", 200)[0]).toBe("fire bad_harvest");
    expect(at("t1", 364)[0]).toBe("fire bad_harvest");
    // Unknown never opens a gate: a town whose stores are not known is not told of.
    expect(fireSeasons(["season.turn"], { scope: { town: "t3" } }, 0, fired)).toEqual([]);
    const ir = await pkg("samples/conds.skald");
    const once: Fired = new Map();
    const world = { facts: { "town.fed town": 700, "town.player town": "yes" as const, "town.population town": 50, "town.near_players town": "yes" as const } };
    expect(fire(ir, ["season.turn"], world, 0, once)[0]).toBe("fire nested");
    expect(fire(ir, ["season.turn"], world, 9999, once)).toEqual(["held nested"]);
  });
});

describe("explain (P4)", () => {
  test("says why a gate is shut, part by part", async () => {
    const ir = await pkg("samples/conds.skald");
    const lines = explain(ir, "nested", { facts: { "town.player town": "yes", "town.fed town": 400, "town.near_players town": "yes" } });
    expect(lines).toEqual([
      "nested: no, so the gate stays shut",
      "  no: all of (one is no)",
      "    no: any of",
      "      no: all of (one is no)",
      "        yes: town.player town (the world says yes)",
      "        no: town.fed town >= 600 (the world says 400)",
      "      no: not",
      "        yes: town.near_players town (the world says yes)",
      "    unknown: town.population town > 40 (the world does not say)",
    ]);
  });

  test("cast facts are answered by the cast", async () => {
    const ir = await pkg("packages/recovery.skald");
    expect(explain(ir, "lost/price", { cast: { home: null } })).toEqual(["lost/price: no, so the gate stays shut", "  no: cast home (the role is not cast)"]);
    expect(explain(ir, "lost/setup/talk", {})).toEqual(["lost/setup/talk: no `when`; it is always yes"]);
  });
});

describe("patches (P5)", () => {
  test("versions and contexts", async () => {
    expect(versionFits("1.0", "1.0")).toBe(true);
    expect(versionFits("1.*", "1.4")).toBe(true);
    expect(versionFits("1.*", "2.0")).toBe(false);
    expect(versionFits(">=1.2", "1.10")).toBe(true);
    expect(versionFits("1.0-1.4", "1.5")).toBe(false);
    const base = await pkg("samples/heirlooms.skald");
    const frost = await patch("samples/frostmarch.patch.skald");
    expect(applies(base, frost.patch, { culture: "frostmarch" })).toBe(true);
    expect(applies(base, frost.patch, {})).toBe(false);
    expect(applies({ ...base, version: "2.0" }, frost.patch, { culture: "frostmarch" })).toBe(false);
  });

  test("L6: two patches on different parts give the same package in either order", async () => {
    const base = await pkg("samples/heirlooms.skald");
    const [frost, reach] = [await patch("samples/frostmarch.patch.skald"), await patch("samples/reach.patch.skald")];
    const context = { culture: "frostmarch", realm: "reach" };
    const ab = resolveChecked(base, [frost, reach], context, [realm]);
    const ba = resolveChecked(base, [reach, frost], context, [realm]);
    expect(ab.problems).toEqual([]);
    expect(ab.ir?.hash).toBe(ba.ir?.hash as string);
    expect(ab.ir?.hash).not.toBe(base.hash);
    expect(JSON.stringify(ab.ir)).toBe(JSON.stringify(ba.ir));
    // Applying nothing is the identity, and applying a patch twice is applying it once.
    expect(resolve(base, [], context).ir?.hash).toBe(base.hash);
    expect(resolve(base, [frost, frost], context).ir?.hash).toBe(resolve(base, [frost], context).ir?.hash as string);
    expect(diff(base, ab.ir as IrPackage)).toEqual([
      "~ lost_heirloom: tone - tenor - -> tone tender,eerie tenor -",
      "~ lost_heirloom/setup/letter: cue letter patron player story.recovery.setup patron prize -> cue letter patron player story.recovery.setup_reach patron prize",
      "~ lost_heirloom/lapse: lapse after 12d -> lapse after 30d",
      "- taken_heirloom/ransom/gain.2",
      "- bad_harvest",
      "- bad_harvest/rumour",
    ]);
  });

  test("L8: a tie at one level is a conflict that names both places", async () => {
    const base = await pkg("samples/heirlooms.skald");
    const r = resolveChecked(base, [await patch("samples/frostmarch.patch.skald"), await patch("samples/thaw.patch.skald")], { culture: "frostmarch" }, [realm]);
    expect(r.ir).toBeNull();
    expect(r.problems.map((p) => `${p.file}:${p.line}: ${p.message}`)).toEqual([
      "samples/thaw.patch.skald:3: conflict on `lost_heirloom/lapse/after`: `30d` at samples/frostmarch.patch.skald:3 and `4w` here, both for culture; a tie is not broken silently",
      "samples/thaw.patch.skald:2: conflict on `lost_heirloom/setup/letter/key`: `story.recovery.setup_frost` at samples/frostmarch.patch.skald:2 and `story.recovery.setup_thaw` here, both for culture; a tie is not broken silently",
    ]);
  });

  test("L7: a patch cannot break a quest, and a part that is gone is an error", async () => {
    const base = await pkg("samples/heirlooms.skald");
    const one = resolveChecked(base, [inline("one.patch", "patch exile.heirlooms 1.0 for world w\n  disable lost_heirloom/keep\n")], { world: "w" }, [realm]);
    expect(one.ir).toBeNull();
    expect(one.problems[0]?.message).toBe("after one.patch: quest `lost_heirloom` reaches 1 ending(s); a quest needs `choose` with two roads or more");
    const gone = resolve(base, [inline("gone.patch", "patch exile.heirlooms 1.0 for world w\n  set lost_heirloom/epilogue/letter/key story.x\n")], { world: "w" });
    expect(gone.problems[0]?.message).toBe("`lost_heirloom/epilogue/letter` is no part of exile.heirlooms 1.0; a patch to a part that is gone is an error");
    const field = resolve(base, [inline("field.patch", "patch exile.heirlooms 1.0 for world w\n  set lost_heirloom/setup/talk/colour red\n")], { world: "w" });
    expect(field.problems[0]?.message).toBe("`lost_heirloom/setup/talk` has no field `colour`; it has: target");
    const nowhere = resolve(base, [inline("kind.patch", "patch exile.heirlooms 1.0 for galaxy far\n  disable bad_harvest\n")], {});
    expect(nowhere.problems[0]?.message).toStartWith("`galaxy` is no context");
  });
});

describe("fmt", () => {
  test("every source in the repository is in its one spelling, and formatting keeps the meaning", async () => {
    for (const path of [...PACKAGES, ...SAMPLES]) {
      const source = await read(path);
      const tree = parseSource(source, rewards);
      expect(format(tree)).toBe(source);
      expect(lower(parseSource(format(tree), rewards)).hash).toBe(lower(tree).hash);
    }
  });

  test("a loose spelling comes back canonical", () => {
    const loose = "package a.b 1.0\nuse exile.realm\ntrigger t on season.turn\n  limit once\n  when not town.player town\n  cue rumour town r.k town\n";
    expect(format(parseSource(loose, rewards))).toBe("package a.b 1.0\nuse exile.realm\n\ntrigger t on season.turn\n  when town.player town is no\n  limit once\n  cue rumour town r.k town\n");
  });
});
