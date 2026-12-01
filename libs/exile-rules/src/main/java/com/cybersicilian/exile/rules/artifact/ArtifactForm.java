package com.cybersicilian.exile.rules.artifact;

import java.util.List;
import java.util.Locale;

/**
 * What an artifact is (docs/realms.md R9), and so how its stats are made. The first of {@link #parts} is its main part:
 * that part's material gives the artifact trait. A form that takes a {@link Part#GEM} takes it optionally.
 */
public enum ArtifactForm {
    BLADE("Blade", Kind.LEGENDARY, List.of(Part.HEAD, Part.BINDING, Part.HANDLE), true, List.of(), null),
    AXE("Axe", Kind.LEGENDARY, List.of(Part.HEAD, Part.BINDING, Part.HANDLE), false, List.of(), null),
    HELM("Helm", Kind.LEGENDARY, List.of(Part.PLATE, Part.BINDING), true, List.of(), null),
    RING("Ring", Kind.ACCESSORY, List.of(Part.SETTING), true,
            List.of(AccessoryAffix.LUCKY, AccessoryAffix.SWIFT, AccessoryAffix.REACHING,
                    AccessoryAffix.QUARRYING), null),
    AMULET("Amulet", Kind.ACCESSORY, List.of(Part.SETTING, Part.BINDING), true,
            List.of(AccessoryAffix.HEARTY, AccessoryAffix.STEADY, AccessoryAffix.SUREFOOTED,
                    AccessoryAffix.DEEP_BREATH), null),
    CROWN("Crown", Kind.REGALIA, List.of(Part.SETTING), true, List.of(AccessoryAffix.HEARTY),
            new Verb("command", "a house's vassals answer to whoever wears it")),
    CHALICE("Chalice", Kind.REGALIA, List.of(Part.SETTING), true, List.of(AccessoryAffix.LUCKY),
            new Verb("purify", "a brew poured into it comes out purified")),
    IDOL("Idol", Kind.REGALIA, List.of(Part.PLATE), true, List.of(AccessoryAffix.STEADY),
            new Verb("hallow", "the room it stands in keeps as a shrine")),
    BANNER("Banner", Kind.REGALIA, List.of(Part.CLOTH, Part.HANDLE), false, List.of(AccessoryAffix.SUREFOOTED),
            new Verb("steady", "a town's levies hold their ground under it")),
    BOOK("Book", Kind.REGALIA, List.of(Part.CLOTH, Part.SETTING), false, List.of(AccessoryAffix.REACHING),
            new Verb("recall", "read aloud in a ruin, it names what the ruin was")),
    INSTRUMENT("Horn", Kind.REGALIA, List.of(Part.FRAME, Part.SETTING), false, List.of(AccessoryAffix.SWIFT),
            new Verb("rally", "sounded, it calls its house's people to the one who plays it"));

    /** How an artifact's stats are made. */
    public enum Kind {
        /** Weapons, tools and armour: a legendary under the prefab contract (gear call 10). */
        LEGENDARY,
        /** Rings, amulets and trinkets: an accessory that rolls the pack's accessory affixes. */
        ACCESSORY,
        /** Regalia and relics: one verb plus a small passive. */
        REGALIA
    }

    /** A relic's one verb: what it does, not a number. */
    public record Verb(String id, String text) {}

    /** How a name calls it. */
    public final String noun;
    public final Kind kind;
    /** The parts it is made of, main part first. */
    public final List<Part> parts;
    /** Whether a gem may be set in it. */
    public final boolean takesGem;
    /** The accessory affixes its affixes (accessory) or passive (regalia) are rolled from; empty for legendaries. */
    public final List<AccessoryAffix> affixes;
    /** A relic's verb; null unless {@link Kind#REGALIA}. */
    public final Verb verb;

    ArtifactForm(String noun, Kind kind, List<Part> parts, boolean takesGem, List<AccessoryAffix> affixes, Verb verb) {
        this.noun = noun;
        this.kind = kind;
        this.parts = parts;
        this.takesGem = takesGem;
        this.affixes = affixes;
        this.verb = verb;
    }

    public Part mainPart() { return parts.get(0); }

    public String id() { return name().toLowerCase(Locale.ROOT); }
}
