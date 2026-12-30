package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.district.YardPlan;
import com.cybersicilian.exile.rules.district.YardPlan.Point;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.cybersicilian.exile.rules.work.WorkPriority.*;
import static org.junit.jupiter.api.Assertions.*;

class ZonePrioritiesTest {
    @Test void suspendMiningWithoutMovingTheMarkOrForgettingItsDepth() {
        var d = new Districts();
        var pit = d.paint(DistrictKind.MINE, 3, 2, 15, 14, (x,z) -> true, 0, 0).orElseThrow();
        var homes = d.paint(DistrictKind.RESIDENTIAL, 21, 3, 28, 9, (x,z) -> true, 0, 0).orElseThrow();
        assertTrue(d.peg(pit.id, "12"));
        assertTrue(d.priority(pit.id, NORMAL, FIRST));
        assertFalse(d.priority(pit.id, NORMAL, OFF));
        assertFalse(d.priority(homes.id, NORMAL, OFF));
        assertTrue(d.priority(pit.id, FIRST, OFF));
        Districts copy = new Districts();
        TownDistricts.load(TownDistricts.save(d), copy);
        var saved = copy.get(pit.id).orElseThrow();
        assertTrue(saved.paused());
        assertEquals("12", saved.peg());
        assertEquals(pit.cells.size(), saved.cells.size());
        assertEquals(NORMAL, copy.get(homes.id).orElseThrow().priority());
        assertTrue(copy.priority(pit.id, OFF, NORMAL));
    }

    private static Optional<Point> nextYard(Districts book) {
        return YardPlan.choose(book, List.of(), new Point(0, 0), 6, 48, (x, z) -> Optional.of(new Point(x, z)));
    }

    @Test void aPausedStockpileKeepsItsBoundaryAndBlocksNewYardWorkAfterReload() {
        var zones = new Districts();
        var store = zones.paint(DistrictKind.STOCKPILE, 21, 3, 26, 8, (x, z) -> true, 0, 0).orElseThrow();
        var before = nextYard(zones).orElseThrow();
        assertTrue(zones.priority(store.id, NORMAL, OFF));
        assertTrue(nextYard(zones).isEmpty());
        Districts copy = new Districts();
        TownDistricts.load(TownDistricts.save(zones), copy);
        var saved = copy.get(store.id).orElseThrow();
        assertTrue(saved.paused());
        assertEquals(36, saved.cells.size());
        assertTrue(nextYard(copy).isEmpty());
        assertFalse(copy.priority(store.id, NORMAL, FIRST));
        assertTrue(copy.priority(store.id, OFF, FIRST));
        assertEquals(before, nextYard(copy).orElseThrow());
    }

    @Test void aPendingSaplingSurvivesJoiningWoodlotsAndSavingButNeverDuplicates() {
        var d = new Districts();
        var a = d.paint(DistrictKind.WOODLOT, 0, 1, 3, 4, (x,z) -> true, 0, 0).orElseThrow();
        var b = d.paint(DistrictKind.WOODLOT, 6, 1, 8, 4, (x,z) -> true, 0, 0).orElseThrow();
        var seed = new com.cybersicilian.exile.rules.district.WoodlotPlan.Plant(7, "minecraft:birch_log", true);
        assertTrue(b.renew(seed));
        assertFalse(b.renew(seed));
        var joined = d.paint(DistrictKind.WOODLOT, 1, 1, 7, 4, (x,z) -> true, 0, 0).orElseThrow();
        assertEquals(a.id, joined.id);
        var copy = new Districts();
        TownDistricts.load(TownDistricts.save(d), copy);
        var lot = copy.get(joined.id).orElseThrow();
        assertEquals(java.util.List.of(seed), lot.plantings());
        assertTrue(lot.planted(seed));
        assertFalse(lot.planted(seed));
        assertTrue(lot.plantings().isEmpty());
    }

    @Test void personalOrdersFollowTheWorkerAndOldSavesStayAutomatic() {
        var worker = new Townsperson(new UUID(2, 5), null);
        var old = SettlementData.savePerson(worker);
        assertFalse(old.contains("workPlan"));
        assertEquals(WorkPlan.DEFAULT, SettlementData.loadPerson(old).workPlan);
        worker.workPlan = worker.workPlan.with(WorkPlan.Work.HAUL, FIRST).with(WorkPlan.Work.FELL, OFF);
        var copy = SettlementData.loadPerson(SettlementData.savePerson(worker));
        assertEquals(worker.workPlan, copy.workPlan);
        assertEquals(NORMAL, copy.workPlan.rank(WorkPlan.Work.FARM));
    }
}
