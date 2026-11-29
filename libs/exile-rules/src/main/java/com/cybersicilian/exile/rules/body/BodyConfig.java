package com.cybersicilian.exile.rules.body;

/**
 * Every tunable number of the body and sickness rules (Design tab: The body; Sickness). Health is in half-hearts,
 * as First Aid counts it. Penalties are the most a part can take off at zero health; a hurt part takes off a share
 * in proportion to how hurt it is. Times are in seconds.
 */
public record BodyConfig(
        // Base health per part, before Vitality.
        int headHealth,
        int torsoHealth,
        int armHealth,
        int legHealth,
        // Hit location (fractions of body height measured from the feet).
        double headLine,
        double torsoLine,
        double armShare,
        // Penalties at zero health.
        double headBlurMax,
        double headStudyMax,
        double torsoStaminaMax,
        double torsoHealingMax,
        double armSwingMax,
        double armWorkMax,
        double legSpeedMax,
        double parkourInjuryLimit,
        // Treatments.
        double bandageHeal,
        double splintHeal,
        double restHealPerMinute,
        double restDelaySeconds,
        double bedHealShare,
        double bedGoodHomeScore,
        double woundLine,
        // Sickness.
        double infectionAfterSeconds,
        double sicknessSeconds,
        double sickHealingFactor,
        double sickStaminaFactor,
        double sickSpeedFactor,
        // Exposure (pollution, Resonance) fades this much per second when not topped up.
        double exposureDecayPerSecond) {

    public static final BodyConfig DEFAULTS = new BodyConfig(
            4, 6, 4, 8,          // First Aid's defaults; a leg is First Aid's leg plus foot
            0.80, 0.45, 0.30,
            0.60, 0.50,          // head: blur, study speed
            0.50, 0.60,          // torso: stamina, natural healing
            0.50, 0.50,          // arms: swing damage, mining and crafting speed
            0.50, 0.25,          // legs: movement speed; parkour stops once a leg is a quarter hurt
            3.0, 1.0,
            1.0, 30.0,
            0.50, 60.0,          // a bed heals half the missing torso health; full at the home score that gives half the home bonus
            0.75,                // a part under 75% is a wound that can fester
            600.0,               // ten minutes untreated and a wound turns infected
            1200.0,              // a sickness runs twenty minutes if never cured
            0.5, 0.75, 0.9,
            1.0 / 1800);         // half an hour away from smoke and machines clears a full exposure bar
}
