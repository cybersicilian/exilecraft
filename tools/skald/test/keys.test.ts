// L10 over the pack's key rules (#1722): the proof `keybinds.py` used to carry by hand is Skald's. Each case the
// old proof knew is decided the same way by the sweep, the table on disk is the one the rule files give, and on
// the pack's own rules the sweep calls apart everything the old structural proof did.
import { describe, expect, test } from "bun:test";
import { entriesApart, entryWithin, ruleFiles, rulesHash, table, tableText, TABLE, whensApart, type When } from "../src/keys.ts";

describe("two key rules are apart only when no moment has both", () => {
  const cases: Array<[string, When | undefined, When | undefined, boolean]> = [
    ["a condition and its negation", { screen: true }, { screen: false }, true],
    ["a condition and a `not` of it", { holding: ["create:wrench"] }, { not: { holding: ["create:wrench"] } }, true],
    ["falling and on the ground", { falling: true }, { airborne: false }, true],
    ["falling and in the air", { falling: true }, { airborne: true }, false],
    ["one hand, two literal items", { holding: ["a:x"], hand: "main" }, { holding: ["a:y"], hand: "main" }, true],
    ["one hand, the same item", { holding: ["a:x", "a:z"], hand: "main" }, { holding: ["a:z"], hand: "main" }, false],
    ["one hand, two mods' tools", { holding: ["create:*"], hand: "main" }, { holding: ["createbigcannons:*"], hand: "main" }, true],
    ["one hand, a glob that leaves the mod open", { holding: ["*:*tube*"], hand: "main" }, { holding: ["create:wrench"], hand: "main" }, false],
    ["one hand, a tag", { holding: ["#c:tools/bow"], hand: "main" }, { holding: ["a:y"], hand: "main" }, false],
    ["either hand: one in each", { holding: ["a:x"] }, { holding: ["a:y"] }, false],
    ["different hands", { holding: ["a:x"], hand: "main" }, { holding: ["a:y"], hand: "off" }, false],
    ["one slot, two pieces", { wearing: ["a:hat"], slot: "head" }, { wearing: ["b:cap"], slot: "head" }, true],
    ["any slot, two pieces", { wearing: ["a:hat"] }, { wearing: ["b:cap"] }, false],
    ["two mods' vehicles", { riding: ["create:*"] }, { riding: ["goety:*"] }, true],
    ["a vehicle and its own mod", { riding: ["create:*"] }, { riding: ["create:carriage_contraption"] }, false],
    ["a conjunction holding one such pair", { riding: ["create:*"], held: "key.sprint" }, { riding: ["goety:*"], airborne: true }, true],
    ["any of two, both apart", { any: [{ riding: ["create:*"] }, { riding: ["tfmg:*"] }] }, { riding: ["goety:*"] }, true],
    ["any of two, one not apart", { any: [{ riding: ["create:*"] }, { airborne: true }] }, { riding: ["goety:*"] }, false],
    ["a rule that always applies", undefined, { screen: true }, false],
    ["two chords", { held: "key.a" }, { held: "key.b" }, false],
    // What the hand-written proof could not see, and the sweep can:
    ["on foot and on a named vehicle", { riding: false }, { riding: ["create:*"] }, true],
    ["holding it and holding nothing like it", { holding: ["create:wrench"], hand: "main" }, { not: { holding: ["create:*"] } }, true],
    ["falling inside a conjunction, grounded inside another", { all: [{ falling: true }, { held: "key.a" }] }, { all: [{ airborne: false }, { held: "key.a" }] }, true],
  ];
  for (const [name, a, b, want] of cases) {
    test(name, () => {
      expect(whensApart(a, b)).toBe(want);
      expect(whensApart(b, a)).toBe(want);
    });
  }

  test("an unknown condition is refused, not read as always", () => {
    expect(() => whensApart({ swimming: true }, { screen: true })).toThrow("unknown condition 'swimming'");
  });
});

