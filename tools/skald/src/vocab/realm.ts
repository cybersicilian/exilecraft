// exile.realm: exilecraft's vocabulary. A P0 stub with the reward words the sample uses; P1 (#1722) replaces it with
// data checked against the Java enums (Verb, Deed.Kind, Reward, Role), tones and tenors.
import type { Vocabulary } from "../core/compile.ts";

export const realm: Vocabulary = {
  name: "exile.realm",
  rewards: ["coin", "gain", "loss", "title", "heirloom"],
};
