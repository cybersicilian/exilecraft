package com.cybersicilian.exile_legends.family;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.names.PersonNamer;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkRules;
import com.cybersicilian.exile_legends.folk.Likes;
import com.cybersicilian.exile_legends.folk.Tie;
import com.cybersicilian.exile_legends.folk.Trait;
import com.cybersicilian.exile_legends.folk.TraitBook;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

/** Marriage, children and the family tree (#674). */
class FamilyRulesTest {
    static final CommodityRegistry GOODS = CommodityRegistry.defaults();
    static final TraitBook BOOK = new TraitBook(List.of(
            new Trait("gourmand", Map.of(), "", "", "", 0, Set.of("frugal")),
            new Trait("frugal", Map.of(), "", "", "", 0, Set.of()),
            new Trait("gregarious", Map.of(), "", "", "", 0.6, Set.of()),
            new Trait("tinkerer", Map.of(), "", "", "", 0, Set.of())),
            List.of(new Likes.Material("c:ingots/copper", "copper")),
            List.of(new Likes.Food("minecraft:bread", "bread", "meals")), List.of("tavern"),
            new CustomNamer());

    /**
     * A people of two forms, as Exile Core's cultures write them: "{given} {family}" and, one draw in three when
     * {@link #placeNames} is on, "{given} of Saltmarsh", which gives no family name.
     */
    static final class CustomNamer implements PersonNamer {
        boolean placeNames;

        @Override public String name(Sex sex, RandomGenerator r) {
            return named(sex, r, Map.of()).name();
        }

        @Override public Peoples.Named named(Sex sex, RandomGenerator r, Map<String, String> fixed) {
            String given = sex == Sex.FEMALE ? "Ana" : "Tobin";
            if (placeNames && r.nextInt(3) == 0) return new Peoples.Named(given + " of Saltmarsh", "");
            String family = fixed.getOrDefault("family", List.of("Saltmarsh", "Reed").get(r.nextInt(2)));
            return new Peoples.Named(given + " " + family, family);
        }
    }

    static Settlement fedTown() {
        Settlement s = new Settlement(UUID.randomUUID(), "Test", 1000);
        s.market.setStock("meals", 500);
        s.freeBeds = 8;
        return s;
    }

    @Test
    void noChildWithoutAFreeBed() {
        Settlement s = fedTown();
        Townsperson a = resident(s), b = resident(s);
        FamilyTree tree = new FamilyTree();
        s.freeBeds = 1;
        assertEquals(Optional.empty(), FamilyRules.cannotConceive(a.id, b.id, s, GOODS, tree));
        tree.expecting.add(new FamilyTree.Expecting(UUID.randomUUID(), UUID.randomUUID(), s.id, 5));
        assertEquals(Optional.of("no_bed"), FamilyRules.cannotConceive(a.id, b.id, s, GOODS, tree), "the one bed is spoken for");
    }

    static Townsperson resident(Settlement s) {
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        p.needs.food = p.needs.home = p.needs.work = p.needs.safety = p.needs.community = 90;
        s.people.add(p);
        return p;
    }

    @Test
    void aProposalNeedsDevotionAndNobodyElse() {
        Settlement s = fedTown();
        Townsperson p = resident(s);
        Folk f = new Folk(p.id, s.id, "Mara Reed");
        FamilyTree tree = new FamilyTree();
        UUID player = UUID.randomUUID();
        tree.member(player, "Ian", true);
        tree.member(f.id, f.name, false);
        p.relationships.put(player, 70);
        assertEquals(Optional.of("not_yet"), FamilyRules.refusesProposal(f, p, player, tree, s.day));
        p.relationships.put(player, 95);
        assertEquals(Optional.empty(), FamilyRules.refusesProposal(f, p, player, tree, s.day));
        f.ties.put(UUID.randomUUID(), new Tie(UUID.randomUUID(), Tie.Kind.COUPLE, 0));
        assertEquals(Optional.of("taken"), FamilyRules.refusesProposal(f, p, player, tree, s.day));
        f.ties.clear();
        p.grownOn = s.day + 3;
        assertEquals(Optional.of("child"), FamilyRules.refusesProposal(f, p, player, tree, s.day));
        p.grownOn = 0;
        tree.born(f.id, f.name, List.of(player), 0);
        assertEquals(Optional.of("kin"), FamilyRules.refusesProposal(f, p, player, tree, s.day));
    }

