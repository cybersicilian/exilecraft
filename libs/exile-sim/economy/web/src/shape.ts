// Rebuilds the game's economy document (Exile Commons `EconomyView`, version 1) from the database's rows, so the
// page draws a live world exactly as it draws a save file. 64-bit columns arrive as bigint and leave as numbers.
import type {
  EconCaravan, EconDriver, EconGood, EconProcess, EconMarket, EconPerson, EconPrice, EconRecipe, EconRoad, EconTown, EconWorld,
  FactoryLine, FactoryStage, FactoryStore,
} from './module_bindings/types';

export type WorldRow = EconWorld;

export interface Rows {
  worlds: EconWorld[];
  goods: EconGood[];
  towns: EconTown[];
  markets: EconMarket[];
  people: EconPerson[];
  drivers: EconDriver[];
  roads: EconRoad[];
  caravans: EconCaravan[];
  recipes: EconRecipe[];
  processes: EconProcess[];
  prices: EconPrice[];
  lines: FactoryLine[];
  stores: FactoryStore[];
  stages: FactoryStage[];
}

/** The page's snapshot: the same keys the game's economy.json has. */
export interface Snapshot {
  version: 1;
  world: string;
  sample: boolean;
  day: number;
  /** The simulation's time in game ticks. */
  time: number;
  priceLevel: number;
  inflation?: unknown;
  recipes: Record<string, unknown>[];
  goods: { id: string; base: number; kind: string; food: boolean; minTier: string; spoil: number; seasonYield: unknown }[];
  towns: Record<string, unknown>[];
  links: Record<string, unknown>[];
  shipments: Record<string, unknown>[];
  factories: Record<string, unknown>[];
}

/** One day's prices, for the lines over time. */
/** The rules' shift and fixed step times (rules crate `econ::life`), to count a piece's strokes. */
const SHIFT_TICKS = 8000;
const STEP_TICKS = 20;

const PHASES: Record<string, string> = {
  Wake: 'Waking', Market: 'At market', Evening: 'About town', Sleep: 'Asleep', '': '',
};

const words = (id: string): string => id.replace(/_/g, ' ');

/** What a person is doing now, in plain words: their phase, or the step at their work. */
export function doing(p: EconPerson, recipe: EconRecipe | undefined): string {
  if (p.phase !== 'Work') return PHASES[p.phase] ?? p.phase;
  if (!recipe || p.child) return 'Off work';
  const inputs = Object.keys(JSON.parse(recipe.inputs || '{}') as Record<string, number>).sort();
  const input = words(inputs[n(p.stepIndex)] ?? '');
  // the step index counts acts: a load per input, then the strokes, then the take (rules crate `Recipe::acts`)
  const fixed = inputs.length * STEP_TICKS + STEP_TICKS;
  const strokes = Math.max(1, Math.round((SHIFT_TICKS / Math.max(recipe.output, 1e-6) - fixed) / Math.max(1, n(recipe.strokeTicks))));
  switch (p.step) {
    case 'Load': return `Loading ${input}`;
    case 'Wait': return `Waiting for ${input}`;
    case 'Stroke': return `Making ${words(recipe.product)}, stroke ${n(p.stepIndex) - inputs.length + 1} of ${strokes}`;
    case 'Tend': return `Tending the ${words(recipe.product)} as it works`;
    case 'Take': return `Taking a finished ${words(recipe.product)}`;
    default: return 'At work';
  }
}

export interface Day {
  day: number;
  towns: Record<string, Record<string, number>>;
}

function n(v: bigint | number): number {
  if (typeof v === "bigint" && !Number.isSafeInteger(Number(v))) throw Error("Economy value exceeds integer precision");
  return Number(v);
}
const optional = (s?: string): unknown => s ? JSON.parse(s) as unknown : undefined;
const known = (v: number): number | undefined => (v < 0 ? undefined : v);

