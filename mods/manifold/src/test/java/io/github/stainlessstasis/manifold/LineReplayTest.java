package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.rules.LineReplay;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** An adapted line's input-limited replay (#1144), in items, mB (#1272) and FE. */
class LineReplayTest {
    private static final double TOLERANCE = 1e-9;

    /** An engine side with stocks per input and room per output, recording what moved. */
    private static final class FakeEngine implements LineReplay.Engine {
        final double[] stock, room, taken, given;

        FakeEngine(double[] stock, double[] room) {
            this.stock = stock.clone();
            this.room = room.clone();
            this.taken = new double[stock.length];
            this.given = new double[room.length];
        }

        @Override public double available(int input) { return stock[input]; }
        @Override public void take(int input, double amount) {
            assertTrue(amount <= stock[input] + TOLERANCE, "took more than was there");
            stock[input] -= amount;
            taken[input] += amount;
        }
        @Override public double room(int output) { return room[output]; }
        @Override public void give(int output, double amount) {
            assertTrue(amount <= room[output] + TOLERANCE, "gave more than fits");
            room[output] -= amount;
            given[output] += amount;
        }
    }

    /** A press: one ingot a second in, one sheet a second out. */
    private static LineReplay press() {
        return new LineReplay(new double[] {0.05}, new boolean[] {true}, new double[] {0.05}, new boolean[] {true});
    }

    @Test
    void transferPreservesFractionalInputsAndOutputs() {
        FakeEngine uninterrupted = new FakeEngine(new double[] {10}, new double[] {10});
        FakeEngine transferred = new FakeEngine(new double[] {10}, new double[] {10});
        LineReplay original = press(), before = press(), after = press();
        original.step(7, uninterrupted);
        before.step(7, transferred);
        after.restore(before.remainders());
        original.step(13, uninterrupted);
        after.step(13, transferred);
        assertArrayEquals(uninterrupted.stock, transferred.stock, TOLERANCE);
        assertArrayEquals(uninterrupted.given, transferred.given, TOLERANCE);
        assertEquals(1, transferred.given[0], TOLERANCE);
    }

    @Test
    void invalidTransferCannotChangeExistingRemainders() {
        LineReplay line = press();
        line.step(7, new FakeEngine(new double[] {10}, new double[] {10}));
        var before = line.remainders();
        assertThrows(IllegalArgumentException.class, () -> line.restore(
                new LineReplay.Remainders(new double[] {0.1}, new double[] {Double.NaN})));
        assertArrayEquals(before.stock(), line.remainders().stock(), TOLERANCE);
        assertArrayEquals(before.credit(), line.remainders().credit(), TOLERANCE);
    }

    @Test
    void aFullySuppliedLineRunsTheWholeStep() {
        FakeEngine engine = new FakeEngine(new double[] {64}, new double[] {64});
        assertEquals(20, press().step(20, engine), TOLERANCE);
        assertEquals(1, engine.taken[0], TOLERANCE);
        assertEquals(1, engine.given[0], TOLERANCE);
    }

    @Test
    void halfTheInputsGiveHalfTheOutputs() {
        // Two inputs at 1 a tick each; the engine has all of one and half of the other for a 20-tick step.
        LineReplay alloy = new LineReplay(new double[] {1, 1}, new boolean[] {true, true},
                new double[] {2}, new boolean[] {true});
        FakeEngine engine = new FakeEngine(new double[] {20, 10}, new double[] {1_000});
        double ran = alloy.step(20, engine);
        assertEquals(10, ran, TOLERANCE, "ratio 0.5");
        assertEquals(10, engine.taken[0], TOLERANCE, "the plentiful input is taken at the same ratio");
        assertEquals(10, engine.taken[1], TOLERANCE);
        assertEquals(20, engine.given[0], TOLERANCE, "outputs scale to half");
        assertEquals(LineReplay.runTicks(20, new double[] {1, 1}, new double[] {20, 10}, new double[] {2},
                new double[] {1_000}) / 20, 0.5, TOLERANCE);
    }

    @Test
    void itStopsWhenAnInputRunsDry() {
        LineReplay line = press();
        FakeEngine engine = new FakeEngine(new double[] {3}, new double[] {64});
        double sheets = 0;
        for (int step = 0; step < 10; step++) {
            line.step(20, engine);
            sheets = engine.given[0];
        }
        assertEquals(3, sheets, TOLERANCE, "three ingots, three sheets, then nothing");
        assertEquals(0, line.step(20, engine), TOLERANCE);
    }

    @Test
    void aFullOutputBacksTheLineUp() {
        FakeEngine engine = new FakeEngine(new double[] {64}, new double[] {2});
        LineReplay line = press();
        for (int step = 0; step < 10; step++) line.step(20, engine);
        assertEquals(2, engine.given[0], TOLERANCE);
        assertTrue(engine.taken[0] <= 3, "inputs stop with the outputs (" + engine.taken[0] + " taken)");
    }

