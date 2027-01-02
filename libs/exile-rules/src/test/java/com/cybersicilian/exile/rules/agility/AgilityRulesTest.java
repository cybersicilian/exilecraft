package com.cybersicilian.exile.rules.agility;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.agility.AgilityRules.Move;
import com.cybersicilian.exile.rules.agility.AgilityRules.Verdict;
import com.cybersicilian.exile.rules.body.BodyConfig;
import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.BodyPenalties;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AgilityRulesTest {
    static final AgilityConfig CFG = AgilityConfig.DEFAULTS;

    @Test
    void aHealthyBodyAllowsEveryMove() {
        assertEquals(Verdict.ALLOWED, AgilityRules.allowed(BodyPenalties.NONE));
        for (Move m : Move.values()) assertEquals(m, Move.byId(m.id()).orElseThrow());
    }

    @Test
    void aHurtLegStopsEveryMove() {
        BodyHealth body = BodyHealth.full(0, BodyConfig.DEFAULTS);
        body.damage(BodyPart.LEFT_LEG, body.max(BodyPart.LEFT_LEG) * 0.5);
        BodyPenalties hurt = BodyPenalties.of(body, Set.of(), BodyConfig.DEFAULTS);
        assertEquals(Verdict.INJURED, AgilityRules.allowed(hurt));
    }

    @Test
    void staminaGrowsWithTheBonusAndCostsGrowWithArmour() {
        assertEquals(100, AgilityRules.maxStamina(0, BodyPenalties.NONE, CFG), 1e-9);
        assertEquals(150, AgilityRules.maxStamina(50, BodyPenalties.NONE, CFG), 1e-9, "vessels and gear add flat points");
        assertEquals(10, AgilityRules.staminaCost(10, 0, 0, CFG), 1e-9);
        assertEquals(14, AgilityRules.staminaCost(10, 20, 0, CFG), 1e-9);
        assertEquals(7, AgilityRules.staminaCost(10, 0, 0.3, CFG), 1e-9);
    }

    @Test
    void grappleReachFollowsAgility() {
        assertEquals(16, AgilityRules.grappleReach(32, 1), 1e-9);
        assertEquals(32, AgilityRules.grappleReach(32, 50), 1e-9);
        assertEquals(48, AgilityRules.grappleReach(32, 99), 1e-9);
        assertEquals(16, AgilityRules.grappleReach(32, 0), 1e-9, "clamped below");
        assertTrue(AgilityRules.grappleReach(32, 30) < AgilityRules.grappleReach(32, 31));
    }

    @Test
    void trainingSavesEffortAndTheDuplicateRollStaysOff() {
        assertEquals("agility.kick_off", AgilityRules.FOOTWORK.get("wall_jump"));
        assertEquals("agility.vault", AgilityRules.FOOTWORK.get("vault"));
        assertEquals("sprinting.slide", AgilityRules.FOOTWORK.get("slide"));
        for (String action : AgilityRules.FOOTWORK.keySet()) assertFalse(AgilityRules.parcoolOff(action));
        assertTrue(AgilityRules.parcoolOff("dodge"), "one dodge: ParCool's is off (#1474)");
        assertFalse(AgilityRules.parcoolOff("breakfall"));
    }
}
