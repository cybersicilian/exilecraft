package com.cybersicilian.exile.rules.artifact;

import static com.cybersicilian.exile.rules.artifact.Part.BINDING;
import static com.cybersicilian.exile.rules.artifact.Part.CLOTH;
import static com.cybersicilian.exile.rules.artifact.Part.FRAME;
import static com.cybersicilian.exile.rules.artifact.Part.GEM;
import static com.cybersicilian.exile.rules.artifact.Part.HANDLE;
import static com.cybersicilian.exile.rules.artifact.Part.HEAD;
import static com.cybersicilian.exile.rules.artifact.Part.PLATE;
import static com.cybersicilian.exile.rules.artifact.Part.SETTING;

import java.util.List;
import java.util.Set;

/**
 * A starter material table for artifacts, from the role table in docs/progression/material-roles.md: each row's role
 * is the material's signature verb there. The runtime may pass its own table (from the pack's materials data); this
 * one covers every part at Act 0 so every form can be made in every act.
 */
public final class ArtifactMaterials {
    private ArtifactMaterials() {}

    public static final List<ArtifactMaterial> STARTER = List.of(
            m("oak", "Oak", 0, "a handle whose density sets its grip", "dense_grip", HANDLE, FRAME),
            m("flint", "Flint", 0, "the first edge, knapped by hand", "knapped_edge", HEAD),
            m("stone", "Stone", 0, "the blunt head that breaks what it strikes", "blunt_head", HEAD, PLATE),
            m("bone", "Bone", 0, "the cupel that refines silver", "cupel", HANDLE, PLATE),
            m("leather", "Leather", 0, "light armour that never slows its wearer", "never_slows", CLOTH, BINDING),
            m("cordage", "Cord", 0, "the binding that holds what it ties", "binding", BINDING),
            m("copper", "Copper", 0, "carrying power", "carries_power", SETTING, PLATE),
            m("bellbronze", "Bellbronze", 1, "a ring that strikes the enemies nearby", "tolling", HEAD, SETTING),
            m("starglass", "Starglass", 1, "the first star-stuff, cut whole into focus shards", "focus_shard", GEM),
            m("lead", "Lead", 2, "mass that seals and weighs", "heavy", HEAD, PLATE),
            m("silver", "Silver", 2, "bane of the undead", "bane_undead", HEAD, SETTING, PLATE),
            m("gold", "Gold", 2, "the noble half that piglins barter for", "noble", SETTING, PLATE),
            m("rose_gold", "Rose Gold", 2, "luck on what falls", "luck", SETTING),
            m("amethyst", "Amethyst", 2, "tuning", "tuned", GEM),
            m("bronze", "Bronze", 3, "never corroding, wet or dry", "weatherproof", HEAD, PLATE, SETTING),
            m("lapis", "Lapis", 3, "ultramarine, the blue of rare ink", "ultramarine", GEM),
            m("steel", "Steel", 4, "the quench, the temper and the fold", "tempered", HEAD, PLATE),
            m("scorchsteel", "Scorchsteel", 4, "striking harder at what burns", "scorching", HEAD),
            m("obsidian", "Obsidian", 4, "plates no blast breaks", "blastproof", PLATE),
            m("quartz", "Quartz", 4, "the oscillator that keeps time", "oscillator", GEM),
            m("knightmetal", "Knightmetal", 5, "striking harder at the armoured", "valiant", HEAD, PLATE),
            m("cobalt", "Cobalt", 5, "light, fast heads", "swift_head", HEAD),
            m("manyullyn", "Manyullyn", 5, "each blow in a fight harder than the last", "insatiable", HEAD));

    private static ArtifactMaterial m(String id, String word, int act, String role, String trait, Part... parts) {
        return new ArtifactMaterial(id, word, act, role, trait, Set.of(parts));
    }
}
