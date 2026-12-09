package com.cybersicilian.exile.rules.character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.CalorieReserve;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile.rules.body.Sickness;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CharacterRulesTest {
    private static Effects points(int n) { return new Effects(List.of(), Map.of(), List.of(), Set.of(), n); }

    private static Effects sick(Sickness s, double v) { return new Effects(List.of(), Map.of(s, v), List.of(), Set.of(), 0); }

    private static Creation.Catalog catalog() {
        Map<String, Species> species = new LinkedHashMap<>();
        species.put("human", new Species("human", "Human", "", "Many hands", "", "", "", "settler", points(1)));
        species.put("wrought", new Species("wrought", "Wrought", "", "Riveted", "", "Sinks", "", "artificer",
                new Effects(List.of(), Map.of(), List.of(), Set.of("sinks"), 0)));
        Skill a = Skill.values()[0], b = Skill.values()[1];
        Map<String, Background> backgrounds = Map.of("fisher",
                new Background("fisher", "Fisher", Background.Group.ADVENTURER, List.of(a, b), "t", "weak_lungs", "x"));
        Map<String, Flaw> flaws = new LinkedHashMap<>();
        flaws.put("weak_lungs", new Flaw("weak_lungs", "Weak lungs", "", sick(Sickness.LUNG_SICKNESS, 2)));
        flaws.put("glass_bones", new Flaw("glass_bones", "Glass bones", "", new Effects(List.of(), Map.of(),
                List.of(new Effects.DamageScale("#minecraft:is_fall", 1.5)), Set.of(), 0)));
        flaws.put("nearsighted", new Flaw("nearsighted", "Nearsighted", "", Effects.NONE));
        return new Creation.Catalog(species, backgrounds, Set.of("diver", "night_eyes", "sure_footed"), flaws);
    }

    private static Sheet sheet(String species, List<String> boons, List<String> flaws) {
        return new Sheet("Mara Coldwater", species, "fisher", boons, flaws);
    }

    @Test
    void aHumanTakesOneBoonFree() {
        assertEquals(Optional.empty(), Creation.problem(sheet("human", List.of("diver"), List.of()), catalog()));
        assertEquals(Optional.of("points"), Creation.problem(sheet("human", List.of("diver", "night_eyes"), List.of()), catalog()));
    }

    @Test
    void flawsPayForBoons() {
        assertEquals(Optional.of("points"), Creation.problem(sheet("wrought", List.of("diver"), List.of()), catalog()));
        assertEquals(Optional.empty(), Creation.problem(sheet("wrought", List.of("diver"), List.of("glass_bones")), catalog()));
        assertEquals(1, Creation.left(sheet("human", List.of("diver"), List.of("glass_bones")), catalog()));
    }

    @Test
    void noFreePoints() {
        // An inert flaw is never offered, and the background's own flaw can't be taken again.
        assertEquals(Optional.of("flaw"), Creation.problem(sheet("wrought", List.of(), List.of("nearsighted")), catalog()));
        assertEquals(Optional.of("flaw"), Creation.problem(sheet("wrought", List.of(), List.of("weak_lungs")), catalog()));
        assertEquals(List.of("glass_bones"), Creation.pickableFlaws(catalog(), "fisher").stream().map(Flaw::id).toList());
    }

    @Test
    void clothesAreCheckedForShape() {
        Sheet plain = sheet("human", List.of(), List.of());
        assertEquals(Optional.empty(), Creation.problem(clothed(plain, "head", new Garment("exile_core:clothes/cap", "red", "")), catalog()));
        assertEquals(Optional.empty(), Creation.problem(clothed(plain, "cape", new Garment("exile_core:cloak", "", "minecraft:cross")), catalog()));
        assertEquals(Optional.of("clothes"), Creation.problem(clothed(plain, "hand", new Garment("exile_core:clothes/cap", "", "")), catalog()));
        assertEquals(Optional.of("clothes"), Creation.problem(clothed(plain, "head", new Garment("a cap", "", "")), catalog()));
        assertEquals(Optional.of("clothes"), Creation.problem(clothed(plain, "head", new Garment("exile_core:cap", "Red!", "")), catalog()));
        assertEquals(Optional.empty(), Creation.problem(clothed(plain, "cape", new Garment("exile_core:cloak", "", "", "", "long")), catalog()));
        assertEquals(Optional.of("clothes"), Creation.problem(clothed(plain, "cape", new Garment("exile_core:cloak", "", "", "", "Long!")), catalog()));
    }

    private static Sheet clothed(Sheet s, String place, Garment g) {
        return new Sheet(s.name(), s.species(), s.background(), s.boons(), s.flaws(), s.look(), Map.of(place, g));
    }

    @Test
    void capsAndUnknowns() {
        assertEquals(Optional.of("boons"), Creation.problem(sheet("human", List.of("diver", "night_eyes", "sure_footed"), List.of()), catalog()));
        assertEquals(Optional.of("boon"), Creation.problem(sheet("human", List.of("diver", "diver"), List.of("glass_bones")), catalog()));
        assertEquals(Optional.of("boon"), Creation.problem(sheet("human", List.of("flight"), List.of()), catalog()));
        assertEquals(Optional.of("species"), Creation.problem(sheet("elf", List.of(), List.of()), catalog()));
        assertEquals(Optional.of("name"), Creation.problem(new Sheet("  ", "human", "fisher", List.of(), List.of()), catalog()));
        assertEquals(Optional.of("background"), Creation.problem(new Sheet("Tam", "human", "bard", List.of(), List.of()), catalog()));
    }

    @Test
    void effectsCombine() {
        Effects both = Effects.combine(List.of(sick(Sickness.LUNG_SICKNESS, 2), sick(Sickness.LUNG_SICKNESS, 0.5), points(1),
                new Effects(List.of(), Map.of(), List.of(new Effects.DamageScale("#minecraft:is_fire", 1.5),
                        new Effects.DamageScale("minecraft:cactus", 0)), Set.of("sun_fed"), 0)));
        assertEquals(1.0, both.sicknessScale(Sickness.LUNG_SICKNESS), 1e-9);
        assertEquals(1.0, both.sicknessScale(Sickness.INFECTION), 1e-9);
        assertEquals(1, both.traitPoints());
        assertTrue(both.has("sun_fed"));
        assertEquals(1.5, both.damageScale(t -> false, tag -> tag.equals("minecraft:is_fire")), 1e-9);
        assertEquals(0.0, both.damageScale(t -> t.equals("minecraft:cactus"), tag -> false), 1e-9);
        assertFalse(points(1).acts());
    }

    @Test
    void rosterKeepsOneAwake() {
        Roster r = new Roster();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        r.put(new Roster.Sleeper(first, "A", "human", "fisher", 1, "minecraft:overworld", 0, 64, 0, 0, true, null));
        assertEquals(first, r.awake());
        assertTrue(r.find(first).orElseThrow().look().own());   // no look kept: the account's own skin
        assertTrue(r.canAdd(2));
        r.put(new Roster.Sleeper(second, "B", "wrought", "fisher", 1, "", 0, 0, 0, 0, false, null));
        assertFalse(r.canAdd(2));
        assertFalse(r.canWake(second));   // not made yet
        r.put(r.find(second).orElseThrow().named("B", "wrought", "fisher"));
        assertTrue(r.canWake(second));
        assertFalse(r.retire(first));      // the one awake stays
        assertTrue(r.wake(second));
        assertTrue(r.retire(first));
        assertEquals(1, r.sleepers().size());
    }

    @Test
    void lostPatternLeavesTheRoster() {
        Roster r = new Roster();
        UUID lost = UUID.randomUUID(), next = UUID.randomUUID();
        r.put(new Roster.Sleeper(lost, "A", "human", "fisher", 1, "", 0, 64, 0, 0, true, null));
        assertTrue(r.bury(lost));          // even the one awake
        assertTrue(r.sleepers().isEmpty());
        r.put(new Roster.Sleeper(next, "", "", "", 0, "", 0, 64, 0, 0, false, null));
        assertEquals(next, r.awake());     // the newborn body is the one awake
        assertFalse(new Sheet("Tam", "human", "fisher", List.of(), List.of()).onePattern());
    }

    @Test
    void factionRacesCarryPrejudice() {
        Species kobold = new Species("kobold", "Kobold", "", "Kin of the Warrens", "", "Distrusted", "", "settler",
                Effects.NONE, "exile_legends:kobolds", Map.of(Species.TOWNSFOLK, -10));
        assertTrue(kobold.hasKin());
        assertEquals(-10, kobold.regard(Species.TOWNSFOLK));
        assertEquals(Species.KIN_REGARD, kobold.regard("exile_legends:kobolds"));   // its own envoys warm to it
        assertEquals(0, kobold.regard("exile_legends:deep_ones"));                  // other factions: no view
        Species human = new Species("human", "Human", "", "Many hands", "", "", "", "settler", Effects.NONE);
        assertFalse(human.hasKin());
        assertEquals(0, human.regard(Species.TOWNSFOLK));
    }

    @Test
    void aBackgroundMayDrawItsSkills() {
        Background fisher = catalog().backgrounds().get("fisher");
        Random rng = new Random(7);
        assertEquals(fisher.headStart(), fisher.draw(List.of(Skill.values()), rng));
        Background none = new Background("unremembered", "Unremembered", Background.Group.ADVENTURER, List.of(), "", "sickly", "");
        assertTrue(none.draws());
        for (int i = 0; i < 50; i++) {
            List<Skill> drawn = none.draw(List.of(Skill.values()), rng);
            assertEquals(Background.HEAD_STARTS, Set.copyOf(drawn).size());
        }
        Progress p = new Progress();
        List<Skill> drawn = none.draw(List.of(Skill.values()), rng);
        assertTrue(p.chooseBackground(none, drawn));
        for (Skill s : drawn) assertEquals(SkillRules.HEAD_START_LEVEL, p.level(s));
        assertThrows(IllegalArgumentException.class, () -> new Background("x", "X", Background.Group.MAGE,
                List.of(Skill.MINING), "", "", ""));
    }

    @Test
    void someBodiesBurnFaster() {
        CalorieReserve c = new CalorieReserve(100, 100);
        c.setBurn(2);
        assertEquals(20, c.drain(10), 1e-9);
        assertTrue(c.trySpend(30));
        assertEquals(20, c.calories(), 1e-9);
        assertFalse(c.trySpend(11));
        assertEquals(5, c.eat(5), 1e-9);   // eating is not scaled
    }
}
