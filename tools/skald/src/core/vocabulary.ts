// The vocabulary file: what a package may `use`, as data. The language core knows no game, so everything a game adds
// (events, role sources, goal verbs, cue kinds, deeds, rewards, tones, tenors, facts) is declared in a JSON file of
// this shape and read here. `exile.realm` is `tools/skald/vocab/exile.realm.json`, held to the Java enums by
// `SkaldVocabularyTest` in libs/exile-rules.
import type { IrFact } from "./ir.ts";

export const VOCABULARY_SCHEMA = "skald.vocabulary/0";

/** A custom check for one fact: a message when the fact is written wrong, or null. */
export type FactRule = (fact: IrFact) => string | null;

/** How a fact answers: yes or no, a number to compare, or a gate (the words after it are a rule's to read). */
export type AnswerType = "yesno" | "number" | "gate";

/** A fact: its first word, the subjects that follow it (`town.fed <town>`), and how it answers. */
export interface FactDecl {
  name: string;
  subjects: readonly string[];
  answer: AnswerType;
  /** The name of a custom rule the host supplies, for a gate. */
  rule?: string;
}

/** An event a quest or trigger starts `on`. `takes` names a table of the vocabulary whose words may follow it. */
export interface EventDecl {
  name: string;
  takes?: string;
}

/** A reward word a road may use, the game's reward type it makes, and what its arguments are. */
export interface RewardDecl {
  word: string;
  type: string;
  args: readonly ("ref" | "rank")[];
}

export interface VerbDecl {
  name: string;
  approach: string;
  target: string;
  /** Whether a goal by this verb names what is carried after its target: it must, it may, or (absent) it cannot. */
  carry?: "required" | "optional";
}

export interface TenorDecl {
  name: string;
  tones: readonly string[];
}

/** A vocabulary, read and checked. Every table is a list; an empty one allows nothing. */
export interface Vocabulary {
  name: string;
  events: readonly EventDecl[];
  /** Named word tables an event may take a word from (`leads`), and reward ranks. */
  tables: Readonly<Record<string, readonly string[]>>;
  roles: readonly string[];
  roleSources: readonly string[];
  verbs: readonly VerbDecl[];
  cues: readonly string[];
  deeds: readonly string[];
  rewards: readonly RewardDecl[];
  ranks: readonly string[];
  /** What a goal may carry (`goal deliver patron HEIRLOOM prize`); empty when the game has none. */
  carries: readonly string[];
  tones: readonly string[];
  tenors: readonly TenorDecl[];
  facts: readonly FactDecl[];
  /** The custom rules for gate facts, by fact name. */
  rules: Readonly<Record<string, FactRule>>;
}

export class VocabularyError extends Error {}

type Obj = Record<string, unknown>;

function obj(v: unknown, what: string): Obj {
  if (v === null || typeof v !== "object" || Array.isArray(v)) throw new VocabularyError(`${what} must be an object`);
  return v as Obj;
}

function str(o: Obj, key: string, what: string): string {
  const v = o[key];
  if (typeof v !== "string" || v.length === 0) throw new VocabularyError(`${what} needs a \`${key}\``);
  return v;
}

function list(o: Obj, key: string, what: string): unknown[] {
  const v = o[key];
  if (!Array.isArray(v)) throw new VocabularyError(`${what} needs a list \`${key}\``);
  return v;
}

function words(o: Obj, key: string, what: string): string[] {
  return list(o, key, what).map((w) => {
    if (typeof w !== "string" || w.length === 0) throw new VocabularyError(`${what}: \`${key}\` holds words`);
    return w;
  });
}

function unique(names: readonly string[], what: string): void {
  const seen = new Set<string>();
  for (const n of names) {
    if (seen.has(n)) throw new VocabularyError(`${what} \`${n}\` is declared twice`);
    seen.add(n);
  }
}

/**
 * Reads a vocabulary file's parsed JSON. `rules` are the host's custom fact rules by name; a gate fact must name one
 * that is given. Throws `VocabularyError` with what is wrong: a vocabulary is checked whole before any package uses it.
 */
