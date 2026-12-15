// The parser: a tree of lines into the syntax tree. Each line's first word decides what it is (LL(1)).
import { keyword, readLines, rest, SkaldError, type Line } from "./lex.ts";
import type {
  Beat, Cmp, CondAst, Duration, Limit, PackageFile, PatchFile, PatchOp, Quest, Road, Role, SourceFile, Step, Trigger,
} from "./syntax.ts";
import { CMPS } from "./syntax.ts";

/** The statement keywords a step may start with; rewards come from the vocabulary. */
export const STEP_KEYWORDS = ["goal", "cue", "deed"] as const;

export function parseSource(source: string, rewards: ReadonlySet<string>): SourceFile {
  return parseLines(readLines(source), rewards);
}

export function parseLines(lines: Line[], rewards: ReadonlySet<string>): SourceFile {
  const [head, ...body] = lines;
  if (head === undefined) throw new SkaldError(1, "empty file: expected `package` or `patch`");
  if (keyword(head) === "patch") return parsePatch(head, body);
  if (keyword(head) !== "package") throw new SkaldError(head.line, "a file starts with `package` or `patch`");
  const [name, version] = exact(head, 2, "package <name> <version>");
  const file: PackageFile = { $: "package", line: head.line, name, version, uses: [], quests: [], triggers: [] };
  for (const l of body) {
    switch (keyword(l)) {
      case "use":
        file.uses.push(exact(l, 1, "use <vocabulary>")[0]);
        break;
      case "quest":
        file.quests.push(parseQuest(l, rewards));
        break;
      case "trigger":
        file.triggers.push(parseTrigger(l, rewards));
        break;
      default:
        throw unexpected(l, ["use", "quest", "trigger"]);
    }
  }
  return file;
}

function parseQuest(l: Line, rewards: ReadonlySet<string>): Quest {
  const [name, on, ...event] = rest(l);
  if (name === undefined || on !== "on" || event.length === 0) throw shape(l, "quest <name> on <event...>");
  const q: Quest = { line: l.line, name, on: event, tones: [], tenors: [], variantOf: null, cast: [], beats: [], choose: null, lapse: null };
  for (const c of l.children) {
    switch (keyword(c)) {
      case "tone":
        q.tones.push(...some(c, "tone <tone...>"));
        break;
      case "tenor":
        q.tenors.push(...some(c, "tenor <tenor...>"));
        break;
      case "variant": {
        const [of, other] = exact(c, 2, "variant of <quest>");
        if (of !== "of" || q.variantOf !== null) throw shape(c, "variant of <quest>");
        q.variantOf = other;
        break;
      }
      case "cast":
        q.cast.push(...c.children.map(parseRole));
        break;
      case "beat":
        q.beats.push(parseBeat(c, rewards));
        break;
      case "choose":
        if (q.choose !== null) throw new SkaldError(c.line, "a quest has one `choose`");
        q.choose = { line: c.line, roads: c.children.map((r) => parseRoad(r, rewards)) };
        break;
      case "lapse":
        q.lapse = parseLapse(c);
        break;
      default:
        throw unexpected(c, ["tone", "tenor", "variant", "cast", "beat", "choose", "lapse"]);
    }
  }
  return q;
}

function parseRole(l: Line): Role {
  if (keyword(l) !== "role") throw unexpected(l, ["role"]);
  const [name, source, flag, ...extra] = rest(l);
  if (name === undefined || source === undefined || extra.length > 0 || (flag !== undefined && flag !== "optional")) {
    throw shape(l, "role <name> <source> [optional]");
  }
  return { line: l.line, name, source, optional: flag === "optional" };
}

function parseBeat(l: Line, rewards: ReadonlySet<string>): Beat {
  const [name] = exact(l, 1, "beat <name>");
  return { line: l.line, name, steps: l.children.map((c) => parseStep(c, rewards, false)) };
}

function parseRoad(l: Line, rewards: ReadonlySet<string>): Road {
  if (keyword(l) !== "road") throw unexpected(l, ["road"]);
  const [name, ...all] = rest(l);
  const at = all.indexOf("when");
  const more = at < 0 ? all : all.slice(0, at);
  if (name === undefined || (more.length > 0 && more[0] !== "for") || more.length === 1) {
    throw shape(l, "road <name> [for <tenor...>] [when <condition>]");
  }
  const when = at < 0 ? null : parseCond(all.slice(at + 1), l.line);
  return { line: l.line, name, tenors: more.slice(1), when, steps: l.children.map((c) => parseStep(c, rewards, true)) };
}

/** A step: `<keyword> <args...> [when <condition>]`. Rewards are allowed only on roads. */
function parseStep(l: Line, rewards: ReadonlySet<string>, onRoad: boolean): Step {
  const kind = keyword(l);
  const known = (STEP_KEYWORDS as readonly string[]).includes(kind) || (onRoad && rewards.has(kind));
  if (!known) throw unexpected(l, onRoad ? [...STEP_KEYWORDS, ...rewards] : [...STEP_KEYWORDS]);
  const words = rest(l);
  const at = words.indexOf("when");
  const args = at < 0 ? words : words.slice(0, at);
  if (args.length === 0) throw shape(l, `${kind} <args...> [when <condition>]`);
  if (l.children.length > 0) throw new SkaldError(l.children[0]?.line ?? l.line, `\`${kind}\` takes no indented lines`);
  return { line: l.line, kind, args, when: at < 0 ? null : parseCond(words.slice(at + 1), l.line) };
}

function parseLapse(l: Line): Duration {
  const [after, text] = exact(l, 2, "lapse after <duration>");
  if (after !== "after") throw shape(l, "lapse after <duration>");
  return { line: l.line, text, days: days(text, l.line) };
}

