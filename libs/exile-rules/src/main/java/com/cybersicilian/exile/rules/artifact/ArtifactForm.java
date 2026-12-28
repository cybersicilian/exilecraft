package com.cybersicilian.exile.rules.artifact;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What an artifact is (docs/realms.md R9), and so how its stats are made. The first of {@link #parts} is its main part:
 * that part's material gives the artifact trait, worded for the form's {@link Family}. A form that takes a
 * {@link Part#GEM} takes it optionally. Unasked, a seed rolls forms by {@link #weight}: arms and accessories more
 * often than any one relic, so no single relic (a book, say) crowds the ledger.
 */
public enum ArtifactForm {
    BLADE("Blade", Kind.LEGENDARY, Family.ARMS, 3, List.of(Part.HEAD, Part.BINDING, Part.HANDLE), true, List.of(),
            new Verb("cut", "it cuts clean and keeps its edge")),
    AXE("Axe", Kind.LEGENDARY, Family.ARMS, 2, List.of(Part.HEAD, Part.BINDING, Part.HANDLE), false, List.of(),
            new Verb("fell", "it bites deep, into timber or into a foe")),
    HELM("Helm", Kind.LEGENDARY, Family.ARMOUR, 2, List.of(Part.PLATE, Part.BINDING), true, List.of(),
            new Verb("ward", "it turns the blows aimed at its wearer's head")),
    RING("Ring", Kind.ACCESSORY, Family.ACCESSORY, 2, List.of(Part.SETTING), true,
            List.of(AccessoryAffix.LUCKY, AccessoryAffix.SWIFT, AccessoryAffix.REACHING, AccessoryAffix.QUARRYING),
            new Verb("bind", "it never slips from the hand it was given to")),
    AMULET("Amulet", Kind.ACCESSORY, Family.ACCESSORY, 2, List.of(Part.SETTING, Part.BINDING), true,
            List.of(AccessoryAffix.HEARTY, AccessoryAffix.STEADY, AccessoryAffix.SUREFOOTED,
                    AccessoryAffix.DEEP_BREATH),
            new Verb("keep", "it lies warm over its wearer's heart")),
    CROWN("Crown", Kind.REGALIA, Family.REGALIA, 1, List.of(Part.SETTING), true, List.of(AccessoryAffix.HEARTY, AccessoryAffix.STEADY, AccessoryAffix.LUCKY),
            new Verb("command", "a house's vassals answer to whoever wears it")),
    CHALICE("Chalice", Kind.REGALIA, Family.REGALIA, 1, List.of(Part.SETTING), true, List.of(AccessoryAffix.LUCKY, AccessoryAffix.HEARTY, AccessoryAffix.DEEP_BREATH),
            new Verb("purify", "a brew poured into it comes out purified")),
    IDOL("Idol", Kind.REGALIA, Family.REGALIA, 1, List.of(Part.PLATE), true, List.of(AccessoryAffix.STEADY, AccessoryAffix.QUARRYING, AccessoryAffix.HEARTY),
            new Verb("hallow", "the room it stands in keeps as a shrine")),
    BANNER("Banner", Kind.REGALIA, Family.REGALIA, 1, List.of(Part.CLOTH, Part.HANDLE), false,
            List.of(AccessoryAffix.SUREFOOTED, AccessoryAffix.STEADY, AccessoryAffix.SWIFT), new Verb("steady", "a town's levies hold their ground under it")),
    BOOK("Book", Kind.REGALIA, Family.REGALIA, 1, List.of(Part.CLOTH, Part.SETTING), false,
            List.of(AccessoryAffix.REACHING, AccessoryAffix.LUCKY, AccessoryAffix.QUARRYING), new Verb("recall", "read aloud in a ruin, it names what the ruin was")),
    INSTRUMENT("Horn", Kind.REGALIA, Family.REGALIA, 1, List.of(Part.FRAME, Part.SETTING), false,
            List.of(AccessoryAffix.SWIFT, AccessoryAffix.REACHING, AccessoryAffix.SUREFOOTED),
            new Verb("rally", "sounded, it calls its house's people to the one who plays it"));

    /** The sum of every form's {@link #weight}. */
    public static final int TOTAL_WEIGHT = Arrays.stream(values()).mapToInt(f -> f.weight).sum();

    /** How an artifact's stats are made. */
    public enum Kind {
        /** Weapons, tools and armour: a legendary under the prefab contract (gear call 10). */
        LEGENDARY,
        /** Rings, amulets and trinkets: an accessory that rolls the pack's accessory affixes. */
        ACCESSORY,
        /** Regalia and relics: one verb plus a small passive. */
        REGALIA
    }

    /**
     * What a material's role is worded for (#1425): a material says what it does on each family it makes sense on,
     * and a trait never borrows another family's words (no armour trait on a book, no weapon trait on a crown).
     */
    public enum Family {
        /** Weapons and tools: blades, axes. */
        ARMS,
        /** Worn armour: helms. */
        ARMOUR,
        /** Rings and amulets. */
        ACCESSORY,
        /** Regalia and relics: crowns, chalices, idols, banners, books, horns. */
        REGALIA
    }

    /** A form's verb: what it does, not a number. */
    public record Verb(String id, String text) {}

    /** How a name calls it. */
    public final String noun;
    public final Kind kind;
    /** What its main material's role is worded for. */
    public final Family family;
    /** How often a seed rolls it when no form is asked for, against {@link #TOTAL_WEIGHT}. */
    public final int weight;
    /** The parts it is made of, main part first. */
    public final List<Part> parts;
    /** Whether a gem may be set in it. */
    public final boolean takesGem;
    /** The accessory affixes its affixes (accessory) or passive (regalia) are rolled from; empty for legendaries. */
    public final List<AccessoryAffix> affixes;
    /**
     * Its own verb: a relic's one verb ({@link Kind#REGALIA}), and for every form the flavour its trait falls back to
     * when its main material's role has no wording for its {@link #family}.
     */
    public final Verb verb;

    ArtifactForm(String noun, Kind kind, Family family, int weight, List<Part> parts, boolean takesGem,
                 List<AccessoryAffix> affixes, Verb verb) {
        this.noun = noun;
        this.kind = kind;
        this.family = family;
        this.weight = weight;
        this.parts = parts;
        this.takesGem = takesGem;
        this.affixes = affixes;
        this.verb = verb;
    }

    public Part mainPart() { return parts.get(0); }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** The form a roll in {@code 0..TOTAL_WEIGHT-1} lands on, by weight. */
    public static ArtifactForm byWeight(int roll) {
        for (ArtifactForm f : values()) if ((roll -= f.weight) < 0) return f;
        throw new IllegalArgumentException("roll past the total weight: " + roll);
    }
}
