package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Shell.Part;
import com.cybersicilian.exile.rules.Shell.Result;
import com.cybersicilian.exile.rules.Shell.Role;
import com.cybersicilian.exile.rules.Shell.Spec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ShellTest {
    /** A foundry-like shell: 4 to 12 blocks, needs an item in and an item out. */
    static final Spec FOUNDRY = new Spec(4, 12, Set.of(Role.ITEM_IN, Role.ITEM_OUT));

    static List<Part> casing(int n) {
        List<Part> parts = new ArrayList<>();
        for (int i = 0; i < n; i++) parts.add(Part.casing(new Pos(i, 0, 0)));
        return parts;
    }

    @Test
    void readsPortsByRole() {
        List<Part> parts = casing(4);
        parts.add(Part.port(new Pos(0, 1, 0), Role.ITEM_IN));
        parts.add(Part.port(new Pos(1, 1, 0), Role.ITEM_OUT));
        parts.add(Part.port(new Pos(2, 1, 0), Role.ITEM_IN));
        Result r = Shell.read(FOUNDRY, parts);
        assertTrue(r.valid());
        assertEquals(7, r.size());
        assertEquals(List.of(new Pos(0, 1, 0), new Pos(2, 1, 0)), r.ports(Role.ITEM_IN));
        assertEquals(List.of(new Pos(1, 1, 0)), r.ports(Role.ITEM_OUT));
        assertEquals(List.of(), r.ports(Role.POWER));
    }

    @Test
    void namesTheMissingPort() {
        List<Part> parts = casing(5);
        parts.add(Part.port(new Pos(0, 1, 0), Role.ITEM_IN));
        assertEquals(Optional.of("missing_port:item_out"), Shell.read(FOUNDRY, parts).failure());
        // A shell with no ports at all names the first role the spec needs, in role order.
        assertEquals(Optional.of("missing_port:item_in"), Shell.read(FOUNDRY, casing(6)).failure());
    }

    @Test
    void sizeBoundsComeFirst() {
        assertEquals(Optional.of("too_small"), Shell.read(FOUNDRY, casing(3)).failure());
        assertEquals(Optional.of("too_large"), Shell.read(FOUNDRY, casing(13)).failure());
        // A spec with no required ports takes plain casing.
        assertTrue(Shell.read(new Spec(1, 8, Set.of()), casing(2)).valid());
    }

    @Test
    void rolesHaveOneGrammar() {
        assertEquals("ports/item_out", Role.ITEM_OUT.tagPath());
        assertEquals(Optional.of(Role.FLUID_IN), Role.of("fluid_in"));
        assertEquals(Optional.empty(), Role.of("filter"));
        assertTrue(Role.ITEM_IN.takesIn() && !Role.ITEM_IN.givesOut());
        assertTrue(Role.FLUID_OUT.givesOut() && !Role.FLUID_OUT.takesIn());
        assertTrue(Role.POWER.takesIn() && Role.POWER.givesOut());
        assertEquals(Role.ITEM_IN, Role.POWER.next()); // the wrench cycles back round
    }

    static final List<HeatLevel> NO_COILS = List.of();

    @Test
    void heatIsTheFuelWithoutCoils() {
        assertEquals(Optional.of(HeatLevel.HOT), Shell.heat(Optional.of(HeatLevel.HOT), NO_COILS, 4));
        assertEquals(Optional.empty(), Shell.heat(Optional.empty(), NO_COILS, 4));
    }

    @Test
    void aFullPyrrhiumRingHoldsStarfireWithNoFuel() {
        List<HeatLevel> ring = List.of(HeatLevel.STARFIRE, HeatLevel.STARFIRE, HeatLevel.STARFIRE, HeatLevel.STARFIRE);
        assertEquals(Optional.of(HeatLevel.STARFIRE), Shell.heat(Optional.empty(), ring, 4));
        assertEquals(Optional.of(HeatLevel.STARFIRE), Shell.heat(Optional.of(HeatLevel.HOT), ring, 4));
    }

    @Test
    void aBrokenRingFallsBackToTheFuel() {
        List<HeatLevel> three = List.of(HeatLevel.STARFIRE, HeatLevel.STARFIRE, HeatLevel.STARFIRE);
        assertEquals(Optional.of(HeatLevel.HOT), Shell.heat(Optional.of(HeatLevel.HOT), three, 4));
        assertEquals(Optional.empty(), Shell.heat(Optional.empty(), three, 4));
    }

    @Test
    void aMixedRingGivesItsWeakestFullRung() {
        List<HeatLevel> mixed = List.of(HeatLevel.STARFIRE, HeatLevel.STARFIRE, HeatLevel.BLAZING, HeatLevel.BLAZING);
        assertEquals(Optional.of(HeatLevel.BLAZING), Shell.heat(Optional.empty(), mixed, 4));
        assertEquals(Optional.of(HeatLevel.STARFIRE), Shell.heat(Optional.of(HeatLevel.STARFIRE), mixed, 4));
    }

    @Test
    void coilTagsFollowTheRung() {
        assertEquals("coils/starfire", Shell.coilTagPath(HeatLevel.STARFIRE));
    }
}