    @Test
    void fractionsCarrySoAnyStepSizeGivesTheSameTotal() {
        double[] totals = new double[3];
        int[] steps = {1, 20, 100};
        for (int k = 0; k < steps.length; k++) {
            LineReplay line = new LineReplay(new double[] {0.3}, new boolean[] {true},
                    new double[] {0.15}, new boolean[] {true});
            FakeEngine engine = new FakeEngine(new double[] {10_000}, new double[] {10_000});
            for (int tick = 0; tick < 2_000; tick += steps[k]) line.step(steps[k], engine);
            totals[k] = engine.given[0];
            assertEquals(600, engine.taken[0], 1.0, "0.3 a tick for 2,000 ticks, step " + steps[k]);
            assertEquals(Math.floor(engine.taken[0]), engine.taken[0], TOLERANCE, "whole items only");
        }
        assertArrayEquals(new double[] {300, 300, 300}, totals, TOLERANCE);
    }

    @Test
    void energyMovesExactlyAndLimitsLikeAnyInput() {
        // An FE-powered crusher: 40 FE a tick and one ore a second in, one dust a second out.
        LineReplay crusher = new LineReplay(new double[] {40, 0.05}, new boolean[] {false, true},
                new double[] {0.05}, new boolean[] {true});
        FakeEngine engine = new FakeEngine(new double[] {400, 64}, new double[] {64});
        assertEquals(10, crusher.step(20, engine), TOLERANCE, "400 FE is 10 ticks of the line");
        assertEquals(400, engine.taken[0], TOLERANCE);
    }

    @Test
    void aGeneratorBehindTheGridInterfaceSuppliesItsMeasuredFe() {
        LineReplay generator = new LineReplay(new double[0], new boolean[0], new double[] {256}, new boolean[] {false});
        FakeEngine engine = new FakeEngine(new double[0], new double[] {20_000});
        assertEquals(20, generator.step(20, engine), TOLERANCE);
        assertEquals(256 * 20, engine.given[0], TOLERANCE);
    }

    @Test
    void fluidInLimitsItemsOutByTheFluidThere() {
        // A mixer (#1272): 250 mB of water a second in (12.5 mB a tick), one item a second out.
        LineReplay mixer = new LineReplay(new double[] {12.5}, new boolean[] {true}, new double[] {0.05}, new boolean[] {true});
        FakeEngine engine = new FakeEngine(new double[] {125}, new double[] {64});
        assertEquals(10, mixer.step(20, engine), TOLERANCE, "125 mB is half a step");
        assertEquals(125, engine.taken[0], TOLERANCE);
        assertEquals(0, engine.given[0], TOLERANCE, "half an item is carried, not given");

        engine.stock[0] = 1_000;
        for (int step = 0; step < 10; step++) mixer.step(20, engine);
        assertEquals(1_125, engine.taken[0], TOLERANCE, "it drew all the water there was");
        assertEquals(Math.floor(engine.taken[0]), engine.taken[0], TOLERANCE, "in whole mB");
        assertEquals(4, engine.given[0], TOLERANCE, "1,125 mB at 250 mB an item is four and a half: four given");
        assertEquals(0, mixer.step(20, engine), TOLERANCE, "dry: nothing more");
    }

    @Test
    void fluidOutIsLimitedByTheTanksRoomAndNeedsAnInput() {
        // A melter: one cobblestone a second in, 250 mB of lava a second out.
        LineReplay melter = new LineReplay(new double[] {0.05}, new boolean[] {true}, new double[] {12.5}, new boolean[] {true});
        FakeEngine engine = new FakeEngine(new double[] {64}, new double[] {100});
        assertEquals(8, melter.step(20, engine), TOLERANCE, "100 mB of room is 8 ticks");
        assertEquals(100, engine.given[0], TOLERANCE);

        boolean[] fluid = {true};
        assertFalse(LineReplay.adaptable(new double[0], new double[] {12.5}, fluid), "fluid from nothing (a tank emptied by a pump)");
        assertTrue(LineReplay.adaptable(new double[] {0.05}, new double[] {12.5}, fluid), "a melter: items in, fluid out");
        assertTrue(LineReplay.adaptable(new double[] {20}, new double[] {12.5}, fluid), "an FE pump");
        assertTrue(LineReplay.adaptable(new double[] {12.5}, new double[] {0.05}, new boolean[] {true}), "a mixer: fluid in, items out");
    }

    @Test
    void onlyLinesThatGiveTheEngineSomethingFromSomethingReplay() {
        boolean[] items = {true}, fe = {false};
        assertTrue(LineReplay.adaptable(new double[] {0.05}, new double[] {0.05}, items), "a press");
        assertFalse(LineReplay.adaptable(new double[] {0.05}, new double[0], new boolean[0]), "a sink or foreign storage");
        assertFalse(LineReplay.adaptable(new double[0], new double[] {0.4}, items), "items from nothing (a chest via a hopper)");
        assertTrue(LineReplay.adaptable(new double[0], new double[] {256}, fe), "a generator behind the grid interface");
        assertTrue(LineReplay.adaptable(new double[] {40}, new double[] {0.05}, items), "an FE-powered miner");
        assertFalse(LineReplay.adaptable(new double[0], new double[0], new boolean[0]), "nothing seen");
    }
}
