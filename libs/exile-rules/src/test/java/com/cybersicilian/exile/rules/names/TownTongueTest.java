package com.cybersicilian.exile.rules.names;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link TownTongue} (#2277). */
class TownTongueTest {
    private static final List<String> TONGUES = List.of("urun", "fen", "fell", "gloam", "hedge", "tide", "cinder", "warren");

    @Test
    void farApartLocalesGetDifferentTonguesAndCommonShareFallsWithDistance() {
        String near = TownTongue.pickLocale(42L, 100, 100, TONGUES);
        String far = TownTongue.pickLocale(42L, 8500, -4200, TONGUES);
        assertFalse(near.isEmpty());
        assertFalse(far.isEmpty());
        assertNotEquals(near, far, "distant regions should carry distinct home tongues");

        double nearShare = TownTongue.commonShare(200, 2, false);
        double farShare = TownTongue.commonShare(5500, 0, true);
        assertTrue(nearShare > 0.85, "near linked town should mostly speak common: " + nearShare);
        assertTrue(farShare < 0.30, "far isolated sea-separated town should have low common share: " + farShare);
        assertTrue(TownTongue.dialectMix(farShare) > TownTongue.dialectMix(nearShare),
                "far town should carry heavier dialect mix");
    }

    @Test
    void understandingFallsWithDistanceAndRisesWithFluency() {
        double nearMix = TownTongue.dialectMix(TownTongue.commonShare(200, 2, false));
        double farMix = TownTongue.dialectMix(TownTongue.commonShare(5500, 0, true));

        double strangerNear = TownTongue.effectiveKnown(0.0, 0.8, nearMix, false, false);
        double strangerFar = TownTongue.effectiveKnown(0.0, 0.8, farMix, false, false);
        double fluentFar = TownTongue.effectiveKnown(0.9, 0.8, farMix, false, false);
        double interpretedFar = TownTongue.effectiveKnown(0.0, 0.8, farMix, false, true);

        assertTrue(strangerNear > strangerFar, "stranger understands nearby town better than far town");
        assertTrue(fluentFar > strangerFar, "higher fluency raises comprehension");
        assertEquals(1.0, interpretedFar, 1e-6, "interpreter grants full understanding");
    }

    @Test
    void foreignBornSpeaksOwnTongueToFluentListenerAndEldersSpeakHomeTongue() {
        assertTrue(TownTongue.speaksOwnTongue(0.85, 0.8, true), "foreign-born switches to birth tongue for fluent listener");
        assertFalse(TownTongue.speaksOwnTongue(0.2, 0.8, true), "foreign-born uses dialect common for stranger");
        assertTrue(TownTongue.speaksOwnTongue(0.0, 0.1, false), "monolingual elder speaks home tongue");
        assertEquals(0.2, TownTongue.effectiveKnown(0.2, 0.1, 0.2, false, false), 1e-6);

        double f = TownTongue.personCommonFluency(UUID.nameUUIDFromBytes("npc_1".getBytes()), 0.5);
        assertTrue(f >= 0.0 && f <= 1.0);
    }
}
