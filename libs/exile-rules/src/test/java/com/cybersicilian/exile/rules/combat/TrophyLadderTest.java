package com.cybersicilian.exile.rules.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.combat.TrophyLadder.Trophy;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToLongFunction;
import org.junit.jupiter.api.Test;

class TrophyLadderTest {
    private static ToLongFunction<Skill> xp(Object... kv) {
        Map<Skill, Long> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((Skill) kv[i], ((Number) kv[i + 1]).longValue());
        return s -> m.getOrDefault(s, 0L);
    }

    private static final Trophy<String> HAMMER = new Trophy<>("tolling_ring", "tolling_hammer_head", FightArchetype.MELEE, 1);
    private static final Trophy<String> MAW = new Trophy<>("slag_regent", "slag_maw", FightArchetype.MELEE, 5);
    private static final Trophy<String> LIMB = new Trophy<>("gale_orrery", "gale_limb", FightArchetype.RANGED, 5);
    private static final Trophy<String> TINE = new Trophy<>("warden", "sculk_tine", FightArchetype.SUMMONING, 6);
    private static final List<Trophy<String>> LADDER = List.of(HAMMER, MAW, LIMB, TINE);

    @Test
    void theArchetypeIsTheOneWhoseTwoSkillsHoldTheMostXp() {
        // Warrior alone outweighs Archery, but Archery and Gunnery together outweigh it.
        assertEquals(Set.of(FightArchetype.MELEE), FightArchetype.mostTrained(xp(Skill.WARRIOR, 900, Skill.ARCHERY, 600)));
        assertEquals(Set.of(FightArchetype.RANGED),
                FightArchetype.mostTrained(xp(Skill.WARRIOR, 900, Skill.ARCHERY, 600, Skill.GUNNERY, 400)));
        // The group role's skill counts for its archetype: Sentinel is Melee, Performance is Summoning.
        assertEquals(Set.of(FightArchetype.SUMMONING), FightArchetype.mostTrained(xp(Skill.PERFORMANCE, 50, Skill.SENTINEL, 40)));
    }

    @Test
    void sharedAndNonFightSkillsCountForNoArchetype() {
        assertTrue(FightArchetype.mostTrained(xp(Skill.THROWING, 5000, Skill.SIEGECRAFT, 5000, Skill.MINING, 9000)).isEmpty(),
                "Throwing and Siegecraft are every archetype's, so they pick none");
        assertTrue(FightArchetype.mostTrained(xp()).isEmpty(), "a player who hasn't fought has no archetype");
    }

    @Test
    void aTieGivesEveryArchetypeInIt() {
        assertEquals(EnumSet.of(FightArchetype.MELEE, FightArchetype.MAGIC),
                FightArchetype.mostTrained(xp(Skill.WARRIOR, 300, Skill.CHANNELING, 300, Skill.ARCHERY, 100)));
        assertTrue(FightArchetype.MAGIC.mostTrainedBy(xp(Skill.WARRIOR, 300, Skill.CHANNELING, 300)));
        assertFalse(FightArchetype.RANGED.mostTrainedBy(xp(Skill.WARRIOR, 300, Skill.ARCHERY, 299)));
    }

    @Test
    void archetypesReadByIdIgnoringCase() {
        assertEquals(Optional.of(FightArchetype.RANGED), FightArchetype.byId(" Ranged"));
        assertTrue(FightArchetype.byId("rogue").isEmpty(), "the Rogue is Throwing's branch, not an archetype");
    }

    @Test
    void theSmithSwapsOnlyWithinARungAndWalksItInOrder() {
        assertEquals(List.of(LIMB), TrophyLadder.swapsFor(MAW, LADDER));
        assertEquals(Optional.of(LIMB), TrophyLadder.nextSwap(MAW, LADDER));
        assertEquals(Optional.of(MAW), TrophyLadder.nextSwap(LIMB, LADDER), "the walk wraps round the rung");
        assertTrue(TrophyLadder.nextSwap(HAMMER, LADDER).isEmpty(), "rung 1 has one trophy: nothing to swap for");
        assertTrue(TrophyLadder.swapsFor(TINE, LADDER).isEmpty());
    }

    @Test
    void aSwapCostsMoreUpTheLadder() {
        assertEquals(100, TrophyLadder.swapFee(HAMMER, 100));
        assertEquals(500, TrophyLadder.swapFee(LIMB, 100));
    }

    @Test
    void aHeldPartIsFoundByWhatNamesIt() {
        assertEquals(Optional.of(LIMB), TrophyLadder.find(LADDER, "gale_limb"::equals));
        assertTrue(TrophyLadder.find(LADDER, "pick_head"::equals).isEmpty());
    }
}
