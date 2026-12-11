// exile.realm: exilecraft's vocabulary. A P0 stub with the reward words the sample uses; P1 (#1722) replaces it with
// data checked against the Java enums (Verb, Deed.Kind, Reward, Role), tones and tenors.
import type { FactRule, Vocabulary } from "../core/compile.ts";
import dialogueTags from "../../../../mods/exile-core/src/main/resources/data/exile_core/exile/characters/dialogue_tags.json" with { type: "json" };

/** Every dialogue tag a character can carry (docs/characters.md § Dialogue tags). */
export const TAGS: ReadonlySet<string> = new Set(dialogueTags.tags.map((t) => t.id));

/**
 * `player.tag <gate>` (#2121): yes when the player's character passes the gate, a line in Exile Core's `TagGate`
 * form (`soldier`, `mage|zealot !notorious`), as `CharacterTags.test` answers it; Skald's `not` and `when any` work
 * on it as on any fact. Every tag it names must be in the table.
 */
export const tagFact: FactRule = (fact) => {
  const terms = fact.words.slice(1);
  if (fact.cmp !== null || terms.length === 0) return "write `player.tag <gate>`, as `player.tag soldier` or `player.tag mage|zealot !notorious`";
  for (const term of terms) {
    for (const tag of (term.startsWith("!") ? term.slice(1) : term).split("|")) {
      if (!/^[a-z0-9_]+$/.test(tag)) return `\`${term}\` is not a tag gate term: tags joined by |, with ! before for none of them`;
      if (!TAGS.has(tag)) return `\`${tag}\` is no dialogue tag (exile/characters/dialogue_tags.json)`;
    }
  }
  return null;
};

/** Quest and trigger events known to exile.realm (including delve.entered, #2391). */
export const EVENTS: readonly string[] = ["lead", "season.turn", "delve.entered"];

/** Role sources known to exile.realm (lead.* and delve.*, #2391). */
export const ROLE_SOURCES: readonly string[] = [
  "lead.patron", "lead.prize", "lead.place", "lead.home", "lead.site", "lead.rival",
  "lead.beast", "lead.claim", "lead.town", "lead.figure", "lead.house",
  "delve.site", "delve.story", "delve.scar.event", "delve.risen", "delve.hoard.lost", "dead.house.living",
];

/** Goal verbs, lowercase of libs/exile-rules Verb.java. */
export const VERBS: readonly string[] = [
  "reach", "talk", "recover", "deliver", "defend", "escort", "slay", "find", "read", "take",
];

/** Deed kinds, exact names of libs/exile-rules Deed.Kind (including DEAD_LAID, SITE_PLUNDERED, #2391). */
export const DEEDS: readonly string[] = [
  "ARTIFACT_RETURNED", "ARTIFACT_KEPT", "ARTIFACT_RANSOMED", "ARTIFACT_LAID",
  "FIGURE_SLAIN", "FIGURE_ATONED",
  "GRUDGE_SETTLED", "WEREGILD_PAID",
  "TOWN_RELIEVED", "TITHE_REMITTED", "PETITION_CARRIED", "UNREST_PUT_DOWN",
  "BETRAYER_EXPOSED", "PROOF_BURIED",
  "CLAIM_PRESSED", "CLAIM_BACKED", "CLAIM_RENOUNCED", "CLAIM_PROVEN",
  "SIDE_TAKEN", "PEACE_CARRIED", "PACT_OFFERED",
  "BARGAIN_KEPT", "BARGAIN_REFUSED",
  "BEAST_SLAIN", "DEAD_LAID", "SITE_PLUNDERED", "OATH_BROKEN",
];

/** Quest tones, lowercase of libs/exile-rules Mood.java. */
export const TONES: readonly string[] = [
  "grim", "wry", "tender", "eerie", "grand", "bitter", "hopeful", "farce",
];

/** Quest tenors, lowercase of libs/exile-rules Tenor.java. */
export const TENORS: readonly string[] = [
  "duty", "ambition", "greed", "grief", "revenge", "mercy", "debt", "truth", "belonging", "faith",
];

export const realm: Vocabulary = {
  name: "exile.realm",
  rewards: ["coin", "gain", "loss", "title", "heirloom"],
  facts: { "player.tag": tagFact },
  events: EVENTS,
  roleSources: ROLE_SOURCES,
  verbs: VERBS,
  deeds: DEEDS,
  tones: TONES,
  tenors: TENORS,
};
