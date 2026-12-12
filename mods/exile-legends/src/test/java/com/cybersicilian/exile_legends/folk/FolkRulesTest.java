package com.cybersicilian.exile_legends.folk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.names.PersonNamer;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Needs;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FolkRulesTest {
    static final TraitBook BOOK = new TraitBook(List.of(
            new Trait("gourmand", Map.of("food", 0.15), "kitchen", "", "quarrel", 0, Set.of("frugal")),
            new Trait("frugal", Map.of("food", -0.1, "work", 0.1), "", "", "refuse", 0, Set.of()),
            new Trait("gregarious", Map.of("community", 0.15), "tavern", "", "", 0.6, Set.of("solitary")),
            new Trait("solitary", Map.of("community", -0.1, "home", 0.1), "study", "", "sulk", -0.6, Set.of()),
            new Trait("tinkerer", Map.of("work", 0.1), "workshop", "c:ingots/copper", "sulk", 0, Set.of())),
            List.of(new Likes.Material("c:ingots/copper", "copper"), new Likes.Material("minecraft:wool", "wool")),
            List.of(new Likes.Food("minecraft:baked_potato", "baked potatoes", "produce")),
            List.of("tavern", "shrine"), named(List.of("Mara", "Wren"), List.of("Tobin", "Hal")));

    /** A namer for tests: a woman's or a man's given name from the lists, and Saltmarsh or Reed. */
    static PersonNamer named(List<String> women, List<String> men) {
        return (sex, r) -> {
            List<String> given = sex == Sex.FEMALE ? women : men;
            return given.get(r.nextInt(given.size())) + " " + List.of("Saltmarsh", "Reed").get(r.nextInt(2));
        };
    }

    static Folk folk(String... traits) {
        Folk f = new Folk(UUID.randomUUID(), UUID.randomUUID(), "Test");
        f.traits.addAll(List.of(traits));
        return f;
    }

    @Test
    void newcomersGetTwoOrThreeTraitsThatDoNotClash() {
        Random r = new Random(7);
        for (int i = 0; i < 200; i++) {
            Folk f = FolkRules.create(UUID.randomUUID(), UUID.randomUUID(), BOOK, r);
            assertTrue(f.traits.size() >= 2 && f.traits.size() <= 3, "traits: " + f.traits);
            for (String a : f.traits) for (String b : f.traits) assertFalse(FolkRules.clashes(BOOK, a, b), f.traits.toString());
            assertFalse(f.likes.food().isEmpty());
            assertFalse(f.likes.room().isEmpty());
            if (f.has("tinkerer")) assertEquals("c:ingots/copper", f.likes.material());
            assertTrue(f.name.contains(" "));
        }
    }

    /** #454: a specialist's name follows the body their definition gives them, not the UUID's. */
    @Test
    void specialistsAreNamedForTheirBody() {
        TraitBook book = new TraitBook(List.of(), List.of(), List.of(), List.of(), named(List.of("Mara", "Wren"), List.of("Tobin", "Hal")));
        Random r = new Random(11);
        for (int i = 0; i < 200; i++) {
            UUID id = UUID.randomUUID();
            assertTrue(FolkRules.drawnFemale(id, Optional.of(true)));
            assertFalse(FolkRules.drawnFemale(id, Optional.of(false)));
            assertEquals(com.cybersicilian.exile_commons.look.Looks.female(id), FolkRules.drawnFemale(id, Optional.empty()),
                    "no body given: the id decides");
            String woman = FolkRules.create(id, UUID.randomUUID(), book, r, true).name;
            String man = FolkRules.create(id, UUID.randomUUID(), book, r, false).name;
            assertTrue(woman.startsWith("Mara ") || woman.startsWith("Wren "), woman);
            assertTrue(man.startsWith("Tobin ") || man.startsWith("Hal "), man);
        }
    }

    @Test
    void traitsShiftNeedWeights() {
        Needs n = new Needs();
        n.food = 20;
        n.home = 80;
        n.work = 80;
        n.safety = 80;
        n.community = 80;
        double[] w = FolkRules.weights(folk("gourmand"), BOOK);
        assertEquals(1.0, w[0] + w[1] + w[2] + w[3] + w[4], 1e-9);
        assertTrue(FolkRules.weightShift(folk("gourmand"), BOOK, n) < 0, "a hungry gourmand feels it more");
        assertTrue(FolkRules.weightShift(folk("frugal"), BOOK, n) > 0, "a frugal one minds less");
        assertEquals(0, FolkRules.weightShift(folk(), BOOK, n), 1e-9);
    }

    @Test
    void memoriesFadeAndAreCapped() {
        Folk f = folk();
        f.remember(new Memory("gift", 10, 0, 10), 0);
        assertEquals(10, f.memoryMood(0), 1e-9);
        assertEquals(5, f.memoryMood(5), 1e-9);
        assertEquals(0, f.memoryMood(10), 1e-9);
        f.remember(new Memory("gift", 4, 1, 10), 1);
        assertEquals(1, f.memories().size(), "same kind about the same one replaces");
        for (int i = 0; i < 20; i++) f.remember(new Memory("k" + i, -20, 2, 10), 2);
        assertEquals(Folk.MEMORY_CAP, f.memories().size());
        assertEquals(-Folk.MEMORY_MOOD_CAP, f.memoryMood(2), 1e-9);
        assertEquals(20, new Memory("x", 99, 0, 1).weight());
    }

    @Test
    void griefIsEasedByBurialAndStone() {
        Folk mara = folk(), tobin = folk(), other = folk();
        FolkRules.tie(mara, tobin, Tie.Kind.COUPLE, Tie.Kind.COUPLE, 0);
        FolkRules.grieve(mara.id, "Mara", List.of(mara, tobin, other), 10);
        assertTrue(tobin.tie(mara.id).isEmpty());
        assertEquals(-18, tobin.memory("grief", mara.id).orElseThrow().strength(10), 1e-9);
        assertEquals(-Folk.MEMORY_MOOD_CAP, tobin.memoryMood(10), 1e-9, "memories are capped together");
        assertEquals(-2, other.memoryMood(10), 1e-9);
        FolkRules.buried(mara.id, "Mara", List.of(tobin, other), 12, true);
        double afterBurial = tobin.memory("grief", mara.id).orElseThrow().strength(12);
        assertTrue(afterBurial > -18 * 0.6 && afterBurial < 0, "grief halves: " + afterBurial);
        assertTrue(tobin.memory("laid_to_rest", mara.id).isPresent());
        FolkRules.headstone(mara.id, "Mara", List.of(tobin), 13);
        assertTrue(tobin.memoryMood(13) > -5, "the stone eases it: " + tobin.memoryMood(13));
        assertEquals(0, tobin.memoryMood(40), 1e-9, "and in time they move on");
    }

    @Test
    void sharedWorkMakesTiesAndClashesMakeRivals() {
        Settlement s = new Settlement(UUID.randomUUID(), "T", 0);
        Map<UUID, Folk> all = new HashMap<>();
        for (int i = 0; i < 6; i++) {
            Townsperson p = new Townsperson(UUID.randomUUID(), null);
            p.profession = "farmer";
            s.people.add(p);
            Folk f = folk(i % 2 == 0 ? "gourmand" : "frugal", "gregarious");
            all.put(p.id, new Folk(p.id, s.id, "F" + i));
            all.get(p.id).traits.addAll(f.traits);
        }
        Random r = new Random(1);
        for (long d = 0; d < 60; d++) FolkRules.day(s, all, BOOK, Profession.defaults(), d, r, 1.0);
        long friends = all.values().stream().flatMap(f -> f.ties.values().stream())
                .filter(t -> t.kind() == Tie.Kind.FRIEND || t.kind() == Tie.Kind.COUPLE).count();
        long rivals = all.values().stream().flatMap(f -> f.ties.values().stream())
                .filter(t -> t.kind() == Tie.Kind.RIVAL).count();
        assertTrue(friends > 0, "co-workers become friends");
        assertTrue(rivals > 0, "gourmand and frugal fall out");
        all.values().forEach(f -> assertTrue(f.ties.size() <= FolkRules.TIE_CAP));
        all.values().forEach(f -> f.ties.values().forEach(t ->
                assertTrue(all.get(t.other()).tie(f.id).isPresent(), "ties are held from both ends")));
    }

    @Test
    void blackMoodActsByTrait() {
        Settlement s = new Settlement(UUID.randomUUID(), "T", 0);
        Townsperson grump = new Townsperson(UUID.randomUUID(), null);
        Townsperson other = new Townsperson(UUID.randomUUID(), null);
        UUID player = UUID.randomUUID();
        grump.relationships.put(player, -10);
        grump.needs.food = grump.needs.home = grump.needs.work = grump.needs.safety = grump.needs.community = 5;
        s.people.add(grump);
        s.people.add(other);
        Map<UUID, Folk> all = new HashMap<>();
        Folk g = new Folk(grump.id, s.id, "Grump");
        g.traits.add("frugal");
        all.put(grump.id, g);
        all.put(other.id, new Folk(other.id, s.id, "Other"));
        FolkRules.DayResult r = FolkRules.day(s, all, BOOK, Map.of(), 5, new Random(0), 1.0);
        assertEquals(1, r.blackMoods().size());
        assertEquals(FolkRules.BlackMood.REFUSE, r.blackMoods().get(0).what());
        assertTrue(g.refuses(player, 6));
        assertFalse(g.refuses(player, 5 + FolkRules.REFUSE_DAYS + 1));
        assertTrue(FolkRules.day(s, all, BOOK, Map.of(), 6, new Random(0), 1.0).blackMoods().isEmpty(),
                "not again the next day");

        g.traits.set(0, "gourmand");
        FolkRules.DayResult q = FolkRules.day(s, all, BOOK, Map.of(), 9, new Random(0), 1.0);
        assertEquals(FolkRules.BlackMood.QUARREL, q.blackMoods().get(0).what());
        assertTrue(all.get(other.id).memory("quarrel", g.id).isPresent(), "the quarrel is remembered by both");
        assertEquals(Tie.Kind.RIVAL, g.tie(other.id).orElseThrow().kind());
    }

    @Test
    void likedThingsAreRememberedAndSaid() {
        Settlement s = new Settlement(UUID.randomUUID(), "T", 0);
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        s.people.add(p);
        s.market.setStock("produce", 10);
        s.rooms.put(RoomType.TAVERN, 1);
        Folk f = new Folk(p.id, s.id, "Mara");
        f.likes = new Likes("", "", "minecraft:baked_potato", "baked potatoes", "produce", "tavern");
        FolkRules.day(s, Map.of(p.id, f), BOOK, Map.of(), 1, new Random(0), 1.0);
        assertTrue(f.memory("liked_dish", null).isPresent());
        assertTrue(f.memory("liked_room", null).isPresent());
        assertEquals("memory.liked_dish", FolkRules.onMind(f, p.needs, 1).key());

        Folk plain = folk();
        Needs n = new Needs();
        n.safety = 10;
        assertEquals("need.safety", FolkRules.onMind(plain, n, 0).key());
        assertEquals("content", FolkRules.onMind(plain, new Needs(), 0).key());
    }

    @Test
    void oneGiftADayCounts() {
        Folk f = folk();
        UUID player = UUID.randomUUID();
        assertTrue(FolkRules.gift(f, player, "copper", 3));
        assertFalse(FolkRules.gift(f, player, "copper", 3));
        assertTrue(FolkRules.gift(f, player, "copper", 4));
        assertEquals(5, f.memoryMood(4), 1e-9);
    }

    /** A's gift is thanked to A, never to B; the Census Board still reads the strongest memory (#1900). */
    @Test
    void memoriesAreSaidToTheRightCharacter() {
        Folk f = folk();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        java.util.function.Predicate<UUID> isPlayer = Set.of(a, b)::contains;
        FolkRules.gift(f, a, "copper", 3);
        assertEquals(new FolkRules.Thought("memory.gift", "copper"), FolkRules.onMind(f, new Needs(), 3, a, isPlayer));
        assertEquals("content", FolkRules.onMind(f, new Needs(), 3, b, isPlayer).key());
        assertEquals("memory.gift", FolkRules.onMind(f, new Needs(), 3).key(), "the Census Board says it");

        Folk other = folk();
        FolkRules.quarrel(f, other, 3);   // stronger than the gift, and about a townsperson: anyone may hear it
        assertEquals("memory.gift", FolkRules.onMind(f, new Needs(), 3, a, isPlayer).key(), "the asker's own comes first");
        assertEquals("memory.quarrel", FolkRules.onMind(f, new Needs(), 3, b, isPlayer).key());
        assertEquals("memory.quarrel", FolkRules.onMind(f, new Needs(), 3).key());
    }

    @Test
    void tiesLiftMoodOnlyWhileTheOtherLivesHere() {
        Folk a = folk(), b = folk(), c = folk();
        FolkRules.tie(a, b, Tie.Kind.FRIEND, Tie.Kind.FRIEND, 0);
        FolkRules.tie(a, c, Tie.Kind.RIVAL, Tie.Kind.RIVAL, 0);
        assertEquals(1.5 - 2, FolkRules.tieMood(a, Set.of(a.id, b.id, c.id)), 1e-9);
        assertEquals(1.5, FolkRules.tieMood(a, Set.of(a.id, b.id)), 1e-9);
    }

    @Test
    void pastAppliesTraitLeanAndLastingMemory() {
        Folk f = folk("gregarious", "frugal");
        var siteId = new com.cybersicilian.exile.rules.realm.model.Ids.SiteId(42);
        var facts = new com.cybersicilian.exile.rules.story.Past.Facts(
                siteId,
                com.cybersicilian.exile.rules.story.Past.OriginKind.STANDING_TOWN,
                1L,
                com.cybersicilian.exile.rules.story.Past.BefellKind.PLAGUE,
                2L,
                com.cybersicilian.exile.rules.story.Past.TieKind.KIN_IN_TOWN,
                Optional.empty(),
                Optional.of(siteId));
        FolkRules.applyPast(f, BOOK, facts, facts.line("Oakford", ""), 5);
        assertNotNull(f.past);
        assertTrue(f.has("solitary"), "replaces the clashing gregarious trait with plague's solitary lean");
        assertFalse(f.has("gregarious"));
        assertTrue(f.memory(FolkRules.MEMORY_PAST, null).isPresent());
        FolkRules.Thought said = FolkRules.onMind(f, new Needs(), 5);
        assertEquals("memory.past", said.key());
        assertTrue(said.detail().contains("Oakford"));
    }
}
