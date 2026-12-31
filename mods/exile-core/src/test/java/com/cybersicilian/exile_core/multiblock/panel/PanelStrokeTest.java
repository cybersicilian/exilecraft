package com.cybersicilian.exile_core.multiblock.panel;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class PanelStrokeTest {
    @Test void observersShareTheStoppedStrokeThroughChecksAndReload() {
        for (Kind stop : Kind.values()) {
            if (stop == Kind.WORKING) continue;
            var data = new CompoundTag();
            var reads = new AtomicInteger();
            BatchClock.schedule(data, "press_due", 0, 600);
            data.putInt("stock", 18);
            float expected = BatchClock.progress(data, "press_due", 352, 600);
            assertEquals(352f / 600, expected, .00001);
            assertTrue(BatchClock.sync(data, stop, () -> {
                reads.incrementAndGet();
                return BatchClock.progress(data, "press_due", 352, 600);
            }));
            assertEquals(600, data.getLong("press_due"));
            for (int t = 352; t <= 1552; t++) {
                if (t % 600 == 0) BatchClock.schedule(data, "press_due", t, 600);
                assertFalse(BatchClock.sync(data, stop, () -> fail("sampled a stopped machine")));
                assertEquals(expected, BatchClock.progress(data, "press_due", t, 600));
            }
            var observer = data.copy();
            assertFalse(BatchClock.sync(observer, Kind.BLOCKED, () -> fail("resampled after load")));
            assertEquals(expected, BatchClock.progress(observer, "press_due", 1600, 600));
            assertTrue(BatchClock.sync(data, Kind.WORKING, () -> fail("recovery reads stock")));
            assertEquals(400f / 600, BatchClock.progress(data, "press_due", 1600, 600), .00001);
            assertEquals(1, reads.get());
            assertEquals(1200, BatchClock.started(data));
            assertEquals(1800, data.getLong("press_due"));
            assertEquals(18, data.getInt("stock"));
            assertEquals(expected, BatchClock.progress(observer, "press_due", 1600, 600));
        }
    }

    @Test void legacyAndUnscheduledMachinesHaveNoFabricatedStroke() {
        var data = new CompoundTag();
        assertFalse(BatchClock.sync(data, Kind.IDLE, () -> fail("unknown cadence")));
        assertEquals(0, data.size());
        assertEquals(BatchClock.UNKNOWN, BatchClock.started(data));
        data.putLong("next", 100);
        data.putInt("cycle_ticks", 100);
        assertEquals(.25f, BatchClock.progress(data, "next", 25, 300));
        assertFalse(BatchClock.sync(data, Kind.STARVED, () -> Double.NaN));
        data.putFloat("parked_stroke", Float.NaN);
        assertEquals(.75f, BatchClock.progress(data, "next", 75, 300));
        assertTrue(BatchClock.sync(data, Kind.STARVED, () -> .4f));
        assertEquals(.4f, BatchClock.progress(data, "next", 300, 300));
        assertTrue(BatchClock.sync(data, Kind.WORKING, () -> fail("sampled a recovery")));
        assertEquals(1f, BatchClock.progress(data, "next", 300, 300));
    }

    @Test void successiveChecksCanShareAReadingWithoutSharingAStart() {
        var data = new CompoundTag();
        for (int t = 0; t < 600; t += 20) {
            BatchClock.schedule(data, "due", t, 20);
            assertEquals(t, BatchClock.started(data));
            assertEquals(t + 20, data.getLong("due"));
            assertEquals(0, BatchClock.progress(data, "due", t, 90));
            assertEquals(.65f, BatchClock.progress(data, "due", t + 13, 90));
        }
    }

    @Test void aPaidStrokeUsesTheSameClockWithoutDelayingReadinessOrPayment() {
        var data = new CompoundTag();
        data.putBoolean("hand_process",true);
        assertTrue(Double.isNaN(BatchClock.position(data, 10, .5)));
        long start = 9_400_000_000L;
        data.putInt("stroke_period",40);
        data.putLong("stroke_ready",start+40);
        assertEquals(start,BatchClock.started(data));
        assertEquals(40,BatchClock.period(data,0));
        assertEquals(.2625,BatchClock.position(data,start+10,.5),1e-10);
        assertTrue(BatchClock.sync(data,Kind.IDLE,() -> .3));
        var ready = new MachinePanel.Flow(java.util.List.of(),1,java.util.List.of());
        var parked = BatchClock.display(data,ready);
        assertEquals(.3,parked.progress(),1e-6);
        assertEquals(1f,ready.progress());
        assertEquals(start+40,data.getLong("stroke_ready"));
        assertEquals(.3,BatchClock.position(data.copy(),start+120,0),1e-6);
        assertTrue(BatchClock.sync(data,Kind.WORKING,() -> fail("resampled a running machine")));
        assertEquals(1,BatchClock.position(data,start+120,.5));
        assertSame(ready,BatchClock.display(data,ready));
        data.remove("stroke_ready");
        assertEquals(BatchClock.UNKNOWN,BatchClock.started(data));
        assertEquals(7,BatchClock.period(data,7));
    }

    @Test void stopAcrossAnEntirePollDoesNotMoveTheSawOrWriteItsDeadline() {
        var data = new CompoundTag();
        long start = 9_400_000_000L;
        data.putLong("next", start + 100);
        data.putInt("period", 100);
        data.putInt("charge", 4800);
        var live = new MachinePanel.Flow(java.util.List.of(), .92f, java.util.List.of());
        assertEquals(BatchClock.UNKNOWN, BatchClock.started(data));
        assertTrue(BatchClock.bind(data, true));
        assertEquals(.375, BatchClock.position(data, start + 37, .5), 1e-10);
        assertTrue(BatchClock.sync(data, Kind.IDLE, () -> .375));
        data.putLong("next", start + 200);
        assertFalse(BatchClock.bind(data, true));
        assertFalse(BatchClock.sync(data, Kind.BLOCKED, () -> fail("re-latched on a poll")));
        assertEquals(.375f, BatchClock.display(data.copy(), live).progress());
        assertEquals(.375, BatchClock.position(data.copy(), start + 158, .5));
        assertTrue(BatchClock.sync(data, Kind.WORKING, () -> fail("resampled on release")));
        assertSame(live, BatchClock.display(data, live));
        assertEquals(.585, BatchClock.position(data, start + 158, .5), 1e-10);
        assertEquals(start + 200, data.getLong("next"));
        assertEquals(4800, data.getInt("charge"));
        assertTrue(BatchClock.bind(data, false));
        assertEquals(BatchClock.UNKNOWN, BatchClock.started(data));
        data.remove("period");
        assertFalse(BatchClock.bind(data, true));
    }

    @Test void growthAndDryingDoNotUsePollDeadlines() {
        var auto = com.cybersicilian.exile_core.multiblock.form.ControlPart.Clock.AUTO;
        for (String family : java.util.List.of("lumber_factory","machine_shop","evaporation_tower","field_gantry"))
            assertTrue(BatchClock.interval(auto,"exile_core",family));
        for (String family : java.util.List.of("cloning_vat","latex_works","wind_mill","unknown"))
            assertFalse(BatchClock.interval(auto,"exile_core",family));
        assertFalse(BatchClock.interval(auto,"other","lumber_factory"));
        var form = com.google.gson.JsonParser.parseString(
                "{'control':{'part':'plate','clock':'interval'}}").getAsJsonObject();
        var choice = com.cybersicilian.exile_core.multiblock.form.ControlPart.parse(form).orElseThrow();
        assertTrue(BatchClock.interval(choice.clock(),"other","saw"));
        form.getAsJsonObject("control").addProperty("clock","flow");
        choice = com.cybersicilian.exile_core.multiblock.form.ControlPart.parse(form).orElseThrow();
        assertFalse(BatchClock.interval(choice.clock(),"exile_core","lumber_factory"));
        form.getAsJsonObject("control").addProperty("clock","not_a_clock");
        assertThrows(IllegalArgumentException.class,
                () -> com.cybersicilian.exile_core.multiblock.form.ControlPart.parse(form));
    }
}
