// The IR: flat tables of records indexed by integer id, so an interpreter walks arrays instead of text.
// Conditions and flow use the types Curve emits (curve/skald.d.mts), so the checker reads the IR as it is.
import type { CurveCond, CurveFlow } from "../../curve/skald.mjs";
import type { Cmp, Limit, PatchOp } from "./syntax.ts";

export const IR_SCHEMA = "skald.ir/0";

/** A fact the runtime is asked about: its words (`unrest town`), and a comparison if it has one. */
export interface IrFact {
  id: number;
  words: string[];
  cmp: Cmp | null;
  value: string | null;
}

export interface IrCond {
  id: number;
  cond: CurveCond;
  line: number;
}

/** A goal, cue, deed or reward. `path` is its stable id, which patches name. */
export interface IrStep {
  id: number;
  path: string;
  kind: string;
  args: string[];
  when: number | null;
  line: number;
}

export interface IrBeat {
  id: number;
  path: string;
  name: string;
  steps: number[];
  line: number;
}

/** A road out of the choice; every road is an ending. */
export interface IrEnding {
  id: number;
  path: string;
  name: string;
  tenors: string[];
  /** A row of the conditions table: the road is offered only where it is yes. Null: always offered. */
  when: number | null;
  steps: number[];
  line: number;
}

export interface IrRole {
  name: string;
  source: string;
  optional: boolean;
}

export interface IrQuest {
  id: number;
  path: string;
  name: string;
  on: string[];
  tones: string[];
  tenors: string[];
  /** The quest this one says it is a `variant of`, or null (V10). */
  variantOf: string | null;
  cast: IrRole[];
  beats: number[];
  endings: number[];
  lapseDays: number | null;
  /** The beats in order, then a choice over the endings: Curve's `Flow`. */
  flow: CurveFlow;
  line: number;
}

export interface IrTrigger {
  id: number;
  path: string;
  name: string;
  on: string[];
  when: number | null;
  limit: Omit<Limit, "line"> | null;
  steps: number[];
  line: number;
}

export type PartTable = "quests" | "beats" | "endings" | "steps" | "triggers";

export interface IrPackage {
  $: "package";
  schema: typeof IR_SCHEMA;
  name: string;
  version: string;
  uses: string[];
  facts: IrFact[];
  conds: IrCond[];
  steps: IrStep[];
  beats: IrBeat[];
  endings: IrEnding[];
  quests: IrQuest[];
  triggers: IrTrigger[];
  /** Every named part by its stable path, for patches. */
  parts: Record<string, { table: PartTable; id: number }>;
  /** sha256 of the IR without positions or this field. */
  hash: string;
}

export interface IrPatch {
  $: "patch";
  schema: typeof IR_SCHEMA;
  target: string;
  version: string;
  context: { kind: string; value: string };
  ops: PatchOp[];
  hash: string;
}

export type IrFile = IrPackage | IrPatch;

/** A cue's words by what they are. A letter names who writes it before who reads it; every other cue names one. */
export interface CueParts {
  kind: string;
  from: string | null;
  to: string;
  key: string;
  roles: string[];
  /** Where `to` and `key` sit in the step's arguments, for patches. */
  at: { to: number; key: number };
}

export function cueParts(args: readonly string[]): CueParts {
  const kind = args[0] ?? "";
  const o = kind === "letter" ? 1 : 0;
  return { kind, from: o === 1 ? (args[1] ?? "") : null, to: args[1 + o] ?? "", key: args[2 + o] ?? "", roles: args.slice(3 + o), at: { to: 1 + o, key: 2 + o } };
}
