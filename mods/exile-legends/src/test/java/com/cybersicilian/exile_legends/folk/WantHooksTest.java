package com.cybersicilian.exile_legends.folk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.folk.Wants;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Needs;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Wants over Commons' town types (#1899): a mason who hopes to make master says so, and is glad when they do. */
class WantHooksTest {
    static final Map<String, Profession> JOBS = Map.of("mason",
            new Profession("mason", RoomType.WORKSHOP, "stone", 1, Map.of(), "masonry"));

    final Settlement town = new Settlement(new UUID(18, 99), "Stonewell", 0);
    final Townsperson mason = new Townsperson(new UUID(1, 1), null);
    final Folk folk = new Folk(mason.id, town.id, "Mara Reed");

    WantHooksTest() {
        mason.profession = "mason";
        town.people.add(mason);
    }

    @Test
    void aMasonSaysTheirHopeAndIsGladWhenItComes() {
        folk.want = new Wants.Want(Wants.Kind.MASTERY, null, "mason", 1, 0);
        Map<UUID, Folk> all = Map.of(mason.id, folk);
        assertTrue(WantHooks.step(town, all, JOBS, Set.of(), id -> false, 2).isEmpty());
        FolkRules.Thought said = FolkRules.onMind(folk, new Needs(), 2);
        assertEquals("want.mastery", said.key());
        assertEquals("mason", said.detail());

        mason.addXp("masonry", Profession.xpForLevel(Wants.MASTER_LEVEL));
        Map<Townsperson, Wants.Want> met = WantHooks.step(town, all, JOBS, Set.of(), id -> false, 3);
        assertEquals(Wants.Kind.MASTERY, met.get(mason).kind());
        assertNull(folk.want);
        assertEquals(3, folk.wantMetOn);
        Memory glad = folk.memory("hope_mastery", null).orElseThrow();
        assertEquals(Wants.MET_WEIGHT, glad.weight());
        assertEquals(Wants.MET_DAYS, glad.fadeDays());
        assertEquals("memory.hope_mastery", FolkRules.onMind(folk, new Needs(), 3).key());

        // No new want until a season on.
        WantHooks.step(town, all, JOBS, Set.of(), id -> false, 3 + Wants.NEXT_AFTER_DAYS - 1);
        assertNull(folk.want);
        WantHooks.step(town, all, JOBS, Set.of(), id -> false, 3 + Wants.NEXT_AFTER_DAYS);
        assertNotNull(folk.want);
        assertNotEquals(Wants.Kind.MASTERY, folk.want.kind());
    }

    @Test
    void childrenAndSpecialistsHoldNoWants() {
        Townsperson child = new Townsperson(new UUID(1, 2), null);
        child.grownOn = town.day + 100;
        Townsperson mender = new Townsperson(new UUID(1, 3), "exile_frontier:mender");
        town.people.add(child);
        town.people.add(mender);
        Folk c = new Folk(child.id, town.id, "Wren Reed"), m = new Folk(mender.id, town.id, "Hal Saltmarsh");
        Map<UUID, Folk> all = Map.of(mason.id, folk, child.id, c, mender.id, m);
        for (long day = 1; day <= 60; day++) WantHooks.step(town, all, JOBS, Set.of(), id -> false, day);
        assertNull(c.want);
        assertNull(m.want);
        assertNotNull(folk.want);
    }

    @Test
    void aGiftWhileTheDishWasHopedForIsThanked() {
        UUID giver = new UUID(7, 7);
        FolkRules.gift(folk, giver, "a baked potato", 8);
        Wants.Want dish = new Wants.Want(Wants.Kind.DISH, null, "baked potatoes", 1, Wants.DISH_DAYS);
        assertEquals(Set.of(giver), WantHooks.broughtBy(folk, dish, 10));
        assertTrue(WantHooks.broughtBy(folk, dish, 8 + Wants.DISH_DAYS + 1).isEmpty());
        assertTrue(WantHooks.broughtBy(folk, new Wants.Want(Wants.Kind.HOME, null, "", 1, 0), 10).isEmpty());
    }
}
