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
 * A starter material table for artifacts, from docs/progression/material-roles.md. Each row's role is a verb the
 * finished item itself performs: the material's gear role where its signature is a gear verb, else its ingredient role
 * (gold gilds and takes inscription; copper carries power, so it grounds lightning). A material whose only role is
 * outside gear (bone's cupel, lapis's ultramarine, quartz's oscillator) is not an artifact material. The runtime may
 * pass its own table (from the pack's materials data); this one covers every part at Act 0 but the optional gem, so
 * every form can be made in every act.
 */
public final class ArtifactMaterials {
    private ArtifactMaterials() {}

    public static final List<ArtifactMaterial> STARTER = List.of(
            m("oak", "Oak", 0, "a handle whose density sets its grip", "dense_grip", HANDLE, FRAME),
            m("flint", "Flint", 0, "the first edge, knapped by hand", "knapped_edge", HEAD),
            m("stone", "Stone", 0, "the blunt head that breaks what it strikes", "blunt_head", HEAD, PLATE),
            m("leather", "Leather", 0, "light armour that never slows its wearer", "never_slows", CLOTH, BINDING),
            m("cordage", "Cord", 0, "the binding that holds what it ties", "binding", BINDING),
            m("copper", "Copper", 0, "carrying power, so lightning that strikes its bearer goes to ground",
                    "grounded", SETTING, PLATE),
            m("bellbronze", "Bellbronze", 1, "a ring that strikes the enemies nearby", "tolling", HEAD, SETTING),
            m("starglass", "Starglass", 1, "a focus shard, cut whole, that its bearer's spells are cast through",
                    "spell_focus", GEM),
            m("lead", "Lead", 2, "mass that seals and weighs", "heavy", HEAD, PLATE),
            m("silver", "Silver", 2, "bane of the undead", "bane_undead", HEAD, SETTING, PLATE),
            m("gold", "Gold", 2, "gilding that holds an inscription, so enchantments take to it", "gilded",
                    SETTING, PLATE),
            m("rose_gold", "Rose Gold", 2, "luck on what falls", "luck", SETTING),
            m("amethyst", "Amethyst", 2, "tuning", "tuned", GEM),
            m("bronze", "Bronze", 3, "never corroding, wet or dry", "weatherproof", HEAD, PLATE, SETTING),
            m("steel", "Steel", 4, "the quench, the temper and the fold", "tempered", HEAD, PLATE),
            m("scorchsteel", "Scorchsteel", 4, "striking harder at what burns", "scorching", HEAD),
            m("obsidian", "Obsidian", 4, "plates no blast breaks", "blastproof", PLATE),
            m("knightmetal", "Knightmetal", 5, "striking harder at the armoured", "valiant", HEAD, PLATE),
            m("cobalt", "Cobalt", 5, "light, fast heads", "swift_head", HEAD),
            m("manyullyn", "Manyullyn", 5, "each blow in a fight harder than the last", "insatiable", HEAD));

    /**
     * The traits this table's materials carry, one each (rule 11): the ones the runtime adapter implements as
     * {@code artifact_} plus the id. A table the runtime passes brings its own.
     */
    public static final Set<String> TRAITS = Set.of("dense_grip", "knapped_edge", "blunt_head", "never_slows",
            "binding", "grounded", "tolling", "spell_focus", "heavy", "bane_undead", "gilded", "luck", "tuned",
            "weatherproof", "tempered", "scorching", "blastproof", "valiant", "swift_head", "insatiable");

    private static ArtifactMaterial m(String id, String word, int act, String role, String trait, Part... parts) {
        return new ArtifactMaterial(id, word, act, role, trait, Set.of(parts));
    }
}
