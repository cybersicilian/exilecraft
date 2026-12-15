// The interpreter (P4, #1722): plays a quest or fires triggers from the IR against a fixture world. Conditions are
// answered by the Curve module, so this file holds only the walk: beats in order, then roads, until an ending or the
// lapse. `SkaldRun` (Java, libs/exile-rules) is the same walk, held to this one by the vector corpus.
import curve, { type CurveCond, type CurveFacts, type CurveTri } from "../../curve/skald.mjs";
import { cueParts, type IrEnding, type IrFact, type IrPackage, type IrQuest, type IrStep, type IrTrigger } from "./ir.ts";
import { PERIODS } from "./laws.ts";

export type Answer = "yes" | "no" | "unknown";

/**
 * A fixture world. `facts` answers a fact by its words (`town.fed town`): yes, no, unknown, or a number a comparison
 * is made against. A fact that is not listed is unknown. `cast` binds roles to who plays them; a role bound to null
 * (or not listed, when it is optional) is not cast. `tenor` is the tenor the questline is told in.
 */
export interface World {
  facts?: Readonly<Record<string, Answer | number | boolean>>;
  cast?: Readonly<Record<string, string | null>>;
  tenor?: string;
  /** What each scope word of a trigger's limit stands for in this world (`{ town: "t3" }`). */
  scope?: Readonly<Record<string, string>>;
}

/** One thing a script does: an act (a verb on a role), or days passing. */
export type Action = { do: string; target: string } | { wait: number };

export type RunState = "beat" | "choice" | "ended" | "lapsed";

export interface Run {
  quest: string;
  state: RunState;
  day: number;
  /** The road taken, once ended. */
  road: string | null;
  /** What happened, one line each, in order. The lines are the parity format the Java interpreter also writes. */
  log: string[];
}

const TRI: Record<Answer, CurveTri> = { yes: { $: "Yes" }, no: { $: "No" }, unknown: { $: "Dunno" } };

/** How one fact answers in a world. `cast <role>` is the language's own fact. */
export function ask(fact: IrFact, quest: IrQuest | null, world: World): Answer {
  if (fact.words[0] === "cast" && fact.words.length === 2 && fact.cmp === null) {
    return isCast(fact.words[1] ?? "", quest, world) ? "yes" : "no";
  }
  const v = world.facts?.[fact.words.join(" ")];
  if (v === undefined || v === "unknown") return "unknown";
  if (fact.cmp === null) return v === true || v === "yes" ? "yes" : v === false || v === "no" ? "no" : "unknown";
  if (typeof v !== "number" || fact.value === null) return "unknown";
  const to = Number(fact.value);
  const yes = { ">=": v >= to, "<=": v <= to, ">": v > to, "<": v < to, "=": v === to, "!=": v !== to }[fact.cmp];
  return yes ? "yes" : "no";
}

function isCast(role: string, quest: IrQuest | null, world: World): boolean {
  const bound = world.cast?.[role];
  if (bound !== undefined) return bound !== null;
  return quest?.cast.find((r) => r.name === role)?.optional === false;
}

/** The fact table a condition is evaluated against: every fact it reads, as the world answers it. */
export function tableFor(ir: IrPackage, cond: CurveCond, quest: IrQuest | null, world: World): CurveFacts {
  const ids: number[] = [];
  const walk = (c: CurveCond): void => {
    if (c.$ === "Fact") {
      if (!ids.includes(c.id)) ids.push(c.id);
    } else if (c.$ === "Not") walk(c.c);
    else {
      walk(c.a);
      walk(c.b);
    }
  };
  walk(cond);
  return ids.reduceRight<CurveFacts>((rest, id) => {
    const fact = ir.facts[id];
    return fact === undefined ? rest : { $: "Known", id, v: TRI[ask(fact, quest, world)], rest };
  }, { $: "End" });
}

