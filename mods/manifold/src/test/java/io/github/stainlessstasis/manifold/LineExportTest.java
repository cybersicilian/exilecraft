package io.github.stainlessstasis.manifold;

import com.google.gson.Gson;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.container.Container;
import io.github.stainlessstasis.manifold.factory_component.generator.Generator;
import io.github.stainlessstasis.manifold.factory_component.machine.Machine;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.recipe.GeneratorFuel;
import io.github.stainlessstasis.manifold.recipe.MachineRecipe;
import io.github.stainlessstasis.manifold.recipe.ManifoldGeneratorFuels;
import io.github.stainlessstasis.manifold.recipe.RecipeIngredient;
import io.github.stainlessstasis.manifold.rules.FactoryLine;
import io.github.stainlessstasis.manifold.util.BeltConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A line exported as data (#2214) replays as Manifold's measured clock runs it: a miner, a belt, a smelter and a chest,
 * with a burner fed leaves by its own belt, run measured to the middle, exported, and replayed by {@link FactoryLine}
 * (the rules crate's replay, ported) to the end gives the chest the same ingots within one step, and the burner
 * burns the same leaves.
 */
class LineExportTest {
    private static final ResourceLocation RAW_IRON = ResourceLocation.withDefaultNamespace("raw_iron");
    private static final ResourceLocation IRON_INGOT = ResourceLocation.withDefaultNamespace("iron_ingot");
    private static final ResourceLocation LEAVES = ResourceLocation.withDefaultNamespace("oak_leaves");
    private static final ResourceLocation BURNER = Manifold.id("test_burner");
    private static final long ORE_EVERY = 10, SMELT = 8, LEAF_EVERY = 50, BURN = 120;

    @BeforeAll
    static void fuels() {
        GeneratorFuel leaves = new GeneratorFuel(Manifold.id("test_leaves"), BURNER, Optional.of(LEAVES), Optional.empty(), BURN);
        new ManifoldGeneratorFuels() {
            { apply(Map.of(leaves.id(), leaves), null, null); }
        };
    }

    private static GlobalPos at(int x, int z) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, z));
    }

    record Built(Container chest, Generator burner, Producer leaves) {}

    private static Built build(FactoryNetwork n) {
        GlobalPos miner = at(0, 0), smelter = at(9, 0), chestPos = at(10, 0);
        List<GlobalPos> belt = new ArrayList<>();
        for (int i = 1; i <= 8; i++) belt.add(at(i, 0));
        n.getOrCreateProducer(miner, () -> new Producer(RAW_IRON, ORE_EVERY, FactoryNetwork.NO_OP_PORT, n.getScheduler()));
        lay(n, belt);
        MachineRecipe smelt = new MachineRecipe(Manifold.id("test_smelt"), Manifold.id("test_smelter"),
                List.of(new RecipeIngredient(RAW_IRON, 1)), List.of(new RecipeIngredient(IRON_INGOT, 1)), SMELT);
        Machine m = n.getOrCreateMachine(smelter, () -> new Machine(smelt, n.getScheduler(), List.of(FactoryNetwork.NO_OP_PORT)));
        m.assignInputFace(Direction.WEST, 0);
        Container chest = n.getOrCreateContainer(chestPos, () -> new Container(9));
        n.linkProducerOutput(miner, belt.getFirst(), Direction.EAST);
        n.linkLaneOutput(belt.getLast(), smelter, Direction.EAST);
        n.linkMachineOutput(smelter, 0, chestPos, Direction.EAST);

        GlobalPos leafPos = at(0, 2), burnerPos = at(5, 2);
        List<GlobalPos> fuelBelt = new ArrayList<>();
        for (int i = 1; i <= 4; i++) fuelBelt.add(at(i, 2));
        Producer leaves = n.getOrCreateProducer(leafPos, () -> new Producer(LEAVES, LEAF_EVERY, FactoryNetwork.NO_OP_PORT, n.getScheduler()));
        lay(n, fuelBelt);
        Generator burner = n.getOrCreateGenerator(burnerPos, () -> new Generator(BURNER, 1000, n.getScheduler()));
        n.linkProducerOutput(leafPos, fuelBelt.getFirst(), Direction.EAST);
        n.linkLaneOutput(fuelBelt.getLast(), burnerPos, Direction.EAST);
        return new Built(chest, burner, leaves);
    }

    private static void lay(FactoryNetwork n, List<GlobalPos> belt) {
        for (int i = 0; i < belt.size(); i++) {
            n.attachBeltBlock(belt.get(i), 0.25, BeltConstants.MIN_GAP,
                    i > 0 ? belt.get(i - 1) : null, i < belt.size() - 1 ? belt.get(i + 1) : null);
        }
    }

    private static void run(FactoryNetwork n, long from, long to) {
        for (long tick = from; tick <= to; tick++) n.tickEngine(tick, pos -> false);
    }

    @Test
    void anExportedLineReplaysAsTheMeasuredClockRunsIt() {
        long half = 2000, end = 4000;
        FactoryNetwork whole = FactoryNetwork.create();
        Built a = build(whole);
        run(whole, 1, end);

        FactoryNetwork handed = FactoryNetwork.create();
        Built b = build(handed);
        run(handed, 1, half);
        List<FactoryLine> lines = handed.exportLines(half);
        assertEquals(2, lines.size(), "the iron line and the leaf line are separate lines");
        for (FactoryLine line : lines) line.advance(end);

        double ingots = lines.stream().mapToDouble(l -> l.stores.stream()
                .filter(s -> s.id.startsWith("container:") && s.good.equals(IRON_INGOT.toString())).mapToDouble(s -> s.amount).sum()).sum();
        int measured = a.chest().countOf(IRON_INGOT);
        int oneStep = (int) Math.ceil(FactoryLine.STEP_TICKS / (double) Math.max(ORE_EVERY, SMELT));
        System.out.printf("[export] ingots: measured %d, replayed %.0f (one step = %d)%n", measured, ingots, oneStep);
        assertTrue(measured > (end / ORE_EVERY) * 0.9, "the measured line runs at the miner's rate: " + measured);
        assertTrue(Math.abs(measured - ingots) <= oneStep, "replay " + ingots + " vs measured " + measured);

        FactoryLine leafLine = lines.stream().filter(l -> l.stages.stream().anyMatch(s -> s.id.startsWith("burn:"))).findFirst().orElseThrow();
        double leavesLeft = leafLine.total(LEAVES.toString());
        double measuredLeft = a.burner().getHeldCount() + a.leaves().getBufferedCount() + fuelOnBelt(whole);
        System.out.printf("[export] leaves waiting: measured %.0f, replayed %.0f%n", measuredLeft, leavesLeft);
        assertTrue(Math.abs(measuredLeft - leavesLeft) <= 2, "leaves " + leavesLeft + " vs " + measuredLeft);
        assertTrue(leafLine.total("energy (J)") >= 0);

        String json = new Gson().toJson(lines.getFirst());
        assertTrue(json.contains("\"per_tick\"") && json.contains("\"capacity\"") && json.contains("\"stages\""), json);
    }

    @Test
    void aSuspendedLineHoldsStillAndTakesItsReplayedStoresBack() {
        FactoryNetwork n = FactoryNetwork.create();
        Built b = build(n);
        run(n, 1, 1000);
        String iron = n.exportLines(1000).stream().filter(l -> l.stages.stream().anyMatch(s -> s.id.startsWith("craft:")))
                .findFirst().orElseThrow().id;
        FactoryLine data = n.suspend(iron, 1000);
        assertNotNull(data);
        assertTrue(n.isSuspended(iron));
        assertNull(n.suspend(iron, 1000), "a suspended line is not handed twice");
        int chest = b.chest().countOf(IRON_INGOT);
        run(n, 1001, 1500);
        assertEquals(chest, b.chest().countOf(IRON_INGOT), "a suspended line neither ticks nor schedules");

        data.advance(1500);
        n.resume(iron, data);
        assertFalse(n.isSuspended(iron));
        FactoryLine back = n.exportLines(1500).stream().filter(l -> l.id.equals(iron)).findFirst().orElseThrow();
        for (ResourceLocation good : List.of(RAW_IRON, IRON_INGOT)) {
            System.out.printf("[export] %s held: replayed %.2f, written back %.2f%n", good, held(data, good), held(back, good));
            assertEquals(held(data, good), held(back, good), 1.0, good + " comes back as the replay left it");
        }
        double replayedChest = data.stores.stream().filter(s -> s.id.startsWith("container:") && s.good.equals(IRON_INGOT.toString()))
                .mapToDouble(s -> s.amount).sum();
        assertEquals(replayedChest, b.chest().countOf(IRON_INGOT), 1e-9);
        run(n, 1501, 2000);
        assertTrue(b.chest().countOf(IRON_INGOT) > replayedChest, "the resumed line runs again");
    }

    /** A good's whole amount in a line: its stores, and what stages have taken of it but not used. */
    private static double held(FactoryLine line, ResourceLocation good) {
        double sum = line.total(good.toString());
        for (FactoryLine.Stage st : line.stages) {
            for (int k = 0; k < st.takes.size() && k < st.stock.size(); k++) {
                if (line.stores.get(st.takes.get(k).store()).good.equals(good.toString())) sum += st.stock.get(k);
            }
        }
        return sum;
    }

    private static double fuelOnBelt(FactoryNetwork n) {
        return n.getLaneManager().getAllLanes().values().stream()
                .flatMap(l -> l.getItemSnapshots().stream()).filter(s -> s.itemId().equals(LEAVES)).count();
    }
}