const UNIT_DAYS: Record<string, number> = { d: 1, w: 7 };

export function days(text: string, line: number): number {
  const m = /^(\d+)([dw])$/.exec(text);
  const unit = m?.[2];
  if (m === null || unit === undefined) throw new SkaldError(line, `\`${text}\` is not a duration like 12d or 2w`);
  return Number(m[1]) * (UNIT_DAYS[unit] ?? 1);
}

function parseTrigger(l: Line, rewards: ReadonlySet<string>): Trigger {
  const [name, on, ...event] = rest(l);
  if (name === undefined || on !== "on" || event.length === 0) throw shape(l, "trigger <name> on <event...>");
  const t: Trigger = { line: l.line, name, on: event, when: null, limit: null, steps: [] };
  const whens: CondAst[] = [];
  for (const c of l.children) {
    if (keyword(c) === "when") whens.push(parseWhen(c));
    else if (keyword(c) === "limit") t.limit = parseLimit(c);
    else if (keyword(c) === "cue") t.steps.push(parseStep(c, rewards, false));
    else throw unexpected(c, ["when", "limit", "cue"]);
  }
  t.when = conj(whens, whens[0]?.line ?? l.line);
  return t;
}

/** `limit once`, or `limit [scope] <count> per <period>`. */
function parseLimit(l: Line): Limit {
  const w = rest(l);
  if (w.length === 1 && w[0] === "once") return { line: l.line, scope: null, count: 1, per: null };
  const per = w.indexOf("per");
  const count = Number(w[per - 1]);
  if (per < 1 || per !== w.length - 2 || per > 2 || !Number.isInteger(count) || count < 1) {
    throw shape(l, "limit once | limit [scope] <count> per <period>");
  }
  return { line: l.line, scope: per === 2 ? (w[0] ?? null) : null, count, per: w[per + 1] ?? null };
}

/** A `when` line; `when all` and `when any` take `when` lines indented under them. */
function parseWhen(l: Line): CondAst {
  const w = rest(l);
  if (w.length === 1 && (w[0] === "all" || w[0] === "any")) {
    if (l.children.length < 2) throw new SkaldError(l.line, `\`when ${w[0]}\` needs two or more \`when\` lines under it`);
    return { $: w[0], line: l.line, cs: l.children.map((c) => (keyword(c) === "when" ? parseWhen(c) : throwIt(unexpected(c, ["when"])))) };
  }
  if (l.children.length > 0) throw new SkaldError(l.line, "only `when all` and `when any` take indented lines");
  return parseCond(w, l.line);
}

/** `not <cond>`, `<fact> is yes|no`, `<fact> <cmp> <value>`, or `<fact>`. */
export function parseCond(words: string[], line: number): CondAst {
  if (words.length === 0) throw new SkaldError(line, "`when` needs a condition");
  if (words[0] === "not") return { $: "not", line, c: parseCond(words.slice(1), line) };
  const is = words.indexOf("is");
  if (is >= 0) {
    const answer = words[is + 1];
    if (is === 0 || is !== words.length - 2 || (answer !== "yes" && answer !== "no")) {
      throw new SkaldError(line, "write `<fact> is yes` or `<fact> is no`");
    }
    const test: CondAst = { $: "test", line, words: words.slice(0, is), cmp: null, value: null };
    return answer === "yes" ? test : { $: "not", line, c: test };
  }
  const at = words.findIndex((w) => (CMPS as readonly string[]).includes(w));
  if (at < 0) return { $: "test", line, words, cmp: null, value: null };
  if (at === 0 || at !== words.length - 2) throw new SkaldError(line, "write `<fact> <comparison> <value>`");
  return { $: "test", line, words: words.slice(0, at), cmp: words[at] as Cmp, value: words[at + 1] ?? null };
}

function conj(cs: CondAst[], line: number): CondAst | null {
  if (cs.length === 0) return null;
  return cs.length === 1 ? (cs[0] ?? null) : { $: "all", line, cs };
}

function parsePatch(head: Line, body: Line[]): PatchFile {
  const [target, version, f, kind, value, ...extra] = rest(head);
  if (target === undefined || version === undefined || f !== "for" || kind === undefined || value === undefined || extra.length > 0) {
    throw shape(head, "patch <package> <version> for <context> <value>");
  }
  if (body.length > 0) throw new SkaldError(body[0]?.line ?? head.line, "a patch file holds one `patch`; indent its lines under it");
  const ops = head.children.map((l): PatchOp => {
    if (keyword(l) === "set") {
      const [path, v] = exact(l, 2, "set <part/field> <value>");
      return { line: l.line, op: "set", path, value: v };
    }
    if (keyword(l) === "disable") return { line: l.line, op: "disable", path: exact(l, 1, "disable <part>")[0], value: null };
    throw unexpected(l, ["set", "disable"]);
  });
  return { $: "patch", line: head.line, target, version, context: { kind, value }, ops };
}

function exact<N extends 1 | 2>(l: Line, n: N, form: string): N extends 1 ? [string] : [string, string] {
  const w = rest(l);
  if (w.length !== n) throw shape(l, form);
  return w as N extends 1 ? [string] : [string, string];
}

function some(l: Line, form: string): string[] {
  const w = rest(l);
  if (w.length === 0) throw shape(l, form);
  return w;
}

function shape(l: Line, form: string): SkaldError {
  return new SkaldError(l.line, `expected \`${form}\`, found \`${l.words.join(" ")}\``);
}

function unexpected(l: Line, allowed: readonly string[]): SkaldError {
  return new SkaldError(l.line, `\`${keyword(l)}\` is not allowed here; expected one of: ${allowed.join(", ")}`);
}

function throwIt(e: SkaldError): never {
  throw e;
}
