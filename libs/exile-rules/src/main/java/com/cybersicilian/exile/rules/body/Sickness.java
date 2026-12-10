package com.cybersicilian.exile.rules.body;

import java.util.Locale;
import java.util.Optional;

/**
 * The sicknesses (Design tab: Sickness). Each comes from one system the pack already has and is cured by a different
 * one, so the pack's pieces lean on each other. What each does is a set of factors on the body's penalties.
 */
public enum Sickness {
    /** Raw or spoiled food (meals). Cured by a restorative brew, the purging draught (Alchemy). Slows healing and
     *  turns the stomach. */
    FOOD_POISONING(Source.MEALS, Cure.RESTORATIVE_FLASK, true, false, false, true),
    /** Long stays in polluted air or mining dust (pollution). Cured by sleeping in a good home (homes). Less stamina. */
    LUNG_SICKNESS(Source.POLLUTION, Cure.GOOD_HOME_BED, false, true, false, false),
    /** A wound left untreated (the body). Cured by a medicinal dish (Cooking). Slows healing and movement. */
    INFECTION(Source.WOUNDS, Cure.MEDICINAL_DISH, true, false, true, false),
    /** Working Arcana machines without shielding (Arcana). Cured by a town healer (settlements). Less stamina, slower,
     *  and private hallucinations by how sick you are (Exile Core's {@code ResonanceVisions}, #2421). */
    RESONANCE_SICKNESS(Source.RESONANCE, Cure.TOWN_HEALER, false, true, true, false),
    /** A dose from fission without shielding (Oritech's reactor, #875). Cured by its own brew, the iodine draught
     *  (Alchemy, #1037), not a town healer. Slows healing, drains stamina, turns the stomach. */
    RADIATION_SICKNESS(Source.RADIATION, Cure.IODINE_DRAUGHT, true, true, false, true),
    /** The Deep's pressure (#1170): long under deep water, worse in the dark; and the Welkin's thin air (#1608), worse
     *  each hundred blocks above y 600. Cured by sleeping in a sealed room (homes; the diving bell's recompression),
     *  not by any brew. Slows you and drains stamina. */
    PRESSURE_SICKNESS(Source.DEPTH, Cure.SEALED_ROOM_BED, false, true, true, false),
    /** Mercury and arsenic eaten in food from polluted chunks (#981, {@code Toxins.Body}): it sets in once the body
     *  holds enough and stays while it does. Cured by activated charcoal, the charcoal draught (Alchemy). Drains
     *  stamina, a tremor that slows you, and turns the stomach. */
    METAL_POISONING(Source.MEALS, Cure.CHARCOAL_DRAUGHT, false, true, true, true);

    /** Where a sickness comes from. */
    public enum Source { MEALS, POLLUTION, WOUNDS, RESONANCE, RADIATION, DEPTH }

    /** What cures it; every sickness has a cure from a different system than its source. */
    public enum Cure { RESTORATIVE_FLASK, GOOD_HOME_BED, MEDICINAL_DISH, TOWN_HEALER, IODINE_DRAUGHT, SEALED_ROOM_BED,
        CHARCOAL_DRAUGHT }

    public final Source source;
    public final Cure cure;
    public final boolean slowsHealing;
    public final boolean drainsStamina;
    public final boolean slows;
    public final boolean nausea;

    Sickness(Source source, Cure cure, boolean slowsHealing, boolean drainsStamina, boolean slows, boolean nausea) {
        this.source = source;
        this.cure = cure;
        this.slowsHealing = slowsHealing;
        this.drainsStamina = drainsStamina;
        this.slows = slows;
        this.nausea = nausea;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<Sickness> byId(String id) {
        try {
            return Optional.of(valueOf(id.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