/** A condition row's answer in a world; a null row (no `when`) is yes. */
export function answer(ir: IrPackage, when: number | null, quest: IrQuest | null, world: World): Answer {
  if (when === null) return "yes";
  const cond = ir.conds[when]?.cond;
  if (cond === undefined) return "unknown";
  const tri = curve["ir:eval"](cond, tableFor(ir, cond, quest, world)).$;
  return tri === "Yes" ? "yes" : tri === "No" ? "no" : "unknown";
}

/** Who a word names: a role (`patron`), a role's part (`patron.house`), or the word itself (`player`, a text key). */
function who(word: string, world: World): string {
  const [head = "", ...tail] = word.split(".");
  // A role is who the cast binds it to; outside a quest (a trigger's cue), a scope word is what the world says it is.
  const bound = world.cast?.[head] ?? world.scope?.[head];
  return bound === undefined || bound === null ? word : [bound, ...tail].join(".");
}

/** A cue as a log line: `cue letter from <who> to <who> <key> <roles...>`. */
function cueLine(s: IrStep, world: World): string {
  const c = cueParts(s.args);
  return `cue ${c.kind}${c.from === null ? "" : ` from ${who(c.from, world)}`} to ${who(c.to, world)} ${c.key}${c.roles.map((a) => ` ${who(a, world)}`).join("")}`;
}

/** The roads offered: those for the world's tenor (a road for no tenor is for all) whose `when` is yes. */
export function openRoads(ir: IrPackage, quest: IrQuest, world: World): IrEnding[] {
  return quest.endings
    .map((e) => ir.endings[e])
    .filter((e): e is IrEnding => e !== undefined)
    .filter((e) => (e.tenors.length === 0 || (world.tenor !== undefined && e.tenors.includes(world.tenor))) && answer(ir, e.when, quest, world) === "yes");
}

/** Why each road is offered or not, for a choice that has none open (L5) and for `explain`. */
export function roadReasons(ir: IrPackage, quest: IrQuest, world: World): string[] {
  return quest.endings.flatMap((e) => {
    const r = ir.endings[e];
    if (r === undefined) return [];
    if (r.tenors.length > 0 && (world.tenor === undefined || !r.tenors.includes(world.tenor))) {
      return [`road ${r.name}: shut, it is for ${r.tenors.join(", ")} and this is told in ${world.tenor ?? "no tenor"}`];
    }
    const a = answer(ir, r.when, quest, world);
    return [a === "yes" ? `road ${r.name}: open` : `road ${r.name}: shut, its condition is ${a}`];
  });
}

