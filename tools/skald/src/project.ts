// What this repository builds with Skald: the pack's own packages (compiled to Java and TypeScript), the samples the
// design and the tests use, and the fixtures the vector corpus plays. Paths are from tools/skald.
import { compile, hasErrors, formatDiagnostics, type Vocabulary } from "./core/compile.ts";
import type { IrFile, IrPackage, IrPatch } from "./core/ir.ts";
import { emitJava, emitJavaIndex, className } from "./emit/java.ts";
import { emitTs } from "./emit/ts.ts";
import { vectors, type Firings, type Patching, type Plays } from "./vectors.ts";
import { realm } from "./vocab/realm.ts";

export const VOCABULARIES: readonly Vocabulary[] = [realm];

/** The pack's own packages: each compiles to a Java class, a TypeScript module and an IR file. */
export const PACKAGES = ["packages/recovery.skald", "packages/seasons.skald"] as const;
/** Samples: built to IR files only. */
export const SAMPLES = ["samples/heirlooms.skald", "samples/delve.skald", "samples/conds.skald", "samples/frostmarch.patch.skald", "samples/reach.patch.skald", "samples/thaw.patch.skald"] as const;

export const JAVA_DIR = "../../libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/skald/gen";
export const TS_DIR = "gen";
export const VECTORS = "../../libs/exile-rules/src/test/resources/skald_vectors.json";

const root = new URL("../", import.meta.url);

export async function read(path: string): Promise<string> {
  return Bun.file(new URL(path, root)).text();
}

export async function build(path: string): Promise<IrFile> {
  const result = compile(await read(path), VOCABULARIES);
  if (hasErrors(result) || result.ir === null) throw new Error(`${path} does not compile:\n${formatDiagnostics(path, result.diagnostics)}`);
  return result.ir;
}

async function pkg(path: string): Promise<IrPackage> {
  const ir = await build(path);
  if (ir.$ !== "package") throw new Error(`${path} is a patch, not a package`);
  return ir;
}

async function patch(path: string): Promise<{ file: string; patch: IrPatch }> {
  const ir = await build(path);
  if (ir.$ !== "patch") throw new Error(`${path} is a package, not a patch`);
  return { file: path, patch: ir };
}

function irPath(path: string): string {
  return path.replace(/\.skald$/, ".ir.json");
}

function json(v: unknown): string {
  return `${JSON.stringify(v, null, 2)}\n`;
}

const LOST = { patron: "p1", prize: "a1", place: "l1", rest: "l2", home: "t1", site: null };
const TAKEN = { patron: "p1", rival: "p2", prize: "a1", place: "l1", site: "s1" };
const DELVE = { place: "s9", keeper: "p3", fallen: "e4", dead: "p5", prize: null, kin: "h6" };

const PLAYS: readonly Plays[] = [
  { package: "exile.recovery", quest: "lost", world: { cast: LOST, tenor: "duty", facts: { "same.land site place": "no" } },
    script: [{ do: "talk", target: "patron" }, { do: "reach", target: "place" }, { do: "recover", target: "prize" }, { do: "deliver", target: "patron" }] },
  { package: "exile.recovery", quest: "lost", world: { cast: LOST, tenor: "grief", facts: { "same.land site place": "no" } },
    script: [{ do: "talk", target: "patron" }, { do: "slay", target: "patron" }, { do: "reach", target: "place" }, { do: "recover", target: "prize" }, { do: "recover", target: "prize" }, { do: "reach", target: "rest" }] },
  { package: "exile.recovery", quest: "lost", world: { cast: { ...LOST, site: "s1" }, tenor: "debt", facts: { "same.land site place": "yes" } },
    script: [{ do: "talk", target: "patron" }, { do: "read", target: "site" }, { do: "recover", target: "prize" }, { do: "talk", target: "patron" }] },
  { package: "exile.recovery", quest: "lost", world: { cast: { ...LOST, home: null }, tenor: "debt" },
    script: [{ do: "talk", target: "patron" }, { wait: 5 }, { do: "recover", target: "prize" }, { wait: 7 }, { do: "deliver", target: "patron" }] },
  { package: "exile.recovery", quest: "taken", world: { cast: TAKEN, tenor: "revenge" },
    script: [{ do: "talk", target: "patron" }, { do: "read", target: "site" }, { do: "find", target: "rival" }, { do: "slay", target: "rival" }] },
  { package: "exile.recovery", quest: "taken", world: { cast: { ...TAKEN, site: null }, tenor: "belonging" },
    script: [{ do: "talk", target: "patron" }, { do: "find", target: "rival" }, { do: "talk", target: "rival" }, { do: "talk", target: "patron" }, { do: "deliver", target: "rival" }] },
  { package: "exile.recovery", quest: "taken", world: { cast: TAKEN, tenor: "faith" },
    script: [{ do: "talk", target: "patron" }, { do: "read", target: "site" }, { do: "find", target: "rival" }, { do: "reach", target: "place" }] },
  { package: "exile.delves", quest: "restless_dead", world: { cast: DELVE, facts: { "player.tag undying|faithful": "yes" } },
    script: [{ do: "reach", target: "place" }, { do: "read", target: "place" }, { do: "find", target: "dead" }, { do: "talk", target: "dead" }] },
  { package: "exile.delves", quest: "restless_dead", world: { cast: { ...DELVE, prize: "a7", kin: null } },
    script: [{ do: "reach", target: "place" }, { do: "read", target: "place" }, { do: "find", target: "dead" }, { do: "slay", target: "dead" }, { do: "recover", target: "prize" }, { do: "take", target: "place" }] },
  { package: "exile.heirlooms", quest: "taken_heirloom", world: { cast: { patron: "p1", rival: "p2", prize: "a1", place: "l1" } },
    script: [{ do: "talk", target: "patron" }, { do: "find", target: "rival" }, { do: "talk", target: "rival" }, { do: "deliver", target: "rival" }] },
];