export function rebuild(rows: Rows, w: EconWorld): { snap: Snapshot; history: Day[] } {
  const mine = <T extends { world: bigint }>(xs: T[]): T[] => xs.filter((x) => x.world === w.id);
  const byTown = <T extends { town: string }>(xs: T[]): Map<string, T[]> => {
    const m = new Map<string, T[]>();
    for (const x of xs) m.set(x.town, [...(m.get(x.town) ?? []), x]);
    return m;
  };
  const markets = byTown(mine(rows.markets));
  const people = byTown(mine(rows.people));
  const drivers = byTown(mine(rows.drivers));
  const recipes = new Map(mine(rows.recipes).map((r) => [r.trade, r]));
  const acts = new Map(mine(rows.processes).map(p => [p.trade,optional(p.acts)]));
  const towns = mine(rows.towns).map((t) => ({
    id: t.town, name: t.name, tier: t.tier, population: t.population, treasury: n(t.treasury), mood: t.mood,
    month: t.month, swing: t.swing, roomVerbs: optional(t.roomVerbs), accounts: optional(t.accounts),
    census: optional(t.census), features: optional(t.features),
    dimension: t.dimension, x: t.x, z: t.z, spent: n(t.spent), alms: n(t.alms), purses: n(t.purses), wages: n(t.wages),
    market: (markets.get(t.town) ?? []).sort((a, b) => a.good.localeCompare(b.good)).map((m) => ({
      good: m.good, stock: m.stock, target: m.target, perDay: m.perDay, makes: m.makes, need: m.need, ratio: m.ratio,
      price: n(m.price), keep: m.keep, asked: m.asked, got: m.got, reserve: m.reserve, met: known(m.met),
    })),
    demand: (drivers.get(t.town) ?? []).map((d) => ({
      trait: d.traitName, people: d.people, adds: JSON.parse(d.adds || '{}') as Record<string, number>, scale: d.scale,
    })),
    people: (people.get(t.town) ?? []).map((p) => ({
      id: p.person, trade: p.trade || undefined, specialist: p.specialist || undefined, child: p.child,
      purse: n(p.purse), wage: n(p.wage), mood: p.mood, needsMet: known(p.needsMet), wantsMet: known(p.wantsMet),
      task: {step: p.step || "Idle",left:n(p.stepLeft),index:n(p.stepIndex)}, phase:p.phase || undefined,
      home: optional(p.home), offset:p.offset, appetite:optional(p.appetite), fed:p.fed,
      level: p.level, made: p.made, doing: doing(p, recipes.get(p.trade)),
    })),
  }));
  const time = n(w.time);
  const snap: Snapshot = {
    factories: [], version: 1, world: w.name, sample: w.sample, day: n(w.day), time, priceLevel: w.priceLevel,
    inflation: optional(w.inflation),
    recipes: [...recipes.values()].map(r => ({ trade:r.trade, product:r.product, output:r.output,
      inputs:optional(r.inputs), strokeTicks:n(r.strokeTicks), offSeason:r.offSeason, surplus:r.surplus, acts:acts.get(r.trade) })),
    goods: mine(rows.goods).map((g) => ({ id: g.good, base: n(g.base), kind: g.kind, food: g.food, minTier: g.minTier, spoil:g.spoil, seasonYield:optional(g.seasonYield) })),
    towns,
    links: mine(rows.roads).map((r) => ({
      pace:r.pace, balances:[n(r.owedAb),n(r.owedBa)], sea:r.sea, pass:r.pass, terrain:r.terrain,
      a: r.a, b: r.b, kind: r.kind, length: r.length, carries: r.carries, cargoPerDay: r.cargoPerDay, owed: n(r.owed),
    })),
    shipments: mine(rows.caravans).map((c) => ({
      from: c.fromTown, to: c.toTown, good: c.good, units: c.cargo,
      received: c.arrived ? c.cargo : 0, paid: n(c.paid), owed: 0, toll: n(c.toll), onRoad: !c.arrived,
      arrivesIn: Math.max(0, n(c.arrives) - time),
    })),
  };
  const ofLine = <T extends { line: bigint; index: number }>(xs: T[], id: bigint): T[] =>
    xs.filter((x) => x.line === id).sort((a, b) => a.index - b.index);
  snap.factories = mine(rows.lines).map((l) => ({
    line: l.line, name: l.name, dimension: l.dimension, x: l.x, z: l.z, held: l.held, seq: n(l.seq),
    stages: ofLine(rows.stages, l.id).map((s) => ({ stage: s.stage, kind: s.kind, running: s.running })),
    stores: ofLine(rows.stores, l.id).map((s) => ({
      store: s.store, good: s.good, amount: s.amount, capacity: s.capacity, whole: s.whole,
    })),
  }));
  const days = new Map<number, Day>();
  for (const p of mine(rows.prices)) {
    const d = n(p.day);
    const e = days.get(d) ?? { day: d, towns: {} };
    (e.towns[p.town] ??= {})[p.good] = n(p.price);
    days.set(d, e);
  }
  return { snap, history: [...days.values()].sort((a, b) => a.day - b.day) };
}
