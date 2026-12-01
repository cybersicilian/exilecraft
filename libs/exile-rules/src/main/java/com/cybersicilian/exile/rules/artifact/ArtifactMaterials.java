package com.cybersicilian.exile.rules.artifact;

import static com.cybersicilian.exile.rules.artifact.ArtifactForm.Family.ACCESSORY;
import static com.cybersicilian.exile.rules.artifact.ArtifactForm.Family.ARMOUR;
import static com.cybersicilian.exile.rules.artifact.ArtifactForm.Family.ARMS;
import static com.cybersicilian.exile.rules.artifact.ArtifactForm.Family.REGALIA;
import static com.cybersicilian.exile.rules.artifact.Part.BINDING;
import static com.cybersicilian.exile.rules.artifact.Part.CLOTH;
import static com.cybersicilian.exile.rules.artifact.Part.FRAME;
import static com.cybersicilian.exile.rules.artifact.Part.GEM;
import static com.cybersicilian.exile.rules.artifact.Part.HANDLE;
import static com.cybersicilian.exile.rules.artifact.Part.HEAD;
import static com.cybersicilian.exile.rules.artifact.Part.PLATE;
import static com.cybersicilian.exile.rules.artifact.Part.SETTING;

import com.cybersicilian.exile.rules.artifact.ArtifactForm.Family;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A starter material table for artifacts, from docs/progression/material-roles.md. Each row's role is a verb the
 * finished item itself performs: the material's gear role where its signature is a gear verb, else its ingredient role
 * (gold gilds and takes inscription; copper carries power, so it grounds lightning). A material whose only role is
 * outside gear (bone's cupel, lapis's ultramarine, quartz's oscillator) is not an artifact material. Each row words
 * its role for the form families it makes sense on, and leaves out the rest (#1425). The runtime may pass its own
 * table (from the pack's materials data); this one covers every part at Act 0 but the optional gem, so every form can
 * be made in every act.
 */
public final class ArtifactMaterials {
    private ArtifactMaterials() {}

    public static final List<ArtifactMaterial> STARTER = List.of(
            m("oak", "Oak", 0, "a handle whose density sets its grip", "dense_grip",
                    Map.of(ARMS, "a handle whose density sets its grip",
                            REGALIA, "a body so dense its sound carries twice as far"), HANDLE, FRAME),
            m("flint", "Flint", 0, "the first edge, knapped by hand", "knapped_edge",
                    Map.of(ARMS, "the first edge, knapped by hand"), HEAD),
            m("stone", "Stone", 0, "the blunt head that breaks what it strikes", "blunt_head",
                    Map.of(ARMS, "the blunt head that breaks what it strikes",
                            ARMOUR, "a weight no blow can rock",
                            REGALIA, "a weight no hand can tip from where it stands"), HEAD, PLATE),
            m("leather", "Leather", 0, "light armour that never slows its wearer", "never_slows",
                    Map.of(ARMOUR, "light armour that never slows its wearer",
                            ACCESSORY, "a strap so light it never slows its wearer"), CLOTH, BINDING),
            m("cordage", "Cord", 0, "the binding that holds what it ties", "binding",
                    Map.of(ARMS, "the binding that holds what it ties",
                            ARMOUR, "straps that hold however it is struck"), BINDING),
            m("copper", "Copper", 0, "carrying power, so lightning that strikes its bearer goes to ground",
                    "grounded", every("carrying power, so lightning that strikes its bearer goes to ground",
                            REGALIA, "carrying power, so lightning that strikes near it goes to ground"),
                    SETTING, PLATE),
            m("bellbronze", "Bellbronze", 1, "a ring that strikes the enemies nearby", "tolling",
                    Map.of(ARMS, "a ring on every blow that strikes the enemies nearby",
                            ACCESSORY, "a ring, when its wearer is struck, that strikes the enemies nearby",
                            REGALIA, "a toll, when it is struck, that staggers the enemies nearby"), HEAD, SETTING),
            m("starglass", "Starglass", 1, "a focus shard, cut whole, that its bearer's spells are cast through",
                    "spell_focus", every("a focus shard, cut whole, that its bearer's spells are cast through"), GEM),
            m("lead", "Lead", 2, "mass that seals and weighs", "heavy",
                    Map.of(ARMS, "mass that weighs on every blow",
                            ARMOUR, "mass that will not be knocked back",
                            REGALIA, "mass that seals whatever it is set over"), HEAD, PLATE),
            m("silver", "Silver", 2, "bane of the undead", "bane_undead",
                    Map.of(ARMS, "bane of the undead, striking them harder",
                            ARMOUR, "bane of the undead, whose blows land light on it",
                            ACCESSORY, "bane of the undead, who shy from its wearer",
                            REGALIA, "bane of the undead, so none rises where it is kept"), HEAD, SETTING, PLATE),
            m("gold", "Gold", 2, "gilding that holds an inscription, so enchantments take to it", "gilded",
                    every("gilding that holds an inscription, so enchantments take to it",
                            REGALIA, "gilding that holds an inscription, so its house's oath stays written on it"),
                    SETTING, PLATE),
            m("rose_gold", "Rose Gold", 2, "luck on what falls", "luck",
                    Map.of(ACCESSORY, "luck on what falls",
                            REGALIA, "luck on what falls to its keeper's house"), SETTING),
            m("amethyst", "Amethyst", 2, "tuning", "tuned", every("tuning"), GEM),
            m("bronze", "Bronze", 3, "never corroding, wet or dry", "weatherproof",
                    every("never corroding, wet or dry"), HEAD, PLATE, SETTING),
            m("steel", "Steel", 4, "the quench, the temper and the fold", "tempered",
                    Map.of(ARMS, "the quench, the temper and the fold, so its edge holds",
                            ARMOUR, "the quench and the temper, so its plate keeps its shape"), HEAD, PLATE),
            m("scorchsteel", "Scorchsteel", 4, "striking harder at what burns", "scorching",
                    Map.of(ARMS, "striking harder at what burns"), HEAD),
            m("obsidian", "Obsidian", 4, "plates no blast breaks", "blastproof",
                    Map.of(ARMOUR, "plates no blast breaks", REGALIA, "a body no blast breaks"), PLATE),
            m("knightmetal", "Knightmetal", 5, "striking harder at the armoured", "valiant",
                    Map.of(ARMS, "striking harder at the armoured",
                            ARMOUR, "turning the blows of the armoured"), HEAD, PLATE),
            m("cobalt", "Cobalt", 5, "light, fast heads", "swift_head", Map.of(ARMS, "light, fast heads"), HEAD),
            m("manyullyn", "Manyullyn", 5, "each blow in a fight harder than the last", "insatiable",
                    Map.of(ARMS, "each blow in a fight harder than the last"), HEAD));

    /**
     * The traits this table's materials carry, one each (rule 11): the ones the runtime adapter implements as
     * {@code artifact_} plus the id, per form family. A table the runtime passes brings its own. A form whose main
     * material has no wording for its family carries {@code artifact_} plus its own verb id instead.
     */
    public static final Set<String> TRAITS = Set.of("dense_grip", "knapped_edge", "blunt_head", "never_slows",
            "binding", "grounded", "tolling", "spell_focus", "heavy", "bane_undead", "gilded", "luck", "tuned",
            "weatherproof", "tempered", "scorching", "blastproof", "valiant", "swift_head", "insatiable");

    private static ArtifactMaterial m(String id, String word, int act, String role, String trait,
                                      Map<Family, String> uses, Part... parts) {
        return new ArtifactMaterial(id, word, act, role, trait, uses, Set.of(parts));
    }

    /** The same wording on every family. */
    private static Map<Family, String> every(String use) {
        Map<Family, String> out = new EnumMap<>(Family.class);
        for (Family f : Family.values()) out.put(f, use);
        return out;
    }

    /** The same wording on every family but one, which has its own. */
    private static Map<Family, String> every(String use, Family except, String own) {
        Map<Family, String> out = every(use);
        out.put(except, own);
        return out;
    }
}
