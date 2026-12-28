package com.cybersicilian.exile.rules.body;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.body.BodyPart.Side;
import com.cybersicilian.exile.rules.body.HitLocator.Hit;
import com.cybersicilian.exile.rules.body.Treatments.Treatment;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BodyTest {
    static final BodyConfig CFG = BodyConfig.DEFAULTS;

    @Test
    void sixPartsAndTheBonusAddsToEach() {
        assertEquals(6, BodyPart.values().length);
        BodyHealth b = BodyHealth.full(0, CFG);
        assertEquals(4, b.max(BodyPart.HEAD));
        assertEquals(6, b.max(BodyPart.TORSO));
        assertEquals(4, b.max(BodyPart.LEFT_ARM));
        assertEquals(8, b.max(BodyPart.RIGHT_LEG));
        BodyHealth v = BodyHealth.full(3, CFG);
        for (BodyPart p : BodyPart.values()) assertEquals(b.max(p) + 3, v.max(p), p.id());
    }

    @Test
    void raisingTheMaximumKeepsMissingHealth() {
        BodyHealth b = BodyHealth.full(0, CFG);
        b.damage(BodyPart.HEAD, 2);
        b.setMax(BodyPart.HEAD, 5);
        assertEquals(3, b.health(BodyPart.HEAD), 1e-9);
    }

    @Test
    void armourCoversOnlyItsPart() {
        assertTrue(BodyPart.HEAD.coveredBy(BodyPart.ArmorSlot.HEAD));
        assertFalse(BodyPart.HEAD.coveredBy(BodyPart.ArmorSlot.CHEST));
        assertTrue(BodyPart.LEFT_ARM.coveredBy(BodyPart.ArmorSlot.CHEST));
        assertTrue(BodyPart.RIGHT_LEG.coveredBy(BodyPart.ArmorSlot.FEET));
        assertFalse(BodyPart.TORSO.coveredBy(BodyPart.ArmorSlot.LEGS));
        assertTrue(BodyPart.TORSO.fatalAtZero());
        assertFalse(BodyPart.HEAD.fatalAtZero());
    }

    @Test
    void hitsLandByHeightAndSide() {
        assertEquals(BodyPart.HEAD, HitLocator.directional(Hit.at(0.9, Side.LEFT, 0.9), CFG));
        assertEquals(BodyPart.TORSO, HitLocator.directional(Hit.at(0.6, Side.LEFT, 0.9), CFG));
        assertEquals(BodyPart.LEFT_ARM, HitLocator.directional(Hit.at(0.6, Side.LEFT, 0.1), CFG));
        assertEquals(BodyPart.RIGHT_ARM, HitLocator.directional(Hit.at(0.6, Side.RIGHT, 0.1), CFG));
        assertEquals(BodyPart.RIGHT_LEG, HitLocator.directional(Hit.at(0.2, Side.RIGHT, 0.5), CFG));
        BodyPart front = HitLocator.directional(Hit.at(0.1, Side.NONE, 0.7), CFG);
        assertEquals(BodyPart.RIGHT_LEG, front, "straight ahead picks a side by the roll");
        assertEquals(Side.NONE, HitLocator.sideOf(0.05));
        assertEquals(Side.RIGHT, HitLocator.sideOf(0.7));
        assertEquals(Side.LEFT, HitLocator.sideOf(-0.7));
    }

    @Test
    void fallsGoToLegsStarvingToTorsoAndUnlocatedSpreads() {
        BodyHealth b = BodyHealth.full(0, CFG);
        assertEquals(Map.of(BodyPart.LEFT_LEG, 0.5, BodyPart.RIGHT_LEG, 0.5), HitLocator.locate(Hit.fall(), b, CFG));
        assertEquals(Map.of(BodyPart.TORSO, 1.0), HitLocator.locate(Hit.starvation(), b, CFG));
        Map<BodyPart, Double> spread = HitLocator.locate(Hit.unlocated(), b, CFG);
        assertEquals(6, spread.size());
        assertEquals(1.0, spread.values().stream().mapToDouble(Double::doubleValue).sum(), 1e-9);
        assertEquals(8.0 / 34, spread.get(BodyPart.LEFT_LEG), 1e-9);
    }

    @Test
    void penaltiesFollowThePartsTable() {
        BodyHealth b = BodyHealth.full(0, CFG);
        assertEquals(BodyPenalties.NONE, BodyPenalties.of(b, Set.of(), CFG));

        b.damage(BodyPart.HEAD, 2); // half
        b.damage(BodyPart.LEFT_ARM, 4); // broken
        b.damage(BodyPart.RIGHT_LEG, 8); // broken
        b.damage(BodyPart.TORSO, 3); // half
        BodyPenalties p = BodyPenalties.of(b, Set.of(), CFG);
        assertEquals(0.30, p.visionBlur(), 1e-9);
        assertEquals(0.75, p.studySpeed(), 1e-9);
        assertEquals(0.75, p.stamina(), 1e-9);
        assertEquals(0.70, p.healing(), 1e-9);
        assertEquals(0.75, p.swing(), 1e-9, "one broken arm of two");
        assertEquals(0.75, p.work(), 1e-9);
        assertEquals(0.75, p.moveSpeed(), 1e-9);
        assertTrue(p.dropOffhand(), "a broken arm drops the off-hand");
        assertFalse(p.sprint(), "a broken leg can't sprint");
        assertFalse(p.parkour());
        assertFalse(p.dead());

        b.damage(BodyPart.TORSO, 10);
        assertTrue(BodyPenalties.of(b, Set.of(), CFG).dead(), "the torso is fatal at zero");
    }

    @Test
    void aLightlyHurtLegStillParkoursButALameOneDoesNot() {
        BodyHealth b = BodyHealth.full(0, CFG);
        b.damage(BodyPart.LEFT_LEG, 1);
        assertTrue(BodyPenalties.of(b, Set.of(), CFG).parkour());
        b.damage(BodyPart.LEFT_LEG, 2);
        BodyPenalties p = BodyPenalties.of(b, Set.of(), CFG);
        assertFalse(p.parkour());
        assertTrue(p.sprint());
    }

    @Test
    void sicknessesMultiplyOnTop() {
        BodyHealth b = BodyHealth.full(0, CFG);
        BodyPenalties p = BodyPenalties.of(b, EnumSet.of(Sickness.FOOD_POISONING, Sickness.RESONANCE_SICKNESS), CFG);
        assertEquals(0.5, p.healing(), 1e-9);
        assertEquals(0.75, p.stamina(), 1e-9);
        assertEquals(0.9, p.moveSpeed(), 1e-9);
        assertTrue(p.nausea());
    }

    @Test
    void treatmentsFollowTheTable() {
        assertTrue(Treatments.allowed(Treatment.BANDAGE, BodyPart.HEAD));
        assertTrue(Treatments.allowed(Treatment.REST, BodyPart.HEAD));
        assertTrue(Treatments.allowed(Treatment.BED, BodyPart.TORSO));
        assertFalse(Treatments.allowed(Treatment.REST, BodyPart.TORSO));
        assertTrue(Treatments.allowed(Treatment.SPLINT, BodyPart.LEFT_ARM));
        assertTrue(Treatments.allowed(Treatment.FLASK, BodyPart.LEFT_ARM));
        assertTrue(Treatments.allowed(Treatment.FLASK, BodyPart.LEFT_LEG));
        assertFalse(Treatments.allowed(Treatment.BANDAGE, BodyPart.LEFT_LEG));
        assertFalse(Treatments.allowed(Treatment.SPLINT, BodyPart.HEAD));
    }

    @Test
    void flaskTargetsTheMostInjuredLimb() {
        BodyHealth b = BodyHealth.full(0, CFG);
        Wounds w = new Wounds();
        b.damage(BodyPart.HEAD, 1);
        b.damage(BodyPart.LEFT_LEG, 6);
        assertEquals(BodyPart.LEFT_LEG, Treatments.target(Treatment.FLASK, b, w).orElseThrow());
        assertEquals(2, Treatments.apply(Treatment.FLASK, BodyPart.LEFT_LEG, b, w, 2, CFG), 1e-9);
    }

    @Test
    void bandageHealsAndCoversOnceSplintSetsALimb() {
        BodyHealth b = BodyHealth.full(0, CFG);
        Wounds w = new Wounds();
        assertEquals(0, Treatments.apply(Treatment.BANDAGE, BodyPart.TORSO, b, w, 0, CFG), "nothing to treat");
        b.damage(BodyPart.TORSO, 5);
        assertEquals(3, Treatments.apply(Treatment.BANDAGE, BodyPart.TORSO, b, w, 0, CFG), 1e-9);
        assertTrue(w.bandaged(BodyPart.TORSO));
        assertEquals(0, Treatments.apply(Treatment.BANDAGE, BodyPart.TORSO, b, w, 0, CFG), "already bandaged");
        w.hit(BodyPart.TORSO);
        assertFalse(w.bandaged(BodyPart.TORSO), "a new hit spoils the bandage");

        b.damage(BodyPart.LEFT_LEG, 8);
        assertEquals(BodyPart.LEFT_LEG, Treatments.target(Treatment.SPLINT, b, w).orElseThrow());
        assertEquals(1, Treatments.apply(Treatment.SPLINT, BodyPart.LEFT_LEG, b, w, 0, CFG), 1e-9);
        assertFalse(b.broken(BodyPart.LEFT_LEG));
        assertEquals(2, Treatments.apply(Treatment.FLASK, BodyPart.TORSO, b, w, 4, CFG), 1e-9, "a flask heals up to full");
    }

    @Test
    void restWaitsAndABrokenLegNeedsASplintFirst() {
        BodyHealth b = BodyHealth.full(0, CFG);
        Wounds w = new Wounds();
        b.damage(BodyPart.LEFT_LEG, 8);
        b.damage(BodyPart.HEAD, 2);
        assertTrue(Treatments.rest(b, w, 60, 10, 1, CFG).isEmpty(), "hurt too recently");
        Map<BodyPart, Double> healed = Treatments.rest(b, w, 60, 60, 1, CFG);
        assertEquals(Map.of(BodyPart.HEAD, 1.0), healed, "the broken leg waits for a splint");
        w.splint(BodyPart.LEFT_LEG);
        healed = Treatments.rest(b, w, 120, 60, 0.5, CFG);
        assertEquals(1.0, healed.get(BodyPart.LEFT_LEG), 1e-9, "a hurt torso or sickness slows rest");
    }

    @Test
    void bedHealsTheTorsoByHowGoodTheHomeIs() {
        BodyHealth b = BodyHealth.full(0, CFG);
        b.damage(BodyPart.TORSO, 4);
        assertEquals(0, Treatments.bed(b, 0, CFG), 1e-9);
        assertEquals(1.0, Treatments.bed(b, 30, CFG), 1e-9); // 4 missing x 0.5 x 0.5
        assertEquals(1.5, Treatments.bed(b, 600, CFG), 1e-9); // 3 missing x 0.5
        assertTrue(Treatments.goodHome(60, CFG));
        assertFalse(Treatments.goodHome(59, CFG));
    }

    @Test
    void untreatedWoundsTurnInfected() {
        BodyHealth b = BodyHealth.full(0, CFG);
        Wounds w = new Wounds();
        b.damage(BodyPart.RIGHT_ARM, 1); // 75%: not yet a wound
        assertFalse(w.tick(b, 1000, CFG));
        b.damage(BodyPart.RIGHT_ARM, 1);
        assertFalse(w.tick(b, 599, CFG));
        assertTrue(w.tick(b, 1, CFG), "ten minutes untreated");
        assertFalse(w.tick(b, 100, CFG), "only once");

        Wounds bandaged = new Wounds();
        bandaged.bandage(BodyPart.RIGHT_ARM);
        assertFalse(bandaged.tick(b, 10_000, CFG));
        b.heal(BodyPart.RIGHT_ARM, 10);
        bandaged.tick(b, 1, CFG);
        assertFalse(bandaged.bandaged(BodyPart.RIGHT_ARM), "dressings come off a whole part");
    }

    @Test
    void susceptibilitySpeedsInfectionButOnlyExtendsInstantFoodPoisoning() {
        BodyHealth b = BodyHealth.full(0, CFG);
        Wounds w = new Wounds();
        assertFalse(w.tick(b, 1, CFG, () -> { throw new AssertionError("healthy body"); }));
        b.damage(BodyPart.RIGHT_ARM, 2);
        assertFalse(w.tick(b, 600, CFG, () -> 0));
        assertFalse(w.tick(b, 299, CFG, () -> 2));
        assertTrue(w.tick(b, 1, CFG, () -> 2));
        w.bandage(BodyPart.RIGHT_ARM);
        assertFalse(w.tick(b, 600, CFG, () -> 2));

        Sicknesses s = new Sicknesses();
        assertFalse(s.sicken(Sickness.FOOD_POISONING, CFG, 0));
        assertTrue(s.sicken(Sickness.FOOD_POISONING, CFG, 2));
        assertTrue(s.sicken(Sickness.INFECTION, CFG, 2));
        assertEquals(EnumSet.of(Sickness.INFECTION), s.tick(CFG.sicknessSeconds()));
        assertFalse(s.sicken(Sickness.FOOD_POISONING, CFG, 2));
        assertEquals(CFG.sicknessSeconds(), s.remaining(Sickness.FOOD_POISONING));
        assertEquals(EnumSet.of(Sickness.FOOD_POISONING), s.cure(Sickness.Cure.RESTORATIVE_FLASK));
    }

    @Test
    void sicknessOnsetAndCuresComeFromOtherSystems() {
        Sicknesses s = new Sicknesses();
        assertFalse(s.expose(Sickness.LUNG_SICKNESS, 0.6, CFG));
        assertTrue(s.expose(Sickness.LUNG_SICKNESS, 0.6, CFG));
        assertTrue(s.active(Sickness.LUNG_SICKNESS));
        assertTrue(s.cure(Sickness.Cure.RESTORATIVE_FLASK).isEmpty(), "a flask does not cure lungs");
        assertEquals(EnumSet.of(Sickness.LUNG_SICKNESS), s.cure(Sickness.Cure.GOOD_HOME_BED));

        s.sicken(Sickness.PRESSURE_SICKNESS, CFG);
        assertTrue(s.cure(Sickness.Cure.GOOD_HOME_BED).isEmpty(), "a good home's bed is not what the bends want");
        assertEquals(EnumSet.of(Sickness.PRESSURE_SICKNESS), s.cure(Sickness.Cure.SEALED_ROOM_BED), "#1170");

        assertTrue(s.sicken(Sickness.FOOD_POISONING, CFG));
        assertFalse(s.sicken(Sickness.FOOD_POISONING, CFG));
        assertEquals(EnumSet.of(Sickness.FOOD_POISONING), s.tick(CFG.sicknessSeconds()));
        assertTrue(s.active().isEmpty(), "it wears off if never cured");

        for (Sickness k : Sickness.values()) {
            assertNotEquals(k.source.name(), sourceOf(k.cure), k + " is cured by its own system");
        }
        assertEquals(Sickness.Cure.values().length,
                EnumSet.copyOf(java.util.Arrays.stream(Sickness.values()).map(k -> k.cure).toList()).size(),
                "each sickness has its own cure");
    }

    @Test
    void exposureFadesInCleanAir() {
        Sicknesses s = new Sicknesses();
        s.expose(Sickness.LUNG_SICKNESS, 0.5, CFG);
        s.expose(Sickness.RESONANCE_SICKNESS, 0.5, CFG);
        s.airOut(0.25 / CFG.exposureDecayPerSecond(), CFG, EnumSet.of(Sickness.RESONANCE_SICKNESS));
        assertEquals(0.25, s.exposure(Sickness.LUNG_SICKNESS), 1e-9);
        assertEquals(0.5, s.exposure(Sickness.RESONANCE_SICKNESS), 1e-9, "still beside the machine");
        s.airOut(1 / CFG.exposureDecayPerSecond(), CFG, Set.of());
        assertEquals(0, s.exposure(Sickness.LUNG_SICKNESS), "it never goes below clean");
        assertFalse(s.expose(Sickness.LUNG_SICKNESS, 0.9, CFG), "faded exposure starts again from zero");
    }

    private static String sourceOf(Sickness.Cure cure) {
        return switch (cure) {
            case RESTORATIVE_FLASK -> "ALCHEMY";
            case GOOD_HOME_BED -> "HOMES";
            case MEDICINAL_DISH -> "MEALS";
            case TOWN_HEALER -> "SETTLEMENTS";
            case IODINE_DRAUGHT -> "ALCHEMY";
            case SEALED_ROOM_BED -> "HOMES";
            case CHARCOAL_DRAUGHT -> "ALCHEMY";
        };
    }
}
