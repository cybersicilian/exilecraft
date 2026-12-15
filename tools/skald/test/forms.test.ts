import { expect, test } from "bun:test";
import { readSexpr, toJson, toSexpr } from "../bench/forms.ts";
import { readLines } from "../src/core/lex.ts";
import { lower } from "../src/core/lower.ts";
import { parseLines } from "../src/core/parse.ts";
import { realm } from "../src/vocab/realm.ts";

const dir = new URL("../samples/", import.meta.url);
const read = (name: string) => Bun.file(new URL(name, dir)).text();
const rewards = new Set(realm.rewards.map((r) => r.word));
const text = await read("heirlooms.skald");
const ast = parseLines(readLines(text), rewards);

test("the comparison's other spellings are current (bun bench/syntax.ts --write)", async () => {
  expect(await read("heirlooms.sexp")).toBe(`${toSexpr(readLines(text))}\n`);
  expect(await read("heirlooms.min.json")).toBe(`${toJson(ast)}\n`);
  expect(await read("heirlooms.json")).toBe(`${toJson(ast, 2)}\n`);
});

test("S-expressions read back to the same IR", async () => {
  expect(lower(parseLines(readSexpr(await read("heirlooms.sexp")), rewards)).hash).toBe(lower(ast).hash);
  expect(() => readSexpr("(quest a")).toThrow("unclosed");
});