    @Test
    void couplesConceiveOnlyWhenTheTownCanFeedAChild() {
        Settlement s = fedTown();
        Townsperson a = resident(s), b = resident(s);
        Map<UUID, Folk> folk = new HashMap<>();
        Folk fa = new Folk(a.id, s.id, "Mara Reed"), fb = new Folk(b.id, s.id, "Tobin Reed");
        folk.put(a.id, fa);
        folk.put(b.id, fb);
        FolkRules.tie(fa, fb, Tie.Kind.COUPLE, Tie.Kind.COUPLE, 0);
        FamilyTree tree = new FamilyTree();
        Random always = new Random() { @Override public double nextDouble() { return 0; } };
        assertEquals(1, FamilyRules.conceive(s, folk, tree, GOODS, 10, always).size());
        assertEquals(10 + FamilyRules.EXPECTING_DAYS, tree.expecting.get(0).due());
        assertTrue(FamilyRules.conceive(s, folk, tree, GOODS, 11, always).isEmpty(), "one child at a time");
        tree.expecting.clear();
        s.market.setStock("meals", 0);
        assertTrue(FamilyRules.conceive(s, folk, tree, GOODS, 12, always).isEmpty(), "no child in hard times");
    }

    @Test
    void aPlayerHouseholdWaitsForTheirChoiceAndStopsAtThree() {
        Settlement s = fedTown();
        Townsperson p = resident(s);
        Folk spouse = new Folk(p.id, s.id, "Mara Reed");
        FamilyTree tree = new FamilyTree();
        UUID player = UUID.randomUUID();
        tree.member(player, "Ian", true);
        tree.member(spouse.id, spouse.name, false);
        assertEquals(Optional.of("not_married"), FamilyRules.startFamily(player, spouse, s, GOODS, tree, 1));
        tree.marry(player, spouse.id);
        assertEquals(Optional.empty(), FamilyRules.startFamily(player, spouse, s, GOODS, tree, 1));
        assertEquals(Optional.of("expecting"), FamilyRules.startFamily(player, spouse, s, GOODS, tree, 2));
        assertEquals(1, tree.dueIn(s.id, 1 + FamilyRules.EXPECTING_DAYS).size());
        for (int i = 0; i < FamilyRules.MAX_CHILDREN; i++) tree.born(UUID.randomUUID(), "c", List.of(player, spouse.id), 5);
        assertEquals(Optional.of("enough"), FamilyRules.startFamily(player, spouse, s, GOODS, tree, 9));
    }

    @Test
    void aChildTakesTheFamilyNameAndATraitFromEachParent() {
        Folk mum = new Folk(UUID.randomUUID(), null, "Mara Saltmarsh"), dad = new Folk(UUID.randomUUID(), null, "Tobin Reed");
        mum.family = "Saltmarsh";
        dad.family = "Reed";
        mum.traits.add("gregarious");
        dad.traits.add("tinkerer");
        Folk child = FamilyRules.child(UUID.randomUUID(), null, mum, dad, BOOK, new Random(3), true);
        assertEquals("Ana Saltmarsh", child.name);
        assertEquals("Saltmarsh", child.family, "and keeps it to pass on");
        assertTrue(child.traits.containsAll(List.of("gregarious", "tinkerer")), child.traits.toString());
        for (int seed = 0; seed < 8; seed++) {
            Folk ward = FamilyRules.child(UUID.randomUUID(), null, null, dad, BOOK, new Random(seed), false);
            assertEquals("Tobin Reed", ward.name, "a player's child takes their townsperson parent's name");
        }
    }

    @Test
    void aFineSupperRaisesTheChanceAndIsEaten() {
        Settlement s = fedTown();
        s.market.setStock("fish", 3);
        assertEquals("meals", FamilyRules.conceptionFood(s, GOODS).orElseThrow().id(), "the dearest fare first");
        assertEquals(FamilyRules.FOOD_BONUS_CAP, FamilyRules.foodBonus(GOODS.require("meals")), 1e-9);
        assertTrue(FamilyRules.foodBonus(GOODS.require("fish")) < FamilyRules.FOOD_BONUS_CAP);
        s.market.setStock("meals", 0);
        s.market.setStock("stores", 0);
        assertEquals("fish", FamilyRules.conceptionFood(s, GOODS).orElseThrow().id());
        s.market.setStock("fish", 0);
        s.market.setStock("grain", 500);
        assertTrue(FamilyRules.conceptionFood(s, GOODS).isEmpty(), "a staple is no conception food");

        Settlement t = fedTown();
        Townsperson a = resident(t), b = resident(t);
        Map<UUID, Folk> folk = new HashMap<>();
        Folk fa = new Folk(a.id, t.id, "Mara Reed"), fb = new Folk(b.id, t.id, "Tobin Reed");
        folk.put(a.id, fa);
        folk.put(b.id, fb);
        FolkRules.tie(fa, fb, Tie.Kind.COUPLE, Tie.Kind.COUPLE, 0);
        Random justOver = new Random() { @Override public double nextDouble() { return FamilyRules.CONCEIVE_CHANCE + 0.01; } };
        assertEquals(1, FamilyRules.conceive(t, folk, new FamilyTree(), GOODS, 10, justOver).size(), "the meal tipped it");
        assertEquals(499, t.market.stock("meals"), 1e-9, "and was eaten");
    }

