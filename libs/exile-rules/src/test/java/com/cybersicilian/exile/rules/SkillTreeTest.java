package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SkillTreeTest {
    private static final Skill COMBAT = Skill.of("test_combat", Skill.Area.SUPER), LAND = Skill.of("test_land", Skill.Area.SUPER);
    private static final SkillTree.Group BLADES = new SkillTree.Group("blades", "Blades", List.of(Skill.WARRIOR));
    private static final SkillTree.Group SHOTS = new SkillTree.Group("shots", "Shots", List.of(Skill.ARCHERY, Skill.THROWING));
    private static final SkillTree TREE = SkillTree.of(List.of(new SkillTree.Superskill(COMBAT, List.of(BLADES, SHOTS)),
            new SkillTree.Superskill(LAND, List.of(new SkillTree.Group("land", "Land", List.of(Skill.FARMING))))));

    private static Progress at(Skill s, int level) {
        Progress p = new Progress();
        p.restoreXp(s, XpCurve.xpForLevel(level));
        return p;
    }

    @Test
    void skillsNestInGroupsUnderOneSuperskill() {
        assertTrue(COMBAT.isSuper());
        assertFalse(Skill.WARRIOR.isSuper());
        assertEquals(List.of(Skill.WARRIOR, Skill.ARCHERY, Skill.THROWING), TREE.under(COMBAT));
        assertEquals(Optional.of(COMBAT), TREE.over(Skill.ARCHERY));
        assertEquals(Optional.of(SHOTS), TREE.group(Skill.THROWING));
        assertEquals(Optional.empty(), TREE.over(Skill.MINING));
        assertEquals(List.of(), TREE.under(Skill.MINING));
        assertEquals(List.of(Skill.MINING), TREE.loose(List.of(COMBAT, Skill.MINING, Skill.FARMING)));
        assertEquals(List.of(COMBAT, Skill.WARRIOR, Skill.THROWING, LAND, Skill.FARMING, Skill.MINING),
                TREE.ordered(List.of(Skill.MINING, Skill.FARMING, Skill.WARRIOR, LAND, Skill.THROWING, COMBAT)));
    }

    @Test
    void aSkillNestsOnceAndASuperskillNowhere() {
        var blades = new SkillTree.Superskill(COMBAT, List.of(BLADES));
        assertThrows(IllegalArgumentException.class, () -> SkillTree.of(List.of(blades, new SkillTree.Superskill(LAND, List.of(BLADES)))));
        assertThrows(IllegalArgumentException.class, () -> SkillTree.of(List.of(blades, blades)));
        assertThrows(IllegalArgumentException.class, () -> SkillTree.of(List.of(blades,
                new SkillTree.Superskill(LAND, List.of(new SkillTree.Group("g", "G", List.of(COMBAT)))))));
    }

    @Test
    void aSuperskillReaches99WhenEverySkillUnderItDoes() {
        Progress p = at(Skill.WARRIOR, 99);
        p.restoreXp(Skill.ARCHERY, XpCurve.xpForLevel(99));
        p.restoreXp(Skill.THROWING, XpCurve.xpForLevel(99) - 3);
        TREE.settle(p, COMBAT);
        assertEquals(98, p.level(COMBAT));
        p.addXp(Skill.THROWING, 3);
        Progress.Gain g = TREE.settle(p, COMBAT);
        assertEquals(List.of(99), g.skillLevels());
        assertEquals(99, p.level(COMBAT));
        assertFalse(p.canMakeLegendary(COMBAT), "nothing but its skills raises or resets it");
        p.restoreLegendary(Skill.WARRIOR, 1);
        p.restoreXp(Skill.WARRIOR, XpCurve.xpForLevel(15));
        TREE.settle(p, COMBAT);
        assertEquals(99, p.level(COMBAT), "a Legendary skill still counts as 99");
    }

    @Test
    void aNewlyFoundSkillStartsHigherAsItsSuperskillGrows() {
        assertEquals(1, SkillTree.startLevel(19));
        assertEquals(5, SkillTree.startLevel(20));
        assertEquals(10, SkillTree.startLevel(69));
        assertEquals(15, SkillTree.startLevel(70));
        assertEquals(20, SkillTree.startLevel(99));
        Progress p = at(COMBAT, 45);
        double before = p.characterXp();
        assertTrue(TREE.headStart(p, Skill.ARCHERY));
        assertEquals(10, p.level(Skill.ARCHERY));
        assertEquals(before, p.characterXp(), 1e-9);
        assertFalse(TREE.headStart(p, Skill.ARCHERY), "already found");
        assertFalse(TREE.headStart(p, Skill.FARMING), "its superskill is new too");
        assertFalse(TREE.headStart(p, Skill.MINING), "under no superskill");
    }

    @Test
    void anOldCharactersSuperskillsFollowItsSkills() {
        Progress p = at(Skill.WARRIOR, 30);
        p.restoreXp(Skill.ARCHERY, 300);
        p.restoreXp(COMBAT, 1_000_000);
        TREE.seed(p);
        assertEquals((XpCurve.xpForLevel(30) + 300) / 3, p.xp(COMBAT));
        assertEquals(0, p.xp(LAND));
    }
}