const FIRINGS: readonly Firings[] = [
  { package: "exile.heirlooms", event: ["season.turn"], world: { facts: { "town.fed town": 400, "town.player town": "no" }, scope: { town: "t1" } }, days: [0, 91, 363, 364, 500] },
  { package: "exile.heirlooms", event: ["season.turn"], world: { facts: { "town.fed town": 400 }, scope: { town: "t2" } }, days: [0] },
  { package: "exile.vectors", event: ["season.turn"], world: { facts: { "town.fed town": 700, "town.player town": "yes", "town.population town": 50, "town.near_players town": "yes" }, scope: { town: "t1" } }, days: [0, 1, 400] },
  { package: "exile.vectors", event: ["delve.entered"], world: { facts: { "player.tag soldier": "yes", "town.player town": "no" } }, days: [0, 10, 20, 100, 101, 102] },
];

/** Builds everything the repository keeps generated, as a map from path (from tools/skald) to its text. */
export async function generated(): Promise<Map<string, string>> {
  const out = new Map<string, string>();
  const packages = new Map<string, IrPackage>();
  const own: IrPackage[] = [];
  for (const path of PACKAGES) {
    const ir = await pkg(path);
    own.push(ir);
    packages.set(ir.name, ir);
    out.set(irPath(path), json(ir));
    out.set(`${JAVA_DIR}/${className(ir.name)}.java`, emitJava(ir, `tools/skald/${path}`));
    out.set(`${TS_DIR}/${ir.name}.ts`, emitTs(ir, `tools/skald/${path}`, "../src/core"));
  }
  out.set(`${JAVA_DIR}/Packages.java`, emitJavaIndex(own));
  for (const path of SAMPLES) {
    const ir = await build(path);
    out.set(irPath(path), json(ir));
    if (ir.$ === "package") packages.set(ir.name, ir);
  }
  const frost = await patch("samples/frostmarch.patch.skald");
  const reach = await patch("samples/reach.patch.skald");
  const thaw = await patch("samples/thaw.patch.skald");
  const inline = (file: string, source: string): { file: string; patch: IrPatch } => {
    const r = compile(source, VOCABULARIES);
    if (r.ir?.$ !== "patch") throw new Error(`${file} is not a patch`);
    return { file, patch: r.ir };
  };
  const oneRoad = inline("one_road.patch", "patch exile.heirlooms 1.0 for world w1\n  disable lost_heirloom/keep\n");
  const gone = inline("gone.patch", "patch exile.heirlooms 1.* for ring 2\n  set lost_heirloom/epilogue/letter/key story.none\n");
  const patchings: Patching[] = [
    { name: "one patch for its culture", base: "exile.heirlooms", patches: [frost], context: { culture: "frostmarch" } },
    { name: "not its culture: nothing applies", base: "exile.heirlooms", patches: [frost], context: { culture: "emberfolk" } },
    { name: "two patches on different parts, one order", base: "exile.heirlooms", patches: [frost, reach], context: { culture: "frostmarch", realm: "reach" } },
    { name: "two patches on different parts, the other order", base: "exile.heirlooms", patches: [reach, frost], context: { culture: "frostmarch", realm: "reach" } },
    { name: "the same part at one level: a conflict", base: "exile.heirlooms", patches: [frost, thaw], context: { culture: "frostmarch" } },
    { name: "the more specific context wins", base: "exile.heirlooms", patches: [frost, reach, thaw], context: { culture: "thawfolk", realm: "reach" } },
    { name: "a patch that leaves one road is stopped by the checks", base: "exile.heirlooms", patches: [oneRoad], context: { world: "w1" } },
    { name: "a patch to a part that is gone", base: "exile.heirlooms", patches: [gone], context: { ring: "2" } },
  ];
  out.set(VECTORS, json(vectors({ packages, plays: PLAYS, firings: FIRINGS, patchings, vocabularies: VOCABULARIES })));
  return out;
}

/** Writes the generated files, or with `check` lists the ones that are stale. */
export async function generate(check: boolean): Promise<string[]> {
  const stale: string[] = [];
  for (const [path, text] of await generated()) {
    const file = Bun.file(new URL(path, root));
    const now = (await file.exists()) ? await file.text() : null;
    if (now === text) continue;
    stale.push(path);
    if (!check) await Bun.write(new URL(path, root), text);
  }
  return stale;
}
