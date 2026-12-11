package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.adapter.AdapterData;
import io.github.stainlessstasis.manifold.adapter.Flow;
import io.github.stainlessstasis.manifold.adapter.ForeignLines;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.container.Container;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerItemHandler;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerTank;
import io.github.stainlessstasis.manifold.rules.ClockSettings;
import io.github.stainlessstasis.manifold.rules.ClockStats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Adapters for other mods' machines through the whole network (#1144): a foreign line measured at its edges while it
 * runs replays at that rate once it stops, stops when its input runs dry, survives a save, and 100 adapted lines fit
 * the measured clock's budget. A fluid-fed line does the same through the container's tank, in mB (#1272).
 */
class AdapterTest {
    private static final ResourceLocation RAW_IRON = ResourceLocation.withDefaultNamespace("raw_iron");
    private static final ResourceLocation IRON_INGOT = ResourceLocation.withDefaultNamespace("iron_ingot");
    private static final ResourceLocation WATER = ResourceLocation.withDefaultNamespace("water");
    private static final ResourceLocation CLAY_BALL = ResourceLocation.withDefaultNamespace("clay_ball");
    private static final Predicate<GlobalPos> NOWHERE = pos -> false;

    private static GlobalPos at(int x, int z) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, z));
    }

    private static Container container(FactoryNetwork network, GlobalPos pos) {
        return network.getOrCreateContainer(pos, () -> new Container(27));
    }

    private static void extractAnywhere(ContainerItemHandler handler) {
        for (int slot = 0; slot < handler.getSlots(); slot++) if (!handler.extractItem(slot, 1, false).isEmpty()) return;
        fail("nothing to extract");
    }

    private static void insertAnywhere(ContainerItemHandler handler, ItemStack stack) {
        for (int slot = 0; slot < handler.getSlots(); slot++) if (handler.insertItem(slot, stack.copy(), false).isEmpty()) return;
        fail("no room to insert");
    }

    @Test
    void aLineMeasuredWhileRunningReplaysItsRateAndStopsWhenItsInputRunsDry() {
        FactoryNetwork network = FactoryNetwork.create();
        GlobalPos inPos = at(0, 0), outPos = at(3, 0);
        Container in = container(network, inPos), out = container(network, outPos);
        in.put(RAW_IRON, 200);
        long[] now = {0};
        ForeignLines adapters = network.getAdapters();
        ContainerItemHandler inEdge = new ContainerItemHandler(in, () -> now[0], () -> {}, adapters.flowsAt(inPos, () -> now[0]));
        ContainerItemHandler outEdge = new ContainerItemHandler(out, () -> now[0], () -> {}, adapters.flowsAt(outPos, () -> now[0]));

        // A minute of a foreign smelter: one raw iron out of the engine and one ingot back every 10 ticks.
        for (now[0] = 1; now[0] <= 1_200; now[0]++) {
            if (now[0] % 10 == 0) {
                extractAnywhere(inEdge);
                insertAnywhere(outEdge, new ItemStack(Items.IRON_INGOT));
            }
            network.tickEngine(now[0], NOWHERE, pos -> true);
        }
        assertEquals(80, in.countOf(RAW_IRON));
        assertEquals(120, out.countOf(IRON_INGOT));
        assertEquals(2, adapters.edgeCount());
        assertEquals(1, adapters.lineCount(), "two containers 3 blocks apart serve one line");

        // Its chunk stops ticking block entities: nothing foreign runs, the engine replays the record.
        for (; now[0] <= 1_800; now[0]++) network.tickEngine(now[0], NOWHERE, NOWHERE);
        int halfwayIngots = out.countOf(IRON_INGOT) - 120;
        System.out.printf("[adapters] replayed %d ingots in 600 ticks (measured 0.1 a tick)%n", halfwayIngots);
        assertTrue(halfwayIngots >= 55 && halfwayIngots <= 62, halfwayIngots + " ingots in 600 ticks");
        assertEquals(1, adapters.replayingCount());
        int held = in.countOf(RAW_IRON) + out.countOf(IRON_INGOT);
        assertTrue(held == 199 || held == 200, held + ": one ingot per raw iron (one may be mid-craft)");

        for (; now[0] <= 2_400; now[0]++) network.tickEngine(now[0], NOWHERE, NOWHERE);
        assertEquals(0, in.countOf(RAW_IRON), "input-limited: it ran the input dry");
        assertEquals(200, out.countOf(IRON_INGOT), "and made nothing from nothing");

        // The chunk ticks again: the mod runs the line itself, so the engine stops replaying.
        in.put(RAW_IRON, 64);
        for (; now[0] <= 2_500; now[0]++) network.tickEngine(now[0], NOWHERE, pos -> true);
        assertEquals(64, in.countOf(RAW_IRON));
        assertEquals(0, adapters.replayingCount());
    }

    @Test
    void aFluidFedLineReplaysInMbAndStopsWhenTheWaterRunsOut() {
        FactoryNetwork network = FactoryNetwork.create();
        GlobalPos inPos = at(0, 0), outPos = at(3, 0);
        container(network, inPos);
        Container out = container(network, outPos);
        long[] now = {0};
        ForeignLines adapters = network.getAdapters();
        ContainerTank water = adapters.fluidTank(inPos, () -> now[0]);
        water.set(WATER, ContainerTank.CAPACITY_MB);
        ContainerItemHandler outEdge = new ContainerItemHandler(out, () -> now[0], () -> {}, adapters.flowsAt(outPos, () -> now[0]));

        // A minute of a foreign mixer: 250 mB of water out of the engine's tank and one clay ball back every second.
        for (now[0] = 1; now[0] <= 1_200; now[0]++) {
            if (now[0] % 20 == 0) {
                assertEquals(250, water.drain(250, FluidAction.EXECUTE).getAmount());
                insertAnywhere(outEdge, new ItemStack(Items.CLAY_BALL));
            }
            network.tickEngine(now[0], NOWHERE, pos -> true);
        }
        assertEquals(ContainerTank.CAPACITY_MB - 60 * 250, water.countOf(WATER));
        assertEquals(60, out.countOf(CLAY_BALL));
        assertEquals(1, adapters.lineCount());

        // Unloaded with eight crafts' worth of water: eight clay balls, then nothing from nothing.
        water.set(WATER, 2_000);
        for (; now[0] <= 3_000; now[0]++) network.tickEngine(now[0], NOWHERE, NOWHERE);
        int made = out.countOf(CLAY_BALL) - 60;
        System.out.printf("[adapters] replayed %d clay balls from 2,000 mB of water%n", made);
        assertEquals(1, adapters.replayingCount());
        assertTrue(water.countOf(WATER) < 13, water.countOf(WATER) + " mB left: input-limited, it drew the tank dry");
        assertTrue(made == 7 || made == 8, made + " clay balls from 2,000 mB at 250 mB each");
    }

    @Test
    void theTankHoldsOneFluidAtTheEdgeRate() {
        ContainerTank tank = new ContainerTank(ContainerTank.CAPACITY_MB);
        long[] now = {0};
        tank.bind(() -> now[0], (kind, resource, amount, intoEngine) -> {}, () -> {});
        FluidStack lots = new FluidStack(Fluids.WATER, 10_000);
        assertEquals(ContainerTank.MB_PER_TICK * 20, tank.fill(lots, FluidAction.EXECUTE), "a burst of 20 ticks");
        assertEquals(0, tank.fill(lots, FluidAction.EXECUTE), "then the budget is spent");
        now[0] = 1;
        assertEquals(ContainerTank.MB_PER_TICK, tank.fill(lots, FluidAction.SIMULATE), "a tick refills a tick's worth");
        assertEquals(0, tank.fill(new FluidStack(Fluids.LAVA, 100), FluidAction.EXECUTE), "one fluid at a time");
        assertTrue(tank.drain(new FluidStack(Fluids.LAVA, 100), FluidAction.EXECUTE).isEmpty());
        assertEquals(100, tank.drain(100, FluidAction.EXECUTE).getAmount());
        assertEquals(ContainerTank.MB_PER_TICK * 20 - 100, tank.countOf(WATER));
    }

    @Test
    void recordsAndFeStoresSurviveASaveAndSavesWithoutThemStillLoad() {
        FactoryNetwork network = FactoryNetwork.create();
        GlobalPos inPos = at(0, 0), outPos = at(2, 0), fePos = at(4, 0);
        container(network, inPos);
        container(network, outPos);
        ForeignLines adapters = network.getAdapters();
        adapters.energyBuffer(fePos, 1_234, () -> 0).setStoredFe(1_234);
        adapters.fluidTank(inPos, () -> 0).set(WATER, 1_500);
        for (long tick = 1; tick <= 400; tick++) {
            if (tick % 20 == 0) {
                adapters.record(inPos, Flow.Kind.ITEM, RAW_IRON, 1, false, tick);
                adapters.record(inPos, Flow.Kind.FLUID, WATER, 250, false, tick);
                adapters.record(outPos, Flow.Kind.ITEM, IRON_INGOT, 1, true, tick);
                adapters.record(fePos, Flow.Kind.ENERGY, Flow.FE, 40, false, tick);
            }
            adapters.update(tick, 20, pos -> true);
        }
        adapters.update(401, 20, NOWHERE);
        AdapterData before = adapters.save();

        HolderLookup.Provider registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        CompoundTag tag = network.save(new CompoundTag(), registries);
        FactoryNetwork loaded = FactoryNetwork.FACTORY.deserializer().apply(tag, registries);
        assertEquals(byEdge(before), byEdge(loaded.getAdapters().save()));
        assertEquals(3, loaded.getAdapters().edgeCount());
        assertEquals(1_234, loaded.getAdapters().energyBuffers().get(fePos).storedFe());
        assertEquals(1_500, loaded.getAdapters().fluidTank(inPos, () -> 0).countOf(WATER), "the tank keeps its water");
        assertFalse(byEdge(before).get(inPos).isEmpty(), "the record was frozen, not empty");
        assertTrue(byEdge(before).get(inPos).stream().anyMatch(rate -> rate.kind() == Flow.Kind.FLUID), "the fluid rate is a fluid");

        // Saved before the fluid edge: no rate kinds and no tanks. Rates read as items, or energy for manifold:fe.
        Tag encoded = AdapterData.CODEC.encodeStart(NbtOps.INSTANCE, before).getOrThrow();
        for (Tag edge : ((CompoundTag) encoded).getList("edges", Tag.TAG_COMPOUND)) {
            for (Tag rate : ((CompoundTag) edge).getList("rates", Tag.TAG_COMPOUND)) ((CompoundTag) rate).remove("kind");
        }
        ((CompoundTag) encoded).remove("tanks");
        AdapterData legacy = AdapterData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        assertTrue(legacy.tanks().isEmpty());
        for (AdapterData.Edge edge : legacy.edges()) {
            for (AdapterData.Rate rate : edge.rates()) {
                assertEquals(Flow.FE.equals(rate.resource()) ? Flow.Kind.ENERGY : Flow.Kind.ITEM, rate.kind(), rate.toString());
            }
        }

        tag.getCompound("network").remove("adapters");
        FactoryNetwork old = FactoryNetwork.FACTORY.deserializer().apply(tag, registries);
        assertEquals(0, old.getAdapters().edgeCount());
        assertEquals(2, old.getContainerCount(), "the rest of the network loads as before");
    }

    private static Map<GlobalPos, Set<AdapterData.Rate>> byEdge(AdapterData data) {
        Map<GlobalPos, Set<AdapterData.Rate>> result = new HashMap<>();
        for (AdapterData.Edge edge : data.edges()) result.put(edge.pos(), new HashSet<>(edge.rates()));
        return result;
    }

    @Test
    void aHundredAdaptedLinesStayInsideTheBudget() {
        for (int lines : new int[] {100, 1_000}) {
            FactoryNetwork network = FactoryNetwork.create();
            ForeignLines adapters = network.getAdapters();
            List<Container> outputs = new ArrayList<>();
            List<GlobalPos[]> edges = new ArrayList<>();
            for (int i = 0; i < lines; i++) {
                GlobalPos inPos = at((i % 50) * 16, (i / 50) * 16), outPos = at((i % 50) * 16 + 3, (i / 50) * 16);
                container(network, inPos).put(RAW_IRON, 27 * 64);
                outputs.add(container(network, outPos));
                edges.add(new GlobalPos[] {inPos, outPos});
            }
            long tick = 1;
            for (; tick <= 1_200; tick++) { // a minute measured while the foreign lines run
                if (tick % 10 == 0) {
                    for (GlobalPos[] edge : edges) {
                        adapters.record(edge[0], Flow.Kind.ITEM, RAW_IRON, 1, false, tick);
                        adapters.record(edge[1], Flow.Kind.ITEM, IRON_INGOT, 1, true, tick);
                    }
                }
                network.tickEngine(tick, NOWHERE, pos -> true);
            }
            long unloadedFrom = tick;
            for (; tick < unloadedFrom + 400; tick++) network.tickEngine(tick, NOWHERE, NOWHERE); // warm up
            for (int i = 0; i < ClockStats.WINDOW; i++, tick++) network.tickEngine(tick, NOWHERE, NOWHERE);
            ClockStats.Report r = network.getClock().stats().report();

            int made = outputs.stream().mapToInt(c -> c.countOf(IRON_INGOT)).sum();
            long replayedTicks = tick - unloadedFrom;
            System.out.printf("[adapters] %d adapted lines (%d measured entries): measured clock mean %.4f ms, max %.4f ms"
                            + " per tick; engine mean %.4f ms, max %.4f ms; %d steps, %d deferred, dilation %.3f over"
                            + " %d ticks; %d ingots in %d ticks%n", lines, r.measured(), r.meanMeasuredMs(),
                    r.maxMeasuredMs(), r.meanEngineMs(), r.maxEngineMs(), r.steps(), r.deferred(), r.dilation(),
                    r.ticks(), made, replayedTicks);
            assertEquals(lines, adapters.lineCount());
            assertEquals(lines, adapters.replayingCount());
            assertEquals(lines * 3, r.measured(), "two containers and one adapted line each");
            double expected = lines * 0.1 * replayedTicks;
            // The record reads 119 crossings over 1,182 ticks, and the first and last steps can each shift by up to a step.
            assertTrue(made > expected * 0.9 && made < expected * 1.1, made + " ingots, expected about " + expected);
            if (lines == 100) {
                assertEquals(0.0, r.dilation(), "no measured time dropped");
                assertTrue(r.deferred() * 20 < r.steps(), r.deferred() + " of " + r.steps() + " steps deferred");
                assertTrue(r.meanMeasuredMs() < ClockSettings.DEFAULT.budgetNanos() / 1e6, "mean " + r.meanMeasuredMs() + " ms");
            }
        }
    }

    @Test
    void aKitLineIntoALabReplaysUnloadedAndStopsWhenInputsRunOut() {
        FactoryNetwork network = FactoryNetwork.create();
        GlobalPos inPos = at(0, 0), labPos = at(3, 0), soloLabPos = at(32, 0);
        Container plates = container(network, inPos);
        plates.put(IRON_INGOT, 200);
        network.getOrCreateConsumer(labPos, () -> new io.github.stainlessstasis.manifold.factory_component.consumer.Consumer(4, 20, true));
        network.getOrCreateConsumer(soloLabPos, () -> new io.github.stainlessstasis.manifold.factory_component.consumer.Consumer(4, 20, true));
        int[] fed = {0};
        boolean[] wants = {true};
        ForeignLines adapters = network.getAdapters();
        adapters.setLabResearch(kit -> wants[0] && kit.equals(CLAY_BALL), (kit, n) -> {
            if (kit.equals(CLAY_BALL)) fed[0] += n;
        });

        // A minute loaded: 1 plate out of container and 1 kit into lab every 10 ticks; solo lab takes nothing from the engine.
        for (long tick = 1; tick <= 1_200; tick++) {
            if (tick % 10 == 0) {
                plates.take(IRON_INGOT, 1);
                adapters.record(inPos, Flow.Kind.ITEM, IRON_INGOT, 1, false, tick);
                adapters.record(labPos, Flow.Kind.ITEM, CLAY_BALL, 1, true, tick);
                adapters.record(soloLabPos, Flow.Kind.ITEM, CLAY_BALL, 1, true, tick);
            }
            network.tickEngine(tick, NOWHERE, pos -> true);
        }
        assertEquals(80, plates.countOf(IRON_INGOT));

        // Unloaded: the container->lab line replays at ~0.1/tick; the solo lab line cannot replay (no engine input).
        for (long tick = 1_201; tick <= 1_800; tick++) network.tickEngine(tick, NOWHERE, NOWHERE);
        assertEquals(1, adapters.replayingCount(), "only the line with an engine input replays (no duplication)");
        assertTrue(fed[0] >= 55 && fed[0] <= 62, "replayed " + fed[0] + " kits in 600 ticks");

        // Runs dry when the remaining 80 plates are spent.
        for (long tick = 1_801; tick <= 2_400; tick++) network.tickEngine(tick, NOWHERE, NOWHERE);
        assertEquals(0, plates.countOf(IRON_INGOT), "ran the input plates dry");
        assertEquals(80, fed[0], "one kit per remaining plate and no more");

        // Removing the lab removes its adapter edge.
        network.removeConsumer(labPos);
        assertEquals(2, adapters.edgeCount(), "lab edge removed on block removal");
    }
}
