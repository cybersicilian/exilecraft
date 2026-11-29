package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ProgressTest {
    static List<String[]> branch(String prefix) {
        List<String[]> out = new java.util.ArrayList<>();
        for (int i = 1; i <= 5; i++) out.add(new String[] {prefix + i, prefix + " " + i, "a verb"});
        return out;
    }

    static Perks.Constellation mining() {
        Map<String, List<String[]>> branches = new LinkedHashMap<>();
        branches.put("prospector", branch("p"));
        branches.put("delver", branch("d"));
        branches.put("hewer", branch("h"));
        return Perks.Constellation.standard(Skill.MINING, "Mining", "names Mining as a skill you're working at", branches);
    }

    static final List<String> FEAT_IDS = List.of("second_wind", "night_eyes", "iron_stomach");

    @Test
    void characterLevelCurveIsSkyrims() {
        assertEquals(75, CharacterLevel.costToNext(1));
        assertEquals(0, CharacterLevel.xpForLevel(1));
        assertEquals(75, CharacterLevel.xpForLevel(2));
        assertEquals(75 + 87.5, CharacterLevel.xpForLevel(3));
        for (int l = 1; l < 300; l++) {
            assertEquals(CharacterLevel.xpForLevel(l) + CharacterLevel.costToNext(l), CharacterLevel.xpForLevel(l + 1), 1e-9);
            assertEquals(l, CharacterLevel.levelForXp(CharacterLevel.xpForLevel(l)));
        }
        assertTrue(CharacterLevel.levelForXp(1e9) > 100, "no cap at 100");
        assertEquals(149, CharacterLevel.levelForXp(CharacterLevel.xpForLevel(150) - 0.5));
        assertEquals(12, Feats.earned(125));
    }

    @Test
    void skillLevelUpsGiveCharacterXpEqualToTheNewLevel() {
        Progress p = new Progress();
        Progress.Gain g = p.addXp(Skill.MINING, XpCurve.xpForLevel(4));
        assertEquals(List.of(2, 3, 4), g.skillLevels());
        assertEquals(2 + 3 + 4, p.characterXp());
        assertEquals(1, p.characterLevel());
        p.addXp(Skill.COOKING, XpCurve.xpForLevel(10));
        // 9 + (2..10) = 9 + 54 = 63 < 75
        assertEquals(63, p.characterXp());
        p.addXp(Skill.BLADES, XpCurve.xpForLevel(5));
        assertEquals(63 + 14, p.characterXp());
        assertEquals(2, p.characterLevel());
        assertEquals(1, p.perkPointsFree());
        assertEquals(1, p.attributePicksFree());
    }

    @Test
    void everySkillAt99GoesPastTheOldCapOf100() {
        Progress p = new Progress();
        for (Skill s : Skill.values()) p.addXp(s, XpCurve.xpForLevel(99));
        assertEquals(124, p.characterLevel());
        assertEquals(123, p.perkPointsEarned());
        assertEquals(12, p.featsEarned());
    }

    @Test
    void twentyOneSkillsInThreeAreasOfSeven() {
        assertEquals(21, Skill.values().length);
        for (Skill.Area a : Skill.Area.values()) assertEquals(7, a.skills().size());
        assertEquals(List.of(Skill.MINING, Skill.LOGGING, Skill.FARMING, Skill.FISHING, Skill.EXPLORATION, Skill.TRADE,
                Skill.AGILITY), Skill.Area.SETTLE.skills());
        assertEquals(List.of(Skill.SMITHING, Skill.ENGINEERING, Skill.ARCANA, Skill.ALCHEMY, Skill.COOKING,
                Skill.CONSTRUCTION, Skill.TAILORING), Skill.Area.MAKE.skills());
        assertEquals(List.of(Skill.BLADES, Skill.BLUNT, Skill.POLEARMS, Skill.ARCHERY, Skill.CHANNELING,
                Skill.SUMMONING, Skill.DEFENSE), Skill.Area.FIGHT.skills());
        for (Skill s : Skill.values()) assertEquals(s.area() == Skill.Area.FIGHT, s.isCombat(), s.id());
        assertEquals(Skill.CHANNELING, Skill.byId("channeling").orElseThrow());
    }

    @Test
    void theRootIsFreeAndOpensTheBranches() {
        Progress p = new Progress();
        Perks.Constellation c = mining();
        assertEquals(16, c.nodes().size());
        assertEquals(15, c.totalCost());
        assertEquals(List.of("prospector", "delver", "hewer"), c.branches());
        Perks.Node root = c.root().orElseThrow();
        assertEquals("mining.root", root.id());
        assertEquals(0, root.cost());
        assertEquals(0, p.perkPointsFree());
        assertEquals(Perks.TakeResult.NEEDS_PREVIOUS, p.check(c.node("mining.p1").orElseThrow()));
        assertEquals(Perks.TakeResult.OK, p.take(root), "free at character level 1, skill level 1");
        assertTrue(p.workingAt(Skill.MINING));
        assertEquals(0, p.perkPointsSpent());
        assertEquals(Perks.TakeResult.MAXED, p.check(root), "a single node, no ranks");
    }

    @Test
    void branchNodesGateAt15_30_50_70_90AndNeedTheOneBefore() {
        Progress p = new Progress();
        Perks.Constellation c = mining();
        int[] levels = {15, 30, 50, 70, 90};
        for (String b : List.of("p", "d", "h")) {
            for (int i = 0; i < 5; i++) {
                Perks.Node n = c.node("mining." + b + (i + 1)).orElseThrow();
                assertEquals(levels[i], n.level());
                assertEquals(1, n.cost());
                assertEquals(i == 4, n.capstone());
                assertEquals(i == 0 ? "mining.root" : "mining." + b + i, n.requires());
            }
        }
        p.addXp(Skill.BLADES, XpCurve.xpForLevel(99)); // plenty of character XP
        p.take(c.root().orElseThrow());
        int free = p.perkPointsFree();
        assertTrue(free >= 10);
        Perks.Node p1 = c.node("mining.p1").orElseThrow();
        Perks.Node p2 = c.node("mining.p2").orElseThrow();
        assertEquals(Perks.TakeResult.SKILL_TOO_LOW, p.check(p1));
        assertEquals(Perks.TakeResult.NEEDS_PREVIOUS, p.check(p2));
        p.addXp(Skill.MINING, XpCurve.xpForLevel(15) - p.xp(Skill.MINING));
        free = p.perkPointsFree();
        assertEquals(Perks.TakeResult.OK, p.take(p1));
        assertEquals(Perks.TakeResult.MAXED, p.check(p1));
        assertEquals(Perks.TakeResult.SKILL_TOO_LOW, p.check(p2));
        p.addXp(Skill.MINING, XpCurve.xpForLevel(90) - p.xp(Skill.MINING));
        free = p.perkPointsFree();
        for (int i = 2; i <= 5; i++) assertEquals(Perks.TakeResult.OK, p.take(c.node("mining.p" + i).orElseThrow()));
        assertEquals(free - 4, p.perkPointsFree());
    }

    @Test
    void branchNodesNeedPoints() {
        Progress p = new Progress();
        Perks.Constellation c = mining();
        p.restoreXp(Skill.MINING, XpCurve.xpForLevel(15));
        p.take(c.root().orElseThrow());
        assertEquals(1, p.characterLevel());
        assertEquals(Perks.TakeResult.NO_POINTS, p.check(c.node("mining.p1").orElseThrow()));
    }

    @Test
    void everyCharacterLevelGivesAPerkPointAndAnAttributePick() {
        Progress p = new Progress();
        p.restoreCharacterXp(CharacterLevel.xpForLevel(5));
        assertEquals(5, p.characterLevel());
        assertEquals(4, p.perkPointsFree());
        assertEquals(4, p.attributePicksFree());
        assertTrue(p.pickAttribute(Attribute.VITALITY));
        assertTrue(p.pickAttribute(Attribute.VITALITY));
        assertTrue(p.pickAttribute(Attribute.STAMINA));
        assertTrue(p.pickAttribute(Attribute.FOCUS));
        assertFalse(p.pickAttribute(Attribute.FOCUS));
        assertEquals(2, p.limbHealthBonus());
        assertEquals(10, p.staminaBonus());
        assertEquals(5, p.carryBonus());
        assertEquals(10, p.manaBonus());
        assertEquals(4, p.perkPointsFree(), "attribute picks and perk points are separate");
    }

    @Test
    void everyTenthCharacterLevelGivesAFeat() {
        assertEquals(0, Feats.earned(9));
        assertEquals(1, Feats.earned(10));
        assertEquals(1, Feats.earned(19));
        assertEquals(10, Feats.earned(100));
        Progress p = new Progress();
        assertEquals(0, p.featsFree());
        assertEquals(Feats.TakeResult.NONE_FREE, p.takeFeat("second_wind", FEAT_IDS));
        p.restoreCharacterXp(CharacterLevel.xpForLevel(20));
        assertEquals(2, p.featsFree());
        assertEquals(Feats.TakeResult.UNKNOWN, p.takeFeat("flying", FEAT_IDS));
        assertEquals(Feats.TakeResult.UNKNOWN, p.takeFeat(null, FEAT_IDS));
        assertEquals(Feats.TakeResult.OK, p.takeFeat("second_wind", FEAT_IDS));
        assertEquals(Feats.TakeResult.ALREADY_TAKEN, p.takeFeat("second_wind", FEAT_IDS));
        assertEquals(Feats.TakeResult.OK, p.takeFeat("night_eyes", FEAT_IDS));
        assertEquals(Feats.TakeResult.NONE_FREE, p.takeFeat("iron_stomach", FEAT_IDS));
        assertTrue(p.hasFeat("night_eyes"));
        assertEquals(Set.of("second_wind", "night_eyes"), p.feats());
        assertEquals(19, p.perkPointsFree(), "feats cost no perk points");
        assertEquals(19, p.attributePicksFree(), "nor attribute picks");
    }

    @Test
    void featsArePermanent() {
        Progress p = new Progress();
        Perks.Constellation c = mining();
        p.addXp(Skill.MINING, XpCurve.xpForLevel(99));
        p.addXp(Skill.BLADES, XpCurve.xpForLevel(99));
        assertTrue(p.featsFree() >= 1);
        assertEquals(Feats.TakeResult.OK, p.takeFeat("iron_stomach", FEAT_IDS));
        int featsFree = p.featsFree();
        p.take(c.root().orElseThrow());
        p.take(c.node("mining.h1").orElseThrow());
        assertEquals(1, p.resetConstellation(c));
        assertTrue(p.hasFeat("iron_stomach"));
        assertEquals(featsFree, p.featsFree());
        assertTrue(p.makeLegendary(Skill.MINING, c));
        assertTrue(p.hasFeat("iron_stomach"));
        assertEquals(featsFree, p.featsFree(), "Legendary keeps character XP, so feats earned stay earned");
    }

    @Test
    void legendaryResetsTo15RefundsPerksAndKeepsCharacterXp() {
        Progress p = new Progress();
        Perks.Constellation c = mining();
        p.addXp(Skill.MINING, XpCurve.xpForLevel(99));
        assertEquals(Perks.TakeResult.OK, p.take(c.root().orElseThrow()));
        assertEquals(Perks.TakeResult.OK, p.take(c.node("mining.p1").orElseThrow()));
        assertEquals(Perks.TakeResult.OK, p.take(c.node("mining.p2").orElseThrow()));
        double charXp = p.characterXp();
        int free = p.perkPointsFree();
        assertTrue(p.makeLegendary(Skill.MINING, c));
        assertEquals(15, p.level(Skill.MINING));
        assertEquals(free + 2, p.perkPointsFree(), "two branch nodes refunded; the root was free");
        assertFalse(p.workingAt(Skill.MINING));
        assertEquals(charXp, p.characterXp());
        assertEquals(1, p.legendary(Skill.MINING));
        assertFalse(p.makeLegendary(Skill.MINING, c));
        p.addXp(Skill.MINING, XpCurve.xpForLevel(16) - p.xp(Skill.MINING));
        assertEquals(charXp + 16, p.characterXp());
    }

    @Test
    void backgroundsFirstsRingsAndBonus() {
        Progress p = new Progress();
        Background smith = new Background("smiths_apprentice", "Smith's apprentice", List.of(Skill.SMITHING, Skill.MINING),
                "wide_quench", "", "burn_scarred", "");
        assertTrue(p.chooseBackground(smith));
        assertFalse(p.chooseBackground(smith));
        assertEquals(5, p.level(Skill.SMITHING));
        assertEquals(0, p.characterXp());
        assertFalse(p.buyOffFlaw());
        assertEquals(5.0, p.first("make:minecraft:bread"));
        assertEquals(1.0, p.first("make:minecraft:bread"));
        assertEquals(3, SkillRules.ringCap(19));
        assertEquals(4, SkillRules.ringCap(20));
        assertEquals(5, SkillRules.ringCap(45));
        assertEquals(6, SkillRules.ringCap(70));
        assertEquals(0.0, FlatBonus.scale(1));
        assertEquals(0.5, FlatBonus.scale(50), 1e-9);
        assertEquals(1.0, FlatBonus.scale(99), 1e-9);
        assertEquals(1.0, FlatBonus.scale(150), 1e-9, "nothing lifts it past the 99 figure");
        assertEquals(0.25, FlatBonus.at(0.5, 50), 1e-9);
        assertEquals(1.0, SkillRules.levelGapFactor(30, 30));
        assertTrue(SkillRules.levelGapFactor(5, 60) < 0.2);
        assertTrue(SkillRules.levelGapFactor(60, 40) > 1.5);
        Progress q = new Progress();
        q.grantLevel(Skill.TRADE);
        assertEquals(2, q.level(Skill.TRADE));
        assertEquals(2, q.characterXp());
    }

    @Test
    void fellingPaysPerTreeWithACap() {
        assertEquals(5 * 4, SkillRules.fellingXp(5, 4));
        assertTrue(SkillRules.fellingXp(100, 4) > SkillRules.fellingXp(16, 4));
        assertEquals(SkillRules.fellingXp(400, 4), SkillRules.fellingXp(5000, 4));
        assertTrue(SkillRules.fellingXp(5000, 4) < 4 * 100);
    }

    @Test
    void focusPicksGrowTheOneBar() {
        Progress p = new Progress();
        assertEquals(0, p.focusCapacity());
        p.restoreAttribute(Attribute.FOCUS, 3);
        p.restoreAttribute(Attribute.STAMINA, 2);
        assertEquals(3 * (Attribute.FOCUS.mana + Attribute.FOCUS.resonance), p.focusCapacity());
        assertEquals(p.manaBonus() + p.resonanceBonus(), p.focusCapacity());
    }
}
