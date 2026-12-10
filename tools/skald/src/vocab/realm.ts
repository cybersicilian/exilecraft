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

export const realm: Vocabulary = {
  name: "exile.realm",
  rewards: ["coin", "gain", "loss", "title", "heirloom"],
  facts: { "player.tag": tagFact },
};
