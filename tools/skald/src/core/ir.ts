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
