package com.cybersicilian.exile.rules.body;

import static com.cybersicilian.exile.rules.body.Sickness.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HerbalMedicineTest {
    private static final BodyConfig CFG = BodyConfig.DEFAULTS;
    private final Sicknesses sick = new Sicknesses();
    private final BodyHealth body = BodyHealth.full(0, CFG);

    private BodyPenalties penalties() { return BodyPenalties.of(body, sick, CFG); }

    @Test void fieldCareHalvesTimeLeftAndOnlyItsOwnPenalties() {
        assertFalse(sick.relieve(INFECTION));
        sick.sicken(INFECTION, CFG);
        sick.sicken(LUNG_SICKNESS, CFG);
        sick.tick(300);
        double left = sick.remaining(INFECTION);
        BodyPenalties before = penalties();
        assertTrue(sick.relieve(INFECTION));
        assertFalse(sick.relieve(INFECTION));
        assertEquals(left / 2, sick.remaining(INFECTION));
        assertEquals(left, sick.remaining(LUNG_SICKNESS));
        assertEquals((1 + before.moveSpeed()) / 2, penalties().moveSpeed());
        assertEquals((1 + before.healing()) / 2, penalties().healing());
        assertEquals(before.stamina(), penalties().stamina());
        assertTrue(sick.relieve(LUNG_SICKNESS));
        assertEquals((1 + before.stamina()) / 2, penalties().stamina());
        assertTrue(sick.cure(Cure.MEDICINAL_DISH).contains(INFECTION));
        assertFalse(sick.relieved(INFECTION));
        assertTrue(sick.relieved(LUNG_SICKNESS));
    }

    @Test void nauseaStopsOnlyForTheTreatedCause() {
        sick.sicken(FOOD_POISONING, CFG, 1.5);
        assertTrue(penalties().nausea());
        assertTrue(sick.relieve(FOOD_POISONING));
        assertEquals(CFG.sicknessSeconds() * .75, sick.remaining(FOOD_POISONING));
        assertFalse(penalties().nausea());
        sick.sicken(RADIATION_SICKNESS, CFG);
        assertTrue(penalties().nausea());
        sick.cure(Cure.RESTORATIVE_FLASK);
        assertTrue(penalties().nausea());
    }

    @Test void savedDoseSurvivesReloadAndResetsOnEveryRecoveryPath() {
        sick.restore(INFECTION, 0, 40, true);
        assertFalse(sick.relieve(INFECTION));
        assertEquals(40, sick.remaining(INFECTION));
        sick.tick(40);
        assertFalse(sick.relieved(INFECTION));
        sick.sicken(INFECTION, CFG);
        assertTrue(sick.relieve(INFECTION));
        sick.ease(INFECTION, 0, CFG.sicknessSeconds());
        assertFalse(sick.relieved(INFECTION));
        sick.restore(INFECTION, 0, 70);
        assertTrue(sick.relieve(INFECTION));
        assertEquals(35, sick.remaining(INFECTION));
    }

    @Test void aWardPausesAnOpenWoundWithoutDressingIt() {
        Wounds wounds = new Wounds();
        BodyPart part = BodyPart.LEFT_LEG;
        body.damage(part, body.max(part) - 1);
        double near = CFG.infectionAfterSeconds() - 1;
        assertFalse(wounds.tick(body, near, CFG));
        assertFalse(wounds.tick(body, 300, CFG, () -> 0));
        assertEquals(near, wounds.untreatedSeconds(part));
        assertFalse(wounds.treated(part));
        assertTrue(wounds.tick(body, 1, CFG));
    }
}