/** Plays a quest from its start through a script of acts and waits. Acts that fit no goal asked are logged and ignored. */
export function simulate(ir: IrPackage, questName: string, world: World, script: readonly Action[]): Run {
  const quest = ir.quests.find((q) => q.name === questName);
  if (quest === undefined) throw new Error(`no quest \`${questName}\` in ${ir.name}`);
  const run: Run = { quest: questName, state: "beat", day: 0, road: null, log: [] };
  const say = (line: string): void => void run.log.push(line);
  const asked = (id: number): IrStep | null => {
    const s = ir.steps[id];
    return s !== undefined && answer(ir, s.when, quest, world) === "yes" ? s : null;
  };
  const goalsOf = (ids: readonly number[]): IrStep[] => ids.map(asked).filter((s): s is IrStep => s !== null && s.kind === "goal");
  const play = (ids: readonly number[], kinds: (kind: string) => boolean): void => {
    for (const id of ids) {
      const s = asked(id);
      if (s === null || !kinds(s.kind)) continue;
      if (s.kind === "cue") say(cueLine(s, world));
      else if (s.kind === "deed") say(`deed ${s.args[0] ?? ""}${s.args.slice(1).map((a) => ` ${who(a, world)}`).join("")}`);
      else say(`reward ${s.kind}${s.args.map((a) => ` ${who(a, world)}`).join("")}`);
    }
  };
  const isCue = (kind: string): boolean => kind === "cue";

  let beat = 0;
  let pending: IrStep[] = [];
  let roads: Array<{ road: IrEnding; left: IrStep[] }> = [];
  const enter = (): void => {
    // Beats whose every goal is unasked are passed through; after the last comes the choice.
    for (; beat < quest.beats.length; beat++) {
      const b = ir.beats[quest.beats[beat] ?? -1];
      if (b === undefined) continue;
      say(`beat ${b.name}`);
      play(b.steps, isCue);
      pending = goalsOf(b.steps);
      if (pending.length > 0) return;
    }
    run.state = "choice";
    const open = openRoads(ir, quest, world);
    say(`choice ${open.map((r) => r.name).join(" ")}`.trimEnd());
    if (open.length === 0) for (const reason of roadReasons(ir, quest, world)) say(`  ${reason}`);
    for (const r of open) play(r.steps, isCue);
    roads = open.map((road) => ({ road, left: goalsOf(road.steps) }));
  };
  const fits = (g: IrStep | undefined, a: { do: string; target: string }): boolean => g !== undefined && g.args[0] === a.do && g.args[1] === a.target;
  const end = (road: IrEnding): void => {
    run.state = "ended";
    run.road = road.name;
    say(`end ${road.name}`);
    play(road.steps, (kind) => kind !== "cue" && kind !== "goal");
  };

  say(`start ${quest.name}`);
  enter();
  for (const a of script) {
    if (run.state === "ended" || run.state === "lapsed") break;
    if ("wait" in a) {
      run.day += a.wait;
      if (quest.lapseDays !== null && run.day >= quest.lapseDays) {
        run.state = "lapsed";
        say(`lapse day ${run.day}`);
      }
      continue;
    }
    if (run.state === "beat") {
      if (!fits(pending[0], a)) {
        say(`idle ${a.do} ${a.target}`);
        continue;
      }
      say(`goal ${a.do} ${who(a.target, world)}`);
      pending = pending.slice(1);
      if (pending.length === 0) {
        beat++;
        enter();
      }
      continue;
    }
    // In the choice: the act moves every open road whose next goal it is; the first road with none left is taken.
    const moved = roads.filter((r) => fits(r.left[0], a));
    if (moved.length === 0) {
      say(`idle ${a.do} ${a.target}`);
      continue;
    }
    say(`goal ${a.do} ${who(a.target, world)}`);
    for (const r of moved) r.left = r.left.slice(1);
    const done = roads.find((r) => r.left.length === 0);
    if (done !== undefined) end(done.road);
  }
  return run;
}

/** What has fired, for limits (L9): per trigger and scope, the days it fired on. */
export type Fired = Map<string, number[]>;

/**
 * Fires every trigger on an event whose condition is yes and whose limit allows it, on the given day; returns the
 * log lines and records the firing. `once` and `<n> per ever` never fire again; `<n> per <period>` fires at most n
 * times in any window of that many days, counted per scope (`limit town 1 per year`: once a year for each town).
 */
export function fire(ir: IrPackage, event: readonly string[], world: World, day: number, fired: Fired): string[] {
  const log: string[] = [];
  for (const t of ir.triggers) {
    if (t.on.join(" ") !== event.join(" ")) continue;
    if (answer(ir, t.when, null, world) !== "yes") continue;
    const key = `${t.path}|${t.limit?.scope === null || t.limit?.scope === undefined ? "" : (world.scope?.[t.limit.scope] ?? t.limit.scope)}`;
    const before = fired.get(key) ?? [];
    if (!allowed(t, before, day)) {
      log.push(`held ${t.name}`);
      continue;
    }
    fired.set(key, [...before, day]);
    log.push(`fire ${t.name}`);
    for (const id of t.steps) {
      const s = ir.steps[id];
      if (s === undefined || answer(ir, s.when, null, world) !== "yes") continue;
      log.push(cueLine(s, world));
    }
  }
  return log;
}

function allowed(t: IrTrigger, before: readonly number[], day: number): boolean {
  if (t.limit === null) return true;
  const span = t.limit.per === null ? Number.POSITIVE_INFINITY : (PERIODS.get(t.limit.per) ?? Number.POSITIVE_INFINITY);
  const recent = before.filter((d) => day - d < span).length;
  return recent < t.limit.count;
}
