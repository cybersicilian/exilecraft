package com.cybersicilian.exile.rules.keys;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.keys.KeyArbiter.Claim;
import com.cybersicilian.exile.rules.keys.KeyCondition.*;
import com.cybersicilian.exile.rules.keys.KeyWorld.Hand;
import com.cybersicilian.exile.rules.keys.KeyWorld.Slot;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class KeysTest {
    /** A player holding one item in the main hand, wearing one helmet, maybe riding, maybe in the air. */
    record World(String main, String head, String vehicle, boolean airborne, double vy, Set<String> tags)
            implements KeyWorld {
        public boolean holding(Hand hand, IdPattern items) { return hand != Hand.OFF && items.matches(main, tags::contains); }
        public boolean wearing(Slot slot, IdPattern items) { return slot != Slot.FEET && items.matches(head, t -> false); }
        public boolean riding(IdPattern v) { return vehicle != null && v.matches(vehicle, t -> false); }
        public boolean airborne() { return airborne; }
        public boolean falling() { return airborne && vy < 0; }
        public boolean inScreen() { return false; }
        public boolean held(String binding) { return false; }
    }

    static World onFoot(String main) { return new World(main, "tconstruct:plate_helmet", null, false, 0, Set.of()); }

    static IdPattern ids(String... e) { return IdPattern.of(List.of(e)); }

    @Test
    void patternsReadIdsGlobsAndTags() {
        assertTrue(ids("chiselsandbits:*").matches("chiselsandbits:chisel_iron", t -> false));
        assertTrue(ids("*:*tube*").matches("petrolsparts:pneumatic_tube", t -> false));
        assertFalse(ids("create:schematic").matches("create:schematic_and_quill", t -> false));
        assertTrue(ids("#c:tools/bow").matches("tconstruct:longbow", "c:tools/bow"::equals));
        assertFalse(ids("a:b").matches(null, t -> true));
    }

    @Test
    void holdingATakesTheKeyOnlyWhileHeld() {
        KeyCondition chisel = new Holding(Hand.EITHER, ids("chiselsandbits:*"));
        List<Claim> withChisel = List.of(
                new Claim("spell_wheel", "r", "NONE", 0, true),
                new Claim("chisel_menu", "r", "NONE", 4, chisel.test(onFoot("chiselsandbits:chisel_iron"))));
        assertEquals(Set.of("chisel_menu"), KeyArbiter.winners(withChisel));

        List<Claim> withSword = List.of(
                new Claim("spell_wheel", "r", "NONE", 0, true),
                new Claim("chisel_menu", "r", "NONE", 4, chisel.test(onFoot("tconstruct:broadsword"))));
        assertEquals(Set.of("spell_wheel"), KeyArbiter.winners(withSword));
    }

    @Test
    void modifiersAndUnboundKeysAreTheirOwnSlots() {
        List<Claim> claims = List.of(
                new Claim("plain", "r", "NONE", 0, true),
                new Claim("alt", "r", "ALT", 0, true),
                new Claim("off1", KeyArbiter.UNBOUND, "NONE", 0, true),
                new Claim("off2", KeyArbiter.UNBOUND, "NONE", 5, true),
                new Claim("dead", "r", "NONE", 9, false));
        assertEquals(Set.of("plain", "alt", "off1", "off2"), KeyArbiter.winners(claims));
    }

    @Test
    void equalClaimsBothFireAsInVanilla() {
        List<Claim> claims = List.of(new Claim("a", "g", "NONE", 0, true), new Claim("b", "g", "NONE", 0, true));
        assertEquals(Set.of("a", "b"), KeyArbiter.winners(claims));
    }

    @Test
    void fallingAndRidingAreReadFromTheWorld() {
        World falling = new World("x:y", "x:y", null, true, -0.5, Set.of());
        World rising = new World("x:y", "x:y", null, true, 0.4, Set.of());
        World seated = new World("x:y", "x:y", "create:seat", false, 0, Set.of());
        assertTrue(new Falling().test(falling));
        assertFalse(new Falling().test(rising));
        assertTrue(new All(List.of(new Airborne(), new Not(new Falling()))).test(rising));
        assertTrue(new Riding(ids("create:*")).test(seated));
        assertFalse(new Riding(IdPattern.ANY).test(rising));
    }

    @Test
    void disjointProvesOnlyWhatItCan() {
        KeyCondition saw = new Holding(Hand.MAIN, ids("dndesires:handheld_saw"));
        KeyCondition drill = new Holding(Hand.MAIN, ids("dndesires:handheld_drill"));
        assertTrue(KeyCondition.disjoint(saw, drill));
        assertFalse(KeyCondition.disjoint(new Holding(Hand.EITHER, ids("a:b")), new Holding(Hand.EITHER, ids("a:c"))));
        assertTrue(KeyCondition.disjoint(new Holding(Hand.MAIN, ids("a:*")), new Holding(Hand.MAIN, ids("b:c"))));
        assertFalse(KeyCondition.disjoint(new Holding(Hand.MAIN, ids("a:*")), new Holding(Hand.MAIN, ids("a:c"))));
        assertFalse(KeyCondition.disjoint(new Holding(Hand.MAIN, ids("*:*tube*")), new Holding(Hand.MAIN, ids("a:*"))));
        assertFalse(KeyCondition.disjoint(new Holding(Hand.MAIN, ids("#c:tools/bow")), new Holding(Hand.MAIN, ids("a:b"))));
        assertTrue(KeyCondition.disjoint(new Riding(ids("create:*")), new Riding(ids("createbigcannons:*"))));
        assertFalse(KeyCondition.disjoint(new Riding(IdPattern.ANY), new Riding(ids("create:seat"))));
        assertTrue(KeyCondition.disjoint(new Falling(), new All(List.of(new Airborne(), new Not(new Falling())))));
        assertTrue(KeyCondition.disjoint(new Falling(), new Not(new Airborne())));
        assertFalse(KeyCondition.disjoint(new Airborne(), new Riding(IdPattern.ANY)));
        KeyCondition helmetA = new Wearing(Slot.HEAD, ids("create_stats:driver_helmet"));
        KeyCondition helmetB = new Wearing(Slot.HEAD, ids("create_stats:aviator_helmet"));
        assertTrue(KeyCondition.disjoint(helmetA, helmetB));
    }

    @Test
    void firstRuleNamingABindingWins() {
        KeyRules rules = new KeyRules(List.of(
                new KeyRules.Rule(List.of("key.parcool.breakfall"), new Falling(), 3, "breakfall when falling"),
                new KeyRules.Rule(List.of("key.parcool.*"), KeyCondition.ALWAYS, 1, "the rest")));
        assertEquals(3, rules.forBinding("key.parcool.breakfall").priority());
        assertEquals(1, rules.forBinding("key.parcool.crawl").priority());
        assertNull(rules.forBinding("key.jump"));
        assertThrows(IllegalArgumentException.class,
                () -> new KeyRules.Rule(List.of("x"), KeyCondition.ALWAYS, 0, "zero would tie the defaults"));
    }
}
