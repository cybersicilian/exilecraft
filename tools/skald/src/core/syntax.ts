// The syntax tree the parser builds: the language's statements, before lowering to IR.
import type { At } from "./lex.ts";

export type Cmp = ">=" | "<=" | ">" | "<" | "=" | "!=";
export const CMPS: readonly Cmp[] = [">=", "<=", ">", "<", "=", "!="];

/** A condition: a test of a fact, or `not`, `all` and `any` over conditions. */
export type CondAst =
  | (At & { $: "test"; words: string[]; cmp: Cmp | null; value: string | null })
  | (At & { $: "not"; c: CondAst })
  | (At & { $: "all" | "any"; cs: CondAst[] });

/** A statement inside a beat, road or trigger: a goal, cue, deed or reward. */
export interface Step extends At {
  kind: string;
  args: string[];
  when: CondAst | null;
}

export interface Role extends At {
  name: string;
  source: string;
  optional: boolean;
}

export interface Beat extends At {
  name: string;
  steps: Step[];
}

/** A road out of the choice; every road is an ending. `for` names the tenors it plays in. */
export interface Road extends At {
  name: string;
  tenors: string[];
  /** `when <condition>`: the road is offered only where it is yes (a road with none is always offered). */
  when: CondAst | null;
  steps: Step[];
}

export interface Duration extends At {
  text: string;
  days: number;
}

export interface Quest extends At {
  name: string;
  on: string[];
  tones: string[];
  tenors: string[];
  /** `variant of <quest>`: this quest knowingly shares another's flow and roads (V10). */
  variantOf: string | null;
  cast: Role[];
  beats: Beat[];
  choose: (At & { roads: Road[] }) | null;
  lapse: Duration | null;
}

/** How often a trigger may fire: `once`, or a count per period, per scope. */
export interface Limit extends At {
  scope: string | null;
  count: number;
  per: string | null;
}

export interface Trigger extends At {
  name: string;
  on: string[];
  when: CondAst | null;
  limit: Limit | null;
  steps: Step[];
}

export interface PatchOp extends At {
  op: "set" | "disable";
  path: string;
  value: string | null;
}

export interface PackageFile extends At {
  $: "package";
  name: string;
  version: string;
  uses: string[];
  quests: Quest[];
  triggers: Trigger[];
}

export interface PatchFile extends At {
  $: "patch";
  target: string;
  version: string;
  context: { kind: string; value: string };
  ops: PatchOp[];
}

export type SourceFile = PackageFile | PatchFile;