describe("id patterns", () => {
  test("apart", () => {
    expect(entriesApart("a:x", "a:y")).toBe(true);
    expect(entriesApart("a:x", "a:x")).toBe(false);
    expect(entriesApart("create:*", "createbigcannons:*")).toBe(true);
    expect(entriesApart("*:x", "a:y")).toBe(false);
    expect(entriesApart("*", "a:y")).toBe(false);
    expect(entriesApart("#c:bows", "a:y")).toBe(false);
  });
  test("within", () => {
    expect(entryWithin("create:wrench", "create:*")).toBe(true);
    expect(entryWithin("create:wrench", "*:*ren*")).toBe(true);
    expect(entryWithin("create:wrench", "tfmg:*")).toBe(false);
    expect(entryWithin("create:*", "*")).toBe(true);
    expect(entryWithin("create:*", "create:*")).toBe(false);
    expect(entryWithin("a.b:x", "a?b:x")).toBe(false);
  });
});

// The proof keybinds.py carried (a copy of Java's `KeyCondition.disjoint`), kept here only as the yardstick.
type Old = readonly [string, ...unknown[]];
function oldCondition(o: When): Old {
  const parts: Old[] = [];
  const flag = (v: unknown, c: Old): Old => (v === false ? ["not", c] : c);
  for (const [k, v] of Object.entries(o)) {
    if (k === "holding") parts.push(["holding", String(o["hand"] ?? "either").toUpperCase(), v]);
    else if (k === "wearing") parts.push(["wearing", String(o["slot"] ?? "any").toUpperCase(), v]);
    else if (k === "riding") parts.push(flag(v, ["riding", typeof v === "boolean" ? ["*"] : v]));
    else if (k === "airborne" || k === "falling" || k === "screen") parts.push(flag(v, [k]));
    else if (k === "held") parts.push(["held", v]);
    else if (k === "not") parts.push(["not", oldCondition(v as When)]);
    else if (k === "all" || k === "any") parts.push([k, (v as When[]).map(oldCondition)]);
  }
  return parts.length === 1 ? (parts[0] as Old) : ["all", parts];
}
function oldIds(a: string[], b: string[]): boolean {
  return a.every((x) => b.every((y) => entriesApart(x, y)));
}
function oldDisjoint(a: Old, b: Old): boolean {
  const same = (x: unknown, y: unknown): boolean => JSON.stringify(x) === JSON.stringify(y);
  if (a[0] === "all") return (a[1] as Old[]).some((c) => oldDisjoint(c, b));
  if (b[0] === "all") return oldDisjoint(b, a);
  if (a[0] === "any") return (a[1] as Old[]).every((c) => oldDisjoint(c, b));
  if (b[0] === "any") return oldDisjoint(b, a);
  if ((a[0] === "not" && same(a[1], b)) || (b[0] === "not" && same(b[1], a))) return true;
  if ((a[0] === "falling" && b[0] === "not") || (b[0] === "falling" && a[0] === "not")) return same((a[0] === "falling" ? b : a)[1], ["airborne"]);
  if (a[0] === "holding" && b[0] === "holding") return a[1] === b[1] && a[1] !== "EITHER" && oldIds(a[2] as string[], b[2] as string[]);
  if (a[0] === "wearing" && b[0] === "wearing") return a[1] === b[1] && a[1] !== "ANY" && oldIds(a[2] as string[], b[2] as string[]);
  if (a[0] === "riding" && b[0] === "riding") return oldIds(a[1] as string[], b[1] as string[]);
  return false;
}

describe("the pack's key rules", () => {
  const files = ruleFiles();
  const made = table(files);

  test("the table beside keybinds.py is the one the rule files give", async () => {
    const onDisk = await Bun.file(new URL(`../${TABLE}`, import.meta.url)).text();
    expect(onDisk).toBe(tableText(made));
    expect(made.rules).toBe(rulesHash(files));
  });

  test("everything the hand-written proof called apart, the sweep calls apart", () => {
    const whens = files.flatMap((f) => (JSON.parse(f.text) as { rules: Array<{ when?: When }> }).rules.map((r) => r.when));
    expect(whens.length).toBe(made.count);
    const apart = new Set(made.disjoint.map(([i, j]) => `${i},${j}`));
    const missed: string[] = [];
    for (let i = 0; i < whens.length; i++) {
      for (let j = i + 1; j < whens.length; j++) {
        const a = whens[i];
        const b = whens[j];
        if (a !== undefined && b !== undefined && oldDisjoint(oldCondition(a), oldCondition(b)) && !apart.has(`${i},${j}`)) missed.push(`${i},${j}`);
      }
    }
    expect(missed).toEqual([]);
  });
});
