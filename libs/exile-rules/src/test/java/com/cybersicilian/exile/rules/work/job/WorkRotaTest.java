package com.cybersicilian.exile.rules.work.job;

import com.cybersicilian.exile.rules.work.job.WorkRota.Demand;
import java.util.List;
import org.junit.jupiter.api.Test;

import static com.cybersicilian.exile.rules.work.job.WorkRota.Duty.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkRotaTest {
    @Test void onlyARunningSupplyTaskDefersRecovery() {
        boolean[] carrying = {false};
        WorkRota.SupplyTrip trip = () -> carrying[0];
        WorkRota.SupplyTrip role = () -> WorkRota.SupplyTrip.active(true, trip);
        assertFalse(WorkRota.SupplyTrip.active(true, role));
        assertFalse(WorkRota.SupplyTrip.active(true, null));
        carrying[0] = true;
        assertTrue(WorkRota.SupplyTrip.active(true, role));
        assertFalse(WorkRota.SupplyTrip.active(false, role));
        carrying[0] = false;
        assertFalse(WorkRota.SupplyTrip.active(true, role));
    }

    private final Demand empty = new Demand(0, 0, true);
    private final Demand paid = new Demand(64, 0, true);
    private final Demand billed = new Demand(100, 8, true);

    @Test void aSingleResidentRotatesButDoesNotOpenNewCutsWhileWorkCanFinish() {
        assertEquals(List.of(HAUL, BUILD, MAKE, FELL, DIG), WorkRota.order(empty, empty, true));
        assertEquals(List.of(HAUL, BUILD, MAKE, DIG, FELL), WorkRota.order(empty, empty, false));
        assertEquals(List.of(HAUL, BUILD, MAKE, DIG, FELL), WorkRota.order(empty, billed, true));
        assertEquals(List.of(HAUL, BUILD, MAKE, FELL, DIG), WorkRota.order(billed, empty, false));
    }

    @Test void noOverflowOrIndefiniteExtractionAndARealBillExtendsTheReserve() {
        assertEquals(List.of(HAUL, BUILD, MAKE), WorkRota.order(paid, new Demand(0, 20, false), true));
        assertEquals(List.of(HAUL, BUILD, MAKE, DIG), WorkRota.order(paid, billed, true));
        assertEquals(List.of(HAUL, BUILD, MAKE, FELL), WorkRota.order(billed, paid, false));
    }

    @Test void jobsSwitchesDoNotLeakAcrossTrades() {
        var jobs = new JobBook();
        jobs.close("builder", true);
        jobs.off("dig_pit", true);
        jobs.off("make_building_goods", true);
        assertFalse(BUILD.allowed(jobs));
        assertFalse(DIG.allowed(jobs));
        assertFalse(MAKE.allowed(jobs));
        assertTrue(FELL.allowed(jobs));
        assertTrue(HAUL.allowed(jobs));
        jobs.off("dig_pit", false);
        assertTrue(DIG.allowed(jobs));
        jobs.close("miner", true);
        assertFalse(DIG.allowed(jobs));
    }
}
