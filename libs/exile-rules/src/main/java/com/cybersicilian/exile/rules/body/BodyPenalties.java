package com.cybersicilian.exile.rules.body;

import java.util.Set;

/**
 * What a hurt body costs (Design tab: The body, the parts table; Sickness). Multipliers are 1 when whole and fall
 * in proportion to injury, down to (1 - the part's max penalty) at zero health.
 * <ul>
 *   <li>Head: blurred vision, slower map and bestiary study.</li>
 *   <li>Torso: less stamina, slower natural healing; fatal at zero.</li>
 *   <li>Arms: weaker swings, slower mining and crafting; a broken arm drops the off-hand.</li>
 *   <li>Legs: slower movement, no parkour moves; a broken leg can't sprint.</li>
 * </ul>
 * Sicknesses multiply on top.
 */
public record BodyPenalties(
        double visionBlur,
        double studySpeed,
        double stamina,
        double healing,
        double swing,
        double work,
        double moveSpeed,
        boolean parkour,
        boolean sprint,
        boolean dropOffhand,
        boolean nausea,
        boolean dead) {

    public static final BodyPenalties NONE =
            new BodyPenalties(0, 1, 1, 1, 1, 1, 1, true, true, false, false, false);

    public static BodyPenalties of(BodyHealth body, Set<Sickness> sick, BodyConfig cfg) {
        return of(body, sick, cfg, Set.of(), Relief.NONE);
    }

    /** Field care halves only this illness's losses. Other causes of nausea and injuries still count. */
    public static BodyPenalties of(BodyHealth body, Sicknesses sick, BodyConfig cfg) {
        return of(body, sick, cfg, Relief.NONE);
    }

    /** Support offsets only wound penalties. Illness, broken limbs and other conditions remain independent. */
    public record Relief(boolean walking, boolean working, boolean grip) {
        public static final Relief NONE = new Relief(false,false,false);
    }

    public static BodyPenalties of(BodyHealth body, Sicknesses sick, BodyConfig cfg, Relief relief) {
        return of(body,sick.current(),cfg,sick.eased(),relief);
    }

    private static BodyPenalties of(BodyHealth body, Set<Sickness> sick, BodyConfig cfg, Set<Sickness> care, Relief relief) {
        double head = body.injury(BodyPart.HEAD);
        double torso = body.injury(BodyPart.TORSO);
        double arms = (body.injury(BodyPart.LEFT_ARM) + body.injury(BodyPart.RIGHT_ARM)) / 2;
        double worstLeg = Math.max(body.injury(BodyPart.LEFT_LEG), body.injury(BodyPart.RIGHT_LEG));
        double legs = (body.injury(BodyPart.LEFT_LEG) + body.injury(BodyPart.RIGHT_LEG)) / 2;

        double stamina = 1 - cfg.torsoStaminaMax() * torso;
        double healing = 1 - cfg.torsoHealingMax() * torso;
        double speed = relief.walking() ? 1 : 1 - cfg.legSpeedMax() * legs;
        boolean nausea = false;
        for (Sickness s : sick) {
            boolean eased = care.contains(s);
            double severity = eased ? 0.5 : 1;
            if (s.slowsHealing) healing *= 1 - severity * (1 - cfg.sickHealingFactor());
            if (s.drainsStamina) stamina *= 1 - severity * (1 - cfg.sickStaminaFactor());
            if (s.slows) speed *= 1 - severity * (1 - cfg.sickSpeedFactor());
            nausea |= s.nausea && !eased;
        }
        boolean legBroken = body.broken(BodyPart.LEFT_LEG) || body.broken(BodyPart.RIGHT_LEG);
        boolean armBroken = body.broken(BodyPart.LEFT_ARM) || body.broken(BodyPart.RIGHT_ARM);
        return new BodyPenalties(
                cfg.headBlurMax() * head,
                1 - cfg.headStudyMax() * head,
                stamina,
                healing,
                1 - cfg.armSwingMax() * arms,
                relief.working() ? 1 : 1 - cfg.armWorkMax() * arms,
                speed,
                worstLeg < cfg.parkourInjuryLimit(),
                !legBroken,
                armBroken && !relief.grip(),
                nausea,
                body.dead());
    }
}