export function readVocabulary(data: unknown, rules: Readonly<Record<string, FactRule>> = {}): Vocabulary {
  const root = obj(data, "a vocabulary");
  if (root["schema"] !== VOCABULARY_SCHEMA) throw new VocabularyError(`a vocabulary's \`schema\` is \`${VOCABULARY_SCHEMA}\``);
  const name = str(root, "name", "a vocabulary");
  const at = `vocabulary \`${name}\``;
  const tables: Record<string, readonly string[]> = {};
  const events = list(root, "events", at).map((e): EventDecl => {
    const o = obj(e, "an event");
    const event = str(o, "name", "an event");
    if (o["takes"] === undefined) return { name: event };
    const takes = str(o, "takes", `event \`${event}\``);
    tables[takes] = words(root, takes, at);
    unique(tables[takes] ?? [], `${takes} word`);
    return { name: event, takes };
  });
  const verbs = list(root, "verbs", at).map((v): VerbDecl => {
    const o = obj(v, "a verb");
    const verb: VerbDecl = { name: str(o, "name", "a verb"), approach: str(o, "approach", "a verb"), target: str(o, "target", "a verb") };
    const carry = o["carry"];
    if (carry === undefined) return verb;
    if (carry !== "required" && carry !== "optional") throw new VocabularyError(`verb \`${verb.name}\`: \`carry\` is \`required\` or \`optional\``);
    return { ...verb, carry };
  });
  const cues = list(root, "cues", at).map((c) => str(obj(c, "a cue"), "name", "a cue"));
  const ranks = words(root, "ranks", at);
  const rewards = list(root, "rewards", at).map((r): RewardDecl => {
    const o = obj(r, "a reward");
    const word = str(o, "word", "a reward");
    const args = words(o, "args", `reward \`${word}\``).map((a) => {
      if (a !== "ref" && a !== "rank") throw new VocabularyError(`reward \`${word}\`: an argument is \`ref\` or \`rank\`, not \`${a}\``);
      return a;
    });
    return { word, type: str(o, "type", `reward \`${word}\``), args };
  });
  const tones = words(root, "tones", at);
  const tenors = list(root, "tenors", at).map((t): TenorDecl => {
    const o = obj(t, "a tenor");
    const tenor = str(o, "name", "a tenor");
    const its = words(o, "tones", `tenor \`${tenor}\``);
    for (const tone of its) if (!tones.includes(tone)) throw new VocabularyError(`tenor \`${tenor}\` names tone \`${tone}\`, which is not declared`);
    return { name: tenor, tones: its };
  });
  const used: Record<string, FactRule> = {};
  const facts = list(root, "facts", at).map((f): FactDecl => {
    const o = obj(f, "a fact");
    const fact = str(o, "name", "a fact");
    const answer = str(o, "answer", `fact \`${fact}\``);
    if (answer !== "yesno" && answer !== "number" && answer !== "gate") throw new VocabularyError(`fact \`${fact}\` answers \`yesno\`, \`number\` or \`gate\`, not \`${answer}\``);
    const subjects = words(o, "subjects", `fact \`${fact}\``);
    if (fact === "cast") throw new VocabularyError("`cast` is the language's own fact; a vocabulary cannot declare it");
    if (answer !== "gate") return { name: fact, subjects, answer };
    const ruleName = str(o, "rule", `gate fact \`${fact}\``);
    const rule = rules[ruleName];
    if (rule === undefined) throw new VocabularyError(`gate fact \`${fact}\` names rule \`${ruleName}\`, which the host does not supply`);
    used[fact] = rule;
    return { name: fact, subjects, answer, rule: ruleName };
  });
  const v: Vocabulary = {
    name, events, tables, verbs, cues, rewards, ranks, tones, tenors, facts, rules: used,
    roles: words(root, "roles", at),
    roleSources: words(root, "roleSources", at),
    deeds: words(root, "deeds", at),
    carries: root["carries"] === undefined ? [] : words(root, "carries", at),
  };
  unique(v.carries, "carry");
  unique(v.events.map((e) => e.name), "event");
  unique(v.roles, "role");
  unique(v.roleSources, "role source");
  unique(v.verbs.map((x) => x.name), "verb");
  unique(v.cues, "cue");
  unique(v.deeds, "deed");
  unique(v.rewards.map((r) => r.word), "reward");
  unique(v.ranks, "rank");
  unique(v.tones, "tone");
  unique(v.tenors.map((t) => t.name), "tenor");
  unique(v.facts.map((f) => f.name), "fact");
  return v;
}