    @Test
    void aGrownChildTakesTheTradeTheTownLacks() {
        Settlement s = fedTown();
        s.workSites.addAll(List.of("baker", "smith"));
        Townsperson smith = resident(s);
        smith.profession = "smith";
        assertEquals("baker", FamilyRules.missingTrade(s).orElseThrow());
        Townsperson baker = resident(s);
        baker.profession = "baker";
        resident(s).profession = "baker";
        assertEquals("smith", FamilyRules.missingTrade(s).orElseThrow(), "the fewest hands next");
        s.workSites.clear();
        assertTrue(FamilyRules.missingTrade(s).isEmpty());
    }

    @Test
    void theFamilyNamePassesOnlyWhereTheCustomHasOne() {
        // Read from the custom, not the shape: a name that looks like "Given Family" but whose form gave no family
        // name (two given names, a patronym) passes nothing on.
        Folk twoGiven = new Folk(UUID.randomUUID(), null, "Tobin Hal");
        Folk child = FamilyRules.child(UUID.randomUUID(), null, twoGiven, null, BOOK, new Random(5), false);
        assertFalse(child.name.endsWith(" Hal"), child.name);
        CustomNamer places = new CustomNamer();
        places.placeNames = true;
        TraitBook book = new TraitBook(BOOK.all(), List.of(), List.of(), List.of(), places);
        Folk dad = new Folk(UUID.randomUUID(), null, "Tobin Reed");
        dad.family = "Reed";
        boolean place = false, reed = false;
        for (int seed = 0; seed < 40; seed++) {
            Folk kid = FamilyRules.child(UUID.randomUUID(), null, dad, null, book, new Random(seed), true);
            if (kid.family.isEmpty()) {
                assertEquals("Ana of Saltmarsh", kid.name, "the child's own form names a place, so no family name");
                place = true;
            } else {
                assertEquals("Ana Reed", kid.name);
                reed = true;
            }
        }
        assertTrue(place && reed, "both of the people's forms drawn");
    }

    @Test
    void theTreeKnowsCloseKinAndKeepsTheDead() {
        FamilyTree tree = new FamilyTree();
        UUID gran = UUID.randomUUID(), mum = UUID.randomUUID(), kid = UUID.randomUUID(), sib = UUID.randomUUID();
        tree.member(gran, "Gran", false);
        tree.born(mum, "Mum", List.of(gran), 0);
        tree.born(kid, "Kid", List.of(mum), 10);
        tree.born(sib, "Sib", List.of(mum), 12);
        assertTrue(tree.related(kid, gran));
        assertTrue(tree.related(kid, sib));
        assertFalse(tree.related(gran, UUID.randomUUID()));
        tree.died(gran, 20);
        assertEquals("Gran", tree.name(gran));
        assertFalse(tree.get(gran).orElseThrow().alive());
        assertEquals(List.of(kid, sib), tree.children(mum));
    }

    @Test
    void aCoupleOfThirtyDaysWedsOnceAndOnlyThen() {
        Settlement s = fedTown();
        Townsperson a = resident(s), b = resident(s);
        Map<UUID, Folk> folk = new HashMap<>();
        Folk fa = new Folk(a.id, s.id, "Mara Reed"), fb = new Folk(b.id, s.id, "Tobin Reed");
        folk.put(a.id, fa);
        folk.put(b.id, fb);
        FolkRules.tie(fa, fb, Tie.Kind.COUPLE, Tie.Kind.COUPLE, 5);
        FamilyTree tree = new FamilyTree();
        tree.member(a.id, fa.name, false);
        tree.member(b.id, fb.name, false);
        assertTrue(FamilyRules.weddings(s, folk, tree, 5 + FamilyRules.WED_AFTER_DAYS - 1).isEmpty(), "not yet");
        List<FamilyRules.Wedding> wed = FamilyRules.weddings(s, folk, tree, 5 + FamilyRules.WED_AFTER_DAYS);
        assertEquals(1, wed.size(), "each pair once");
        assertEquals(Set.of(a.id, b.id), Set.of(wed.get(0).a(), wed.get(0).b()));
        tree.marry(a.id, b.id);
        assertTrue(FamilyRules.weddings(s, folk, tree, 60).isEmpty(), "a married couple doesn't wed again");
    }

    @Test
    void mournersAreTheGrievingAndTheKinNotTheTown() {
        Settlement s = fedTown();
        UUID dead = UUID.randomUUID();
        Folk friend = new Folk(UUID.randomUUID(), s.id, "Ana Reed"), son = new Folk(UUID.randomUUID(), s.id, "Tobin Reed"),
                stranger = new Folk(UUID.randomUUID(), s.id, "Ana Saltmarsh");
        FamilyTree tree = new FamilyTree();
        tree.member(dead, "Mara Reed", false);
        tree.born(son.id, son.name, List.of(dead), 0);
        friend.ties.put(dead, new Tie(dead, Tie.Kind.FRIEND, 0));
        FolkRules.grieve(dead, "Mara Reed", List.of(friend, son, stranger), 10);
        assertEquals(Set.of(friend.id, son.id), FamilyRules.mourners(dead, List.of(friend, son, stranger), tree, 11));
    }
}
