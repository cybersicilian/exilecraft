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
    void characterLevelCurveIsSkyrimsScaledToTheSkills() {
        assertEquals(0, CharacterLevel.xpForLevel(1));
        assertEquals(87.5 / 75, CharacterLevel.costToNext(2) / CharacterLevel.costToNext(1), 1e-9);
        for (int l = 1; l < 999; l++) assertEquals(l, CharacterLevel.levelForXp(CharacterLevel.xpForLevel(l)));
        assertEquals(4949, CharacterLevel.SKILL_XP);
        assertEquals(142 * 4949, CharacterLevel.total());
        assertEquals(998, CharacterLevel.levelForXp(CharacterLevel.total() - 0.5));
        assertEquals(999, CharacterLevel.levelForXp(CharacterLevel.total()));
        assertEquals(999, CharacterLevel.levelForXp(1e12), "capped at 999");
        CharacterLevel.skills(200);
        assertEquals(999, CharacterLevel.levelForXp(200 * 4949), "more skills, the same 999");
        CharacterLevel.skills(142);
        assertEquals(13, Feats.earned(125), "one at 2, then one per ten levels");
        assertEquals(0, Feats.earned(1));
        assertEquals(1, Feats.earned(2));
    }

    @Test
    void everySkillAt99IsLevel999AndNoneGoesPast99() {
        Skill[] all = java.util.Arrays.stream(Skill.values()).filter(Skill::levelled).toArray(Skill[]::new);
        CharacterLevel.skills(java.util.Arrays.asList(all));
        Progress p = new Progress();
        Skill last = all[all.length - 1];
        p.chooseBackground(new Background("t", "t", Background.Group.TRADE, List.of(Skill.SMITHING, Skill.MINING), "", "", ""));
        for (Skill s : all) if (s != last) p.addXp(s, 2 * XpCurve.xpForLevel(99));
        assertEquals(99, p.level(Skill.MINING));
        assertTrue(p.characterLevel() < 999, "one skill left: " + p.characterLevel());
        p.addXp(last, XpCurve.xpForLevel(99));
        assertEquals(999, p.characterLevel(), "the starting levels are in neither sum");
        assertEquals(CharacterLevel.total() - 28, p.characterTotal());
        CharacterLevel.skills(142);
    }

    @Test
    void bonusSkillsGiveNoCharacterXpAndLevel999NeedsThemNot() {
        Skill social = Skill.of("bonus_skill_test", Skill.Area.ODD, false);
        assertFalse(social.levelled());
        assertTrue(Skill.MINING.levelled(), "a core skill always feeds the level");
        Progress p = new Progress();
        p.addXp(social, XpCurve.xpForLevel(XpCurve.MAX_LEVEL) * 3);
        assertEquals(XpCurve.MAX_LEVEL, p.level(social));
        assertEquals(0, p.characterXp(), "a bonus skill at 99 (and past it) gives no character XP");
        assertEquals(1, p.characterLevel());
        Progress fresh = new Progress();
        fresh.startAt(social, SkillRules.HEAD_START_LEVEL);
        assertEquals(CharacterLevel.total(), fresh.characterTotal(), "nor does its head start shrink what 999 takes");
        Skill.of("bonus_skill_test", Skill.Area.ODD, true);
        assertTrue(social.levelled(), "its table may change its mind on reload");
        Skill.of("bonus_skill_test", Skill.Area.ODD, false);
    }

    @Test
    void skillLevelUpsGiveCharacterXpEqualToTheNewLevel() {
        Progress p = new Progress();
        Progress.Gain g = p.addXp(Skill.MINING, XpCurve.xpForLevel(4));
        assertEquals(List.of(2, 3, 4), g.skillLevels());
        assertEquals(2 + 3 + 4, p.characterXp());
        assertEquals(CharacterLevel.levelForXp(9), p.characterLevel());
        p.addXp(Skill.COOKING, XpCurve.xpForLevel(10));
        assertEquals(63, p.characterXp());
        p.addXp(Skill.WARRIOR, XpCurve.xpForLevel(5));
        assertEquals(63 + 14, p.characterXp());
        assertEquals(CharacterLevel.levelForXp(77), p.characterLevel());
        assertEquals(p.characterLevel() - 1, p.draftsPending());
    }

    @Test
    void everyCoreSkillAt99IsPartOfTheWay() {
        Progress p = new Progress();
        for (Skill s : Skill.core()) p.addXp(s, XpCurve.xpForLevel(99));
        assertEquals(CharacterLevel.levelForXp(30 * CharacterLevel.SKILL_XP), p.characterLevel());
        assertTrue(p.characterLevel() > 149 && p.characterLevel() < 999);
        assertEquals(p.characterLevel() - 1, p.draftsEarned());
    }

    @Test
    void thirtyCoreSkillsInThreeAreasOfTen() {
        assertEquals(Skill.CORE_COUNT, Skill.core().size());
        for (Skill.Area a : List.of(Skill.Area.SETTLE, Skill.Area.MAKE, Skill.Area.FIGHT)) {
            assertEquals(10, a.skills().stream().filter(Skill::isCore).count(), a.id());
        }
        assertEquals(List.of(Skill.WARRIOR, Skill.SENTINEL, Skill.ARCHERY, Skill.GUNNERY, Skill.CHANNELING,
                Skill.WARDING, Skill.SUMMONING, Skill.PERFORMANCE, Skill.THROWING, Skill.SIEGECRAFT),
                Skill.Area.FIGHT.skills().stream().filter(Skill::isCore).toList());
        for (Skill s : Skill.core()) assertEquals(s.area() == Skill.Area.FIGHT, s.isCombat(), s.id());
        assertEquals(Skill.CHANNELING, Skill.byId("channeling").orElseThrow());
        assertEquals(Skill.CHANNELING, Skill.byId(" Channeling ").orElseThrow());
    }

    @Test
    void dataSkillsRegisterOnceAndTheirTableSetsTheArea() {
        Skill falling = Skill.named("test_falling");   // an XP table loaded first
        assertEquals(Skill.Area.ODD, falling.area());
        assertSame(falling, Skill.of("test_falling", Skill.Area.FIGHT));   // then its skill table
        assertEquals(Skill.Area.FIGHT, falling.area());
        assertSame(falling, Skill.named("test_falling"));
        assertEquals(Skill.Area.FIGHT, falling.area());
        assertSame(falling, Skill.of("test_falling", Skill.Area.ODD));
        assertFalse(falling.isCore());
        assertFalse(falling.isCombat());
        assertSame(falling, Skill.byId("test_falling").orElseThrow());
        assertTrue(Skill.Area.ODD.skills().contains(falling));
        assertSame(Skill.MINING, Skill.of("mining", Skill.Area.ODD));
        assertEquals(Skill.Area.SETTLE, Skill.MINING.area());
        assertThrows(IllegalArgumentException.class, () -> Skill.of("Bad Id", Skill.Area.ODD));
        assertThrows(IllegalArgumentException.class, () -> Skill.named("defense"));
        assertThrows(IllegalArgumentException.class, () -> Skill.require("no_such_skill_here"));
        assertEquals(Skill.Area.ODD, Skill.Area.byId("nonsense"));
        Progress p = new Progress();
        p.addXp(falling, XpCurve.xpForLevel(3));
        assertEquals(3, p.level(falling));
        assertTrue(p.discovered(falling));
    }

    @Test
    void retiredSkillsMigrateToWarriorAndSentinel() {
        for (String old : List.of("blades", "blunt", "polearms")) {
            assertTrue(Skill.byId(old).isEmpty(), old);
            assertTrue(Skill.retired(old), old);
            assertEquals(Skill.WARRIOR, Skill.migrated(old).orElseThrow(), old);
            assertThrows(IllegalArgumentException.class, () -> Skill.of(old, Skill.Area.FIGHT));
        }
        assertEquals(Skill.SENTINEL, Skill.migrated("defense").orElseThrow());
        assertEquals(Skill.MINING, Skill.migrated("mining").orElseThrow());
        assertTrue(Skill.migrated("no_such_skill").isEmpty());
    }

    @Test
    void backgroundsFirstsRingsAndBonus() {
        Progress p = new Progress();
        Background smith = new Background("smiths_apprentice", "Smith's apprentice", Background.Group.TRADE,
                List.of(Skill.SMITHING, Skill.MINING), "", "burn_scarred", "");
        assertTrue(p.chooseBackground(smith));
        assertFalse(p.chooseBackground(smith));
        assertEquals(5, p.level(Skill.SMITHING));
        assertEquals(0, p.characterXp());
        assertEquals(1, p.characterLevel());
        assertFalse(p.buyOffFlaw(), "no offer to spend at character level 1");
        assertEquals(5.0, p.first("make:minecraft:bread"));
        assertEquals(1.0, p.first("make:minecraft:bread"));
        assertEquals(3, SkillRules.ringCap(19));
        assertEquals(4, SkillRules.ringCap(20));
        assertEquals(5, SkillRules.ringCap(45));
        assertEquals(6, SkillRules.ringCap(70));
        assertEquals(0.0, FlatBonus.scale(1));
        assertEquals(0.5, FlatBonus.scale(50), 1e-9);
        assertEquals(1.0, FlatBonus.scale(99), 1e-9);
        assertEquals(1.0, FlatBonus.scale(150), 1e-9, "trained levels stop at the 99 figure");
        assertEquals(1.2040816, FlatBonus.scale(99, 20), 1e-6, "bonus levels carry the line past 99");
        assertEquals(1.0, FlatBonus.scale(150, 0), 1e-9, "trained levels past 99 still count as 99");
        assertEquals(0.5, FlatBonus.scale(40, 10), 1e-9, "bonus levels count below 99 too");
        assertEquals(0.5, FlatBonus.scale(50, -5), 1e-9, "a negative bonus is none");
        assertEquals(0.25, FlatBonus.at(0.5, 50), 1e-9);
        assertEquals(1.0, SkillRules.levelGapFactor(300, 30));
        assertTrue(SkillRules.levelGapFactor(50, 60) < 0.2);
        assertTrue(SkillRules.levelGapFactor(600, 40) > 1.5);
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
    void importanceWeighsSkillsOnTheCharacterLevel() {
        assertEquals(4.0, CharacterLevel.weight(1));
        assertEquals(1.0, CharacterLevel.weight(Skill.DEFAULT_IMPORTANCE), "the middle rank weighs what every skill once did");
        assertEquals(0.25, CharacterLevel.weight(5));
        assertEquals(16.0, CharacterLevel.weight(1) / CharacterLevel.weight(5));
        assertThrows(IllegalArgumentException.class, () -> Skill.named("test_rank_bad").importance(6));
        Skill pillar = Skill.of("test_rank_pillar", Skill.Area.ODD).importance(1);
        Skill flavour = Skill.of("test_rank_flavour", Skill.Area.ODD).importance(5);
        Skill bonus = Skill.of("test_rank_bonus", Skill.Area.ODD, false).importance(1);
        assertEquals(0.0, CharacterLevel.weight(bonus), "a bonus skill weighs nothing, whatever its rank");

        Progress p = new Progress();
        p.addXp(pillar, XpCurve.xpForLevel(10));
        p.addXp(flavour, XpCurve.xpForLevel(10));
        assertEquals(4 * 54 + 54 / 4.0, p.characterXp(), 1e-9, "levels 2..10 are 54 character XP, weighed by rank");

        CharacterLevel.skills(List.of(pillar, flavour, bonus));
        assertEquals(4.25 * CharacterLevel.SKILL_XP, CharacterLevel.total());
        Progress q = new Progress();
        q.addXp(pillar, XpCurve.xpForLevel(99));
        q.addXp(flavour, XpCurve.xpForLevel(99));
        assertEquals(999, q.characterLevel(), "every skill at 99 is still 999");
        Progress r = new Progress();
        r.addXp(pillar, XpCurve.xpForLevel(99));
        Progress s = new Progress();
        s.addXp(flavour, XpCurve.xpForLevel(99));
        assertTrue(r.characterLevel() > s.characterLevel() + 500, r.characterLevel() + " vs " + s.characterLevel());
        CharacterLevel.skills(142);
    }

    @Test
    void manaCrystalsGrowTheOneBar() {
        Progress p = new Progress();
        assertEquals(0, p.focusCapacity());
        for (int i = 0; i < 3; i++) assertTrue(p.raise(Attribute.FOCUS));
        p.restoreAttribute(Attribute.STAMINA, 2);
        assertEquals(3 * (Attribute.FOCUS.mana + Attribute.FOCUS.resonance), p.focusCapacity());
        assertEquals(p.manaBonus() + p.resonanceBonus(), p.focusCapacity());
    }
}
