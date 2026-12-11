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
    void movesUnlockInTheBiblesOrder() {
        assertEquals(Verdict.ALLOWED, AgilityRules.allowed(Move.ROLL, 1, BodyPenalties.NONE, CFG));
        assertEquals(Verdict.ALLOWED, AgilityRules.allowed(Move.LEDGE_CLIMB, 1, BodyPenalties.NONE, CFG));
        assertEquals(Verdict.LOCKED, AgilityRules.allowed(Move.WALL_RUN, 19, BodyPenalties.NONE, CFG));
        assertEquals(Verdict.ALLOWED, AgilityRules.allowed(Move.WALL_RUN, 20, BodyPenalties.NONE, CFG));
        assertEquals(Verdict.LOCKED, AgilityRules.allowed(Move.AIR_DASH, 44, BodyPenalties.NONE, CFG));
        int last = 0;
        for (Move m : Move.values()) {
            assertTrue(AgilityRules.unlockLevel(m, CFG) >= last, m + " unlocks before an earlier move");
            last = AgilityRules.unlockLevel(m, CFG);
        }
    }

    @Test
    void theFenceHopIsEarnedAtAgilityTen() { // #670, Ian 2026-11-29: "Earned through Agility"
        assertEquals(Verdict.LOCKED, AgilityRules.allowed(Move.FENCE_HOP, 9, BodyPenalties.NONE, CFG));
        assertEquals(Verdict.ALLOWED, AgilityRules.allowed(Move.FENCE_HOP, 10, BodyPenalties.NONE, CFG));
        assertEquals(Move.FENCE_HOP, Move.byId("fence_hop").orElseThrow());
    }

    @Test
    void aHurtLegStopsEveryMove() {
        BodyHealth body = BodyHealth.full(0, BodyConfig.DEFAULTS);
        body.damage(BodyPart.LEFT_LEG, body.max(BodyPart.LEFT_LEG) * 0.5);
        BodyPenalties hurt = BodyPenalties.of(body, Set.of(), BodyConfig.DEFAULTS);
        assertEquals(Verdict.INJURED, AgilityRules.allowed(Move.ROLL, 99, hurt, CFG));
        assertEquals(Verdict.LOCKED, AgilityRules.allowed(Move.AIR_DASH, 10, hurt, CFG), "locked wins: it says what to train");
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
    void parcoolActionsOpenByAgility() {
        assertEquals(1, AgilityRules.parcoolLevel("breakfall"));
        assertEquals(20, AgilityRules.parcoolLevel("wall_run"));
        assertEquals(30, AgilityRules.parcoolLevel("slide"));
        assertTrue(AgilityRules.parcoolLevelToo("slide"), "Slide opens by the perk or Agility 30");
        assertFalse(AgilityRules.parcoolLevelToo("vault"), "Vault needs its perk");
        assertEquals("agility.kick_off", AgilityRules.parcoolPerk("wall_jump"), "Kick Off opens the wall jump");
        assertEquals("agility.vault", AgilityRules.parcoolPerk("vault"));
        assertEquals("sprinting.slide", AgilityRules.parcoolPerk("slide"), "Sprinting's Slide opens the slide (#1837)");
        assertEquals(null, AgilityRules.parcoolPerk("wall_run"));
        assertEquals(45, AgilityRules.parcoolLevel("long_jump"));
        assertEquals(60, AgilityRules.parcoolLevel("ride_zipline"));
        assertEquals(10, AgilityRules.parcoolLevel("vault"), "unlisted actions open at 10");
        assertTrue(AgilityRules.parcoolOff("dodge"), "one dodge: ParCool's is off (#1474)");
        assertFalse(AgilityRules.parcoolOff("breakfall"));
    }
}
