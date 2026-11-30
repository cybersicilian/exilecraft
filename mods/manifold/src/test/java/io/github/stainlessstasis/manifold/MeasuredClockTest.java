package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory.LaneManager;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltLane;
import io.github.stainlessstasis.manifold.factory_component.consumer.Consumer;
import io.github.stainlessstasis.manifold.factory_component.machine.Machine;
import io.github.stainlessstasis.manifold.factory_component.merger.Merger;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.recipe.MachineRecipe;
import io.github.stainlessstasis.manifold.recipe.RecipeIngredient;
import io.github.stainlessstasis.manifold.rules.ClockSettings;
import io.github.stainlessstasis.manifold.rules.ClockStats;
import io.github.stainlessstasis.manifold.util.BeltConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The two clocks give the same factory (docs/simulation-engine.md, "Performance"; #1143): a line run live and the
 * same line run measured agree within one step, a lane stepped 20 ticks at once matches 20 single ticks, a line
 * straddling the loaded border conserves its items, and 1,000 measured components fit the per-tick budget.
 */
class MeasuredClockTest {
    private static final ResourceLocation RAW_IRON = ResourceLocation.withDefaultNamespace("raw_iron");
    private static final ResourceLocation IRON_INGOT = ResourceLocation.withDefaultNamespace("iron_ingot");
    private static final int STEP = ClockSettings.DEFAULT.stepTicks();

    private static GlobalPos at(int x, int z) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, z));
    }

    private static MachineRecipe smelt(long durationTicks) {
        return new MachineRecipe(Manifold.id("test_smelt"), Manifold.id("test_machine"),
                List.of(new RecipeIngredient(RAW_IRON, 1)), List.of(new RecipeIngredient(IRON_INGOT, 1)), durationTicks);
    }

    /** producer -> lane -> machine -> consumer along +x from {@code x0}, row {@code z}. */
    record Line(Producer producer, BeltLane lane, Machine machine, Consumer consumer) {}

    private static Line buildLine(FactoryNetwork network, int x0, int z, long interval, int laneLength, double speed,
                                  long craftTicks) {
        GlobalPos producerPos = at(x0, z);
        List<GlobalPos> belts = new ArrayList<>();
        for (int i = 1; i <= laneLength; i++) belts.add(at(x0 + i, z));
        GlobalPos machinePos = at(x0 + laneLength + 1, z);
        GlobalPos sinkPos = at(x0 + laneLength + 2, z);

        Producer producer = network.getOrCreateProducer(producerPos,
                () -> new Producer(RAW_IRON, interval, FactoryNetwork.NO_OP_PORT, network.getScheduler()));
        for (int i = 0; i < belts.size(); i++) {
            network.attachBeltBlock(belts.get(i), speed, BeltConstants.MIN_GAP,
                    i > 0 ? belts.get(i - 1) : null, i < belts.size() - 1 ? belts.get(i + 1) : null);
        }
        Machine machine = network.getOrCreateMachine(machinePos,
                () -> new Machine(smelt(craftTicks), network.getScheduler(), List.of(FactoryNetwork.NO_OP_PORT)));
        machine.assignInputFace(Direction.WEST, 0);
        Consumer sink = network.getOrCreateConsumer(sinkPos, () -> new Consumer(8, 0));

        network.linkProducerOutput(producerPos, belts.getFirst(), Direction.EAST);
        network.linkLaneOutput(belts.getLast(), machinePos, Direction.EAST);
        network.linkMachineOutput(machinePos, 0, sinkPos, Direction.EAST);
        return new Line(producer, network.getLaneManager().laneAt(belts.getFirst()), machine, sink);
    }

    private static int runLine(Predicate<GlobalPos> loaded, int ticks, long interval, long craftTicks) {
        FactoryNetwork network = FactoryNetwork.create();
        Line line = buildLine(network, 0, 0, interval, LaneManager.MAX_LANE_LENGTH, 0.25, craftTicks);
        for (long tick = 1; tick <= ticks; tick++) network.tickEngine(tick, loaded);
        return line.consumer().getConsumedCount();
    }

    @Test
    void aLineRunLiveAndMeasuredAgreesWithinOneStep() {
        int ticks = 4000;
        // Producer-bound (an ore every 10 ticks, a 5-tick smelt) and machine-bound (an ore every 4, a 10-tick smelt).
        for (long[] rates : new long[][] {{10, 5}, {4, 10}, {3, 3}}) {
            long interval = rates[0], craft = rates[1];
            int live = runLine(pos -> true, ticks, interval, craft);
            int measured = runLine(pos -> false, ticks, interval, craft);
            double perTick = 1.0 / Math.max(interval, craft);
            int oneStep = (int) Math.ceil(STEP * perTick);
            System.out.printf("[clock] line interval %d, craft %d over %d ticks: live %d, measured %d (one step = %d)%n",
                    interval, craft, ticks, live, measured, oneStep);
            assertTrue(live > ticks * perTick * 0.9, "the live line runs at its rate: " + live);
            assertTrue(Math.abs(live - measured) <= oneStep,
                    "live " + live + " and measured " + measured + " differ by more than one step (" + oneStep + ")");
        }
    }

    @Test
    void aLaneSteppedTwentyTicksAtOnceMovesTheSameItemsAsTwentySingleTicks() {
        for (double speed : new double[] {0.125, 0.25, 0.5}) {
            BeltLane once = new BeltLane(UUID.randomUUID(), BeltLaneTest.straightLane(8), speed, BeltConstants.MIN_GAP);
            BeltLane ticked = new BeltLane(UUID.randomUUID(), BeltLaneTest.straightLane(8), speed, BeltConstants.MIN_GAP);
            List<Integer> onceAges = new ArrayList<>();
            once.setOutput(counter(onceAges));
            ticked.setOutput(counter(new ArrayList<>()));
            // Items spread along the lane, the front ones about to leave.
            for (double position : new double[] {7.9, 7.2, 6.0, 5.1, 3.3, 2.0, 1.4, 0.6}) {
                once.restoreItem(RAW_IRON, position, -1);
                ticked.restoreItem(RAW_IRON, position, -1);
            }

            once.step(STEP, STEP);
            for (int tick = 1; tick <= STEP; tick++) ticked.step(tick, 1);

            assertEquals(ticked.getTotalDischarged(), once.getTotalDischarged(), "speed " + speed);
            assertEquals(ticked.getItemCount(), once.getItemCount());
            List<BeltLane.ItemSnapshot> a = once.getItemSnapshots(), b = ticked.getItemSnapshots();
            for (int i = 0; i < a.size(); i++) assertEquals(b.get(i).position(), a.get(i).position(), 1e-9);
            // Each item left on its own tick, oldest first.
            for (int i = 1; i < onceAges.size(); i++) assertTrue(onceAges.get(i) < onceAges.get(i - 1));
        }
    }

    @Test
    void aLaneHandsABatchToAMeasuredLaneSpreadAlongIt() {
        BeltLane lane = new BeltLane(UUID.randomUUID(), BeltLaneTest.straightLane(8), 0.25, BeltConstants.MIN_GAP);
        Payload ore = new Payload(RAW_IRON);
        for (int k = 0; k < STEP && lane.canAccept(ore); k++) lane.acceptAged(ore, 0, Port.handOverAge(STEP, k));
        // 20 ticks at 0.25 blocks a tick is 5 blocks of belt: about 5 / MIN_GAP items, not one jammed at the entry.
        assertTrue(lane.getItemCount() >= (int) (4.75 / BeltConstants.MIN_GAP), "batch of " + lane.getItemCount());
    }

    @Test
    void aLineStraddlingTheLoadedBorderConservesItsItems() {
        for (boolean producerSideLoaded : new boolean[] {true, false}) {
            FactoryNetwork network = FactoryNetwork.create();
            // producer (x=0) -> lane x=1..16 -> merger x=17 -> lane x=18..33 -> consumer x=34
            GlobalPos producerPos = at(0, 0), mergerPos = at(17, 0), sinkPos = at(34, 0);
            Producer producer = network.getOrCreateProducer(producerPos,
                    () -> new Producer(RAW_IRON, 2, FactoryNetwork.NO_OP_PORT, network.getScheduler()));
            List<GlobalPos> first = beltRun(network, 1, 16), second = beltRun(network, 18, 16);
            Merger merger = network.getOrCreateMerger(mergerPos, Merger::new);
            merger.assignInputFace(Direction.WEST, 0);
            Consumer sink = network.getOrCreateConsumer(sinkPos, () -> new Consumer(4, 3));
            network.linkProducerOutput(producerPos, first.getFirst(), Direction.EAST);
            network.linkLaneOutput(first.getLast(), mergerPos, Direction.EAST);
            network.linkMergerOutput(mergerPos, second.getFirst(), Direction.EAST);
            network.linkLaneOutput(second.getLast(), sinkPos, Direction.EAST);
            BeltLane a = network.getLaneManager().laneAt(first.getFirst());
            BeltLane b = network.getLaneManager().laneAt(second.getFirst());

            // The border runs through the merger's chunk side: x < 17 is one side, the rest the other.
            Predicate<GlobalPos> loaded = pos -> (pos.pos().getX() < 17) == producerSideLoaded;
            for (long tick = 1; tick <= 3000; tick++) {
                network.tickEngine(tick, loaded);
                int inMerger = merger.getAllBufferedItemIds().stream().mapToInt(List::size).sum();
                assertEquals(a.getTotalAccepted(), a.getItemCount() + a.getTotalDischarged());
                assertEquals(a.getTotalDischarged(), inMerger + b.getTotalAccepted(), "merger conserves, tick " + tick);
                assertEquals(b.getTotalAccepted(), b.getItemCount() + b.getTotalDischarged());
                long inSink = sink.getBufferedCount() + (sink.isProcessing() ? 1 : 0) + sink.getConsumedCount();
                assertEquals(b.getTotalDischarged(), inSink, "consumer conserves, tick " + tick);
            }
            // The consumer (one every 4 ticks) is the bottleneck: about 750 in 3000 ticks, less the fill time.
            System.out.printf("[clock] straddling line, producer side %s: consumed %d in 3000 ticks%n",
                    producerSideLoaded ? "loaded" : "unloaded", sink.getConsumedCount());
            assertTrue(sink.getConsumedCount() > 650, "consumed " + sink.getConsumedCount());
            assertTrue(producer.getBufferedCount() >= 0);
        }
    }

    @Test
    void aThousandMeasuredComponentsStayInsideTheBudget() {
        for (int lines : new int[] {250, 2500}) {
            FactoryNetwork network = FactoryNetwork.create();
            List<Line> built = new ArrayList<>();
            for (int i = 0; i < lines; i++) built.add(buildLine(network, (i % 50) * 16, (i / 50) * 4, 10, 4, 0.25, 8));
            Predicate<GlobalPos> unloaded = pos -> false;
            long tick = 1;
            for (; tick <= 400; tick++) network.tickEngine(tick, unloaded); // warm up, fill the lines
            for (int i = 0; i < ClockStats.WINDOW; i++, tick++) network.tickEngine(tick, unloaded);
            ClockStats.Report r = network.getClock().stats().report();

            int consumed = built.stream().mapToInt(l -> l.consumer().getConsumedCount()).sum();
            System.out.printf("[clock] %d measured components (%d lines): measured clock mean %.4f ms, max %.4f ms per tick;"
                            + " engine mean %.4f ms, max %.4f ms; %d steps, %d deferred, dilation %.3f over %d ticks;"
                            + " %d consumed%n", r.measured(), lines, r.meanMeasuredMs(), r.maxMeasuredMs(),
                    r.meanEngineMs(), r.maxEngineMs(), r.steps(), r.deferred(), r.dilation(), r.ticks(), consumed);
            assertEquals(lines * 4, r.measured());
            assertEquals(0, r.live());
            assertTrue(consumed > lines * 30, "the measured lines produce");
            if (lines == 250) {
                // 1,000 measured components fit the 2 ms share: no time is dropped and (bar a GC pause or JIT on a
                // busy machine putting off a tick's steps) nothing waits.
                assertEquals(0.0, r.dilation());
                assertTrue(r.deferred() * 20 < r.steps(), r.deferred() + " of " + r.steps() + " steps deferred");
                assertTrue(r.meanMeasuredMs() < ClockSettings.DEFAULT.budgetNanos() / 1e6,
                        "mean " + r.meanMeasuredMs() + " ms");
            }
        }
    }

    private static List<GlobalPos> beltRun(FactoryNetwork network, int x0, int length) {
        List<GlobalPos> belts = new ArrayList<>();
        for (int i = 0; i < length; i++) belts.add(at(x0 + i, 0));
        for (int i = 0; i < length; i++) {
            network.attachBeltBlock(belts.get(i), 0.25, BeltConstants.MIN_GAP,
                    i > 0 ? belts.get(i - 1) : null, i < length - 1 ? belts.get(i + 1) : null);
        }
        return belts;
    }

    /** An output that always takes items and records each hand-over's age. */
    private static Port counter(List<Integer> ages) {
        return new Port() {
            @Override public boolean canAccept(Payload payload) { return true; }
            @Override public void accept(Payload payload) { ages.add(0); }
            @Override public void acceptAged(Payload payload, double overflowAmount, int ageTicks) { ages.add(ageTicks); }
        };
    }
}
