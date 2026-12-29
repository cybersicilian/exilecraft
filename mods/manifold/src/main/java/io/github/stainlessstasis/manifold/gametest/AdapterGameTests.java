package io.github.stainlessstasis.manifold.gametest;

import io.github.stainlessstasis.manifold.Manifold;
import com.mojang.serialization.JsonOps;
import io.github.stainlessstasis.manifold.adapter.AdapterData;
import io.github.stainlessstasis.manifold.adapter.Flow;
import io.github.stainlessstasis.manifold.adapter.ForeignLines;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.container.Container;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerBlockEntity;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerTank;
import io.github.stainlessstasis.manifold.registry.ManifoldBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The reference adapted line (#1144): a Create mechanical press fed from one engine container and emptying into
 * another keeps producing, with Create's code stopped, at the rate it showed while it ran. Create is found by registry
 * id (Manifold never compiles against it); run with {@code -PwithCreate} to put it in the GameTest server, otherwise
 * the test passes as skipped. The template's chunk cannot unload under a running test, so the test tells the adapters
 * that the line's edges stopped ({@link ForeignLines#simulateUnload}) and removes every Create block and hopper, so
 * whatever reaches the output container afterwards is the engine's replay.
 *
 * <pre>
 *  y3   motor(2,3,1) -> press(2,3,2)
 *  y2                                  container A(3,2,2), iron ingots
 *  y1   depot(2,1,2) <- hopper(3,1,2), pulling from A
 *  y0   hopper(2,0,2), pulling from the depot -> container B(3,0,2)
 * </pre>
 *
 * The fluid edge's line (#1272) needs no other mod: a stand-in for a foreign mixer, test code using only the
 * containers' capabilities as another mod would, draws water from one container's tank and puts clay into another.
 */
@GameTestHolder(Manifold.MODID)
@PrefixGameTestTemplate(false)
public final class AdapterGameTests {
    private static final ResourceLocation IRON_INGOT = ResourceLocation.withDefaultNamespace("iron_ingot");
    private static final ResourceLocation WATER = ResourceLocation.withDefaultNamespace("water");
    private static final ResourceLocation CLAY_BALL = ResourceLocation.withDefaultNamespace("clay_ball");
    private static final ResourceLocation DIRT = ResourceLocation.withDefaultNamespace("dirt");
    private static final ResourceLocation MUD = ResourceLocation.withDefaultNamespace("mud");
    private static final int MB_PER_CRAFT = 250, CRAFT_TICKS = 20;
    private static final int MEASURE_TICKS = 1_200;
    private static final BlockPos MOTOR = new BlockPos(2, 3, 1), PRESS = new BlockPos(2, 3, 2), DEPOT = new BlockPos(2, 1, 2);
    private static final BlockPos FEED_HOPPER = new BlockPos(3, 1, 2), DRAIN_HOPPER = new BlockPos(2, 0, 2);
    private static final BlockPos INPUT = new BlockPos(3, 2, 2), OUTPUT = new BlockPos(3, 0, 2);

    private AdapterGameTests() {}

    /** The raw input is gone after the first step. Only the two saved fractions can finish this item. */
    @GameTest(template = "empty_5x6x5", batch = "manifold_adapters")
    public static void partialProductionSurvivesSave(GameTestHelper helper) {
        GlobalPos pos = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(INPUT));
        Container store = new Container(2);
        store.put(DIRT, 1);
        ForeignLines first = new ForeignLines(p -> store, () -> {}, () -> {});
        first.restore(new AdapterData(List.of(new AdapterData.Edge(pos, List.of(
                new AdapterData.Rate(Flow.Kind.ITEM, DIRT, false, 1.0 / 16),
                new AdapterData.Rate(Flow.Kind.ITEM, MUD, true, 1.0 / 16)))), List.of(), List.of()));
        first.lines(4).iterator().next().step(5, 5);
        helper.assertTrue(store.isEmpty(), "the first five ticks should consume one input and finish nothing");
        var json = AdapterData.CODEC.encodeStart(JsonOps.INSTANCE, first.save()).getOrThrow();
        ForeignLines restored = new ForeignLines(p -> store, () -> {}, () -> {});
        restored.restore(AdapterData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        var line = restored.lines(4).iterator().next();
        line.step(16, 11);
        helper.assertTrue(store.countOf(MUD) == 1, "lost partially made item on reload");
        line.step(32, 16);
        helper.assertTrue(store.countOf(MUD) == 1, "reused a spent input");
        helper.succeed();
    }

    // Its own batch, so no other test's edges sit within the line radius while it runs.
    @GameTest(template = "empty_5x6x5", batch = "manifold_adapters", timeoutTicks = 3_000)
    public static void aCreatePressLineKeepsProducingUnloadedAtItsLoadedRate(GameTestHelper helper) {
        BlockState motor = createBlock("creative_motor"), press = createBlock("mechanical_press"),
                depot = createBlock("depot");
        if (motor == null || press == null || depot == null) {
            Manifold.LOGGER.info("Create is not loaded; the adapter GameTest is skipped (run with -PwithCreate)");
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        FactoryNetwork network = FactoryNetwork.get(level);
        helper.setBlock(OUTPUT, engineContainer());
        helper.setBlock(INPUT, engineContainer());
        helper.setBlock(DEPOT, depot);
        helper.setBlock(FEED_HOPPER, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST));
        helper.setBlock(DRAIN_HOPPER, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
        helper.setBlock(PRESS, with(press, "facing", "north"));
        helper.setBlock(MOTOR, with(motor, "facing", "south"));
        List<GlobalPos> edges = List.of(at(level, helper.absolutePos(INPUT)), at(level, helper.absolutePos(OUTPUT)));
        int[] counts = new int[4]; // loaded start, loaded end, replay start, replay end
        Map<ResourceLocation, Integer> loadedItems = new TreeMap<>();

        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> container(helper, INPUT).put(IRON_INGOT, 27 * 64))
                .thenIdle(200) // the press warms up
                .thenExecute(() -> counts[0] = total(container(helper, OUTPUT)))
                .thenIdle(MEASURE_TICKS)
                .thenExecute(() -> {
                    counts[1] = total(container(helper, OUTPUT));
                    loadedItems.putAll(byItem(container(helper, OUTPUT)));
                    if (counts[1] - counts[0] <= 0) helper.fail("the Create line delivered nothing while loaded: " + loadedItems);
                    network.getAdapters().simulateUnload(edges); // the records freeze on this tick's engine pass
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    for (BlockPos foreign : List.of(MOTOR, PRESS, DEPOT, FEED_HOPPER, DRAIN_HOPPER)) {
                        helper.setBlock(foreign, Blocks.AIR.defaultBlockState());
                    }
                    counts[2] = total(container(helper, OUTPUT));
                })
                .thenIdle(MEASURE_TICKS)
                .thenExecute(() -> {
                    counts[3] = total(container(helper, OUTPUT));
                    network.getAdapters().clearSimulatedUnload();
                    double loaded = (counts[1] - counts[0]) / (double) MEASURE_TICKS;
                    double replayed = (counts[3] - counts[2]) / (double) MEASURE_TICKS;
                    Manifold.LOGGER.info("[adapters] Create press line: {} items/tick loaded {}, {} items/tick replayed; output now {}",
                            loaded, loadedItems, replayed, byItem(container(helper, OUTPUT)));
                    if (Math.abs(replayed - loaded) > 0.2 * loaded + 2.0 / MEASURE_TICKS) {
                        helper.fail("replayed " + replayed + " items a tick; the line showed " + loaded + " loaded");
                    }
                    if (!byItem(container(helper, OUTPUT)).keySet().equals(loadedItems.keySet())) {
                        helper.fail("the replay made " + byItem(container(helper, OUTPUT)).keySet() + ", not " + loadedItems.keySet());
                    }
                })
                .thenSucceed();
    }

    /**
     * A fluid-fed line: 250 mB of water out of container A's tank and one clay ball into container B each second,
     * measured loaded; unloaded, the engine replays it from A's water at that rate and stops when the water runs out.
     */
    @GameTest(template = "empty_5x3x5", batch = "manifold_fluid_adapters", timeoutTicks = 3_000)
    public static void aFluidFedLineKeepsProducingUnloadedUntilItsWaterRunsOut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FactoryNetwork network = FactoryNetwork.get(level);
        BlockPos waterAt = new BlockPos(1, 1, 2), clayAt = new BlockPos(3, 1, 2);
        helper.setBlock(waterAt, engineContainer());
        helper.setBlock(clayAt, engineContainer());
        List<GlobalPos> edges = List.of(at(level, helper.absolutePos(waterAt)), at(level, helper.absolutePos(clayAt)));
        int[] ticks = {0};
        int[] clay = new int[4]; // loaded end, replay start, ample-water end, dry end

        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> tank(helper, waterAt).set(WATER, ContainerTank.CAPACITY_MB))
                .thenExecuteFor(MEASURE_TICKS, () -> { // the stand-in mixer, through capabilities only
                    if (++ticks[0] % CRAFT_TICKS != 0) return;
                    IFluidHandler water = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(waterAt), null);
                    IItemHandler out = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(clayAt), null);
                    if (water == null || out == null) helper.fail("the container exposes no fluid or item handler");
                    else if (water.drain(MB_PER_CRAFT, IFluidHandler.FluidAction.EXECUTE).getAmount() != MB_PER_CRAFT) {
                        helper.fail("the tank gave less than " + MB_PER_CRAFT + " mB of water");
                    } else if (!ItemHandlerHelper.insertItem(out, new ItemStack(Items.CLAY_BALL), false).isEmpty()) {
                        helper.fail("the output container refused a clay ball");
                    }
                })
                .thenExecute(() -> {
                    clay[0] = container(helper, clayAt).countOf(CLAY_BALL);
                    if (clay[0] != MEASURE_TICKS / CRAFT_TICKS) helper.fail("the stand-in made " + clay[0] + " clay loaded");
                    network.getAdapters().simulateUnload(edges); // the records freeze on this tick's engine pass
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    clay[1] = container(helper, clayAt).countOf(CLAY_BALL);
                    tank(helper, waterAt).set(WATER, ContainerTank.CAPACITY_MB);
                })
                .thenIdle(600)
                .thenExecute(() -> {
                    clay[2] = container(helper, clayAt).countOf(CLAY_BALL);
                    int replayed = clay[2] - clay[1]; // one a second for 30 seconds
                    if (replayed < 24 || replayed > 36) helper.fail("replayed " + replayed + " clay in 600 ticks; the line made 30");
                    tank(helper, waterAt).set(WATER, 2 * MB_PER_CRAFT);
                })
                .thenIdle(400)
                .thenExecute(() -> {
                    clay[3] = container(helper, clayAt).countOf(CLAY_BALL);
                    int left = tank(helper, waterAt).countOf(WATER);
                    network.getAdapters().clearSimulatedUnload();
                    Manifold.LOGGER.info("[adapters] fluid line: {} clay loaded, {} replayed with water, {} from 500 mB, {} mB left",
                            clay[0], clay[2] - clay[1], clay[3] - clay[2], left);
                    if (clay[3] - clay[2] < 1 || clay[3] - clay[2] > 3) helper.fail((clay[3] - clay[2]) + " clay from 500 mB of water");
                    if (left > MB_PER_CRAFT / CRAFT_TICKS) helper.fail(left + " mB left: the replay was not limited by the water");
                })
                .thenSucceed();
    }

    /**
     * The fluid edge under a real Create mixer (#1279, {@code -PwithCreate}): a pump draws water from container A's tank
     * into a basin, a hopper feeds it dirt from container D, the mixer makes mud (Create's {@code mud_by_mixing}, 250 mB
     * a craft) and the basin spouts it onto a depot that a hopper empties into container B. The water counted out of A
     * loaded must match what the unloaded replay draws, and the replay must stop when A runs dry.
     *
     * <pre>
     *  y5                                   motor(3,5,2), down
     *  y4                                   mixer(3,4,2)
     *  y3   motor(1,3,2), east -> cog(2,3,2), x axis        container D(3,3,1), dirt
     *  y2   container A(1,2,2) -> pump(2,2,2), east -> basin(3,2,2), spout east <- hopper(3,2,1), from D
     *  y1                                                    depot(4,1,2)
     *  y0                                   container B(3,0,2) <- hopper(4,0,2), from the depot
     * </pre>
     */
    @GameTest(template = "empty_5x6x5", batch = "manifold_create_mixer", timeoutTicks = 6_000)
    public static void aCreateMixerLineDrawsTheWaterItCountedUntilTheTankRunsDry(GameTestHelper helper) {
        BlockState motor = createBlock("creative_motor"), cog = createBlock("cogwheel"), pump = createBlock("mechanical_pump"),
                mixer = createBlock("mechanical_mixer"), basin = createBlock("basin"), depot = createBlock("depot");
        if (motor == null || cog == null || pump == null || mixer == null || basin == null || depot == null) {
            Manifold.LOGGER.info("Create is not loaded; the mixer GameTest is skipped (run with -PwithCreate)");
            helper.succeed();
            return;
        }
        BlockPos waterAt = new BlockPos(1, 2, 2), dirtAt = new BlockPos(3, 3, 1), mudAt = new BlockPos(3, 0, 2);
        Map<BlockPos, BlockState> line = Map.of(
                new BlockPos(1, 3, 2), with(motor, "facing", "east"), new BlockPos(2, 3, 2), with(cog, "axis", "x"),
                new BlockPos(2, 2, 2), with(pump, "facing", "east"), new BlockPos(3, 2, 2), with(basin, "facing", "east"),
                new BlockPos(3, 4, 2), mixer, new BlockPos(3, 5, 2), with(motor, "facing", "down"),
                new BlockPos(4, 1, 2), depot,
                new BlockPos(3, 2, 1), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.SOUTH),
                new BlockPos(4, 0, 2), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST));
        ServerLevel level = helper.getLevel();
        FactoryNetwork network = FactoryNetwork.get(level);
        for (BlockPos edge : List.of(waterAt, dirtAt, mudAt)) helper.setBlock(edge, engineContainer());
        line.forEach(helper::setBlock);
        List<GlobalPos> edges = List.of(at(level, helper.absolutePos(waterAt)), at(level, helper.absolutePos(dirtAt)),
                at(level, helper.absolutePos(mudAt)));
        int[] water = new int[4], mud = new int[6]; // loaded start/end, replay start/end; then dry start/end (mud only)

        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    tank(helper, waterAt).set(WATER, ContainerTank.CAPACITY_MB);
                    container(helper, dirtAt).put(DIRT, 27 * 64);
                })
                .thenIdle(600) // the basin's water tank and dirt slot fill, so A and D then give only what the mixer uses
                .thenExecute(() -> {
                    water[0] = tank(helper, waterAt).countOf(WATER);
                    mud[0] = container(helper, mudAt).countOf(MUD);
                })
                .thenIdle(MEASURE_TICKS)
                .thenExecute(() -> {
                    water[1] = tank(helper, waterAt).countOf(WATER);
                    mud[1] = container(helper, mudAt).countOf(MUD);
                    if (water[0] - water[1] <= 0 || mud[1] - mud[0] <= 0) {
                        helper.fail("the mixer line drew " + (water[0] - water[1]) + " mB and made " + (mud[1] - mud[0]) + " mud loaded");
                    }
                    network.getAdapters().simulateUnload(edges); // the records freeze on this tick's engine pass
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    line.keySet().forEach(foreign -> helper.setBlock(foreign, Blocks.AIR.defaultBlockState()));
                    tank(helper, waterAt).set(WATER, ContainerTank.CAPACITY_MB);
                    water[2] = ContainerTank.CAPACITY_MB;
                    mud[2] = container(helper, mudAt).countOf(MUD);
                })
                .thenIdle(MEASURE_TICKS)
                .thenExecute(() -> {
                    water[3] = tank(helper, waterAt).countOf(WATER);
                    mud[3] = container(helper, mudAt).countOf(MUD);
                    int counted = water[0] - water[1], replayed = water[2] - water[3], madeLoaded = mud[1] - mud[0];
                    Manifold.LOGGER.info("[adapters] Create mixer line: {} mB / {} mud loaded, {} mB / {} mud replayed in {} ticks",
                            counted, madeLoaded, replayed, mud[3] - mud[2], MEASURE_TICKS);
                    if (Math.abs(replayed - counted) > 0.2 * counted + MB_PER_CRAFT) {
                        helper.fail("replayed " + replayed + " mB of water; the mixer drew " + counted + " mB loaded");
                    }
                    if (Math.abs(mud[3] - mud[2] - madeLoaded) > 0.2 * madeLoaded + 1) {
                        helper.fail("replayed " + (mud[3] - mud[2]) + " mud; the mixer made " + madeLoaded + " loaded");
                    }
                    tank(helper, waterAt).set(WATER, 2 * MB_PER_CRAFT);
                })
                .thenWaitUntil(() -> helper.assertTrue(tank(helper, waterAt).countOf(WATER) < MB_PER_CRAFT / 10, "A still holds water"))
                .thenExecute(() -> mud[4] = container(helper, mudAt).countOf(MUD))
                .thenIdle(400)
                .thenExecute(() -> {
                    mud[5] = container(helper, mudAt).countOf(MUD);
                    network.getAdapters().clearSimulatedUnload();
                    int fromLast = mud[5] - mud[3];
                    if (fromLast < 1 || fromLast > 3) helper.fail(fromLast + " mud from the last 500 mB of water");
                    if (mud[5] - mud[4] > 1) helper.fail("the replay kept making mud after A ran dry: " + (mud[5] - mud[4]));
                })
                .thenSucceed();
    }

    /**
     * A Create line feeding a lab (#3257, {@code -PwithCreate}): iron ingots from an engine container are pressed into
     * iron sheets and fed into a lab; with the chunk unloaded and all Create blocks removed, the adapted line keeps
     * advancing research at its loaded rate and stops once the container runs out of ingots.
     */
    @GameTest(template = "empty_5x6x5", batch = "manifold_lab_adapters", timeoutTicks = 4_000)
    public static void aCreateKitLineIntoALabKeepsAdvancingResearchUnloadedUntilPlatesRunOut(GameTestHelper helper) {
        BlockState motor = createBlock("creative_motor"), press = createBlock("mechanical_press"),
                depot = createBlock("depot");
        if (motor == null || press == null || depot == null) {
            Manifold.LOGGER.info("Create is not loaded; the lab adapter GameTest is skipped (run with -PwithCreate)");
            helper.succeed();
            return;
        }
        ResourceLocation kit = ResourceLocation.fromNamespaceAndPath("create", "iron_sheet");
        ResourceLocation tech = ResourceLocation.fromNamespaceAndPath("manifold", "test/lab_replay_" + System.nanoTime());
        io.github.stainlessstasis.manifold.research.ManifoldTechnologies.define(tech,
                new io.github.stainlessstasis.manifold.research.Technology(
                        List.of(), List.of(new io.github.stainlessstasis.manifold.research.Technology.Kit(kit, 1)),
                        10_000, 5, List.of(), 0));
        ServerLevel level = helper.getLevel();
        io.github.stainlessstasis.manifold.research.ManifoldResearch research =
                io.github.stainlessstasis.manifold.research.ManifoldResearch.get(level.getServer());
        research.enqueue(level.getServer(), tech);

        FactoryNetwork network = FactoryNetwork.get(level);
        helper.setBlock(OUTPUT, ManifoldBlocks.LAB.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        helper.setBlock(INPUT, engineContainer());
        helper.setBlock(DEPOT, depot);
        helper.setBlock(FEED_HOPPER, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST));
        helper.setBlock(DRAIN_HOPPER, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
        helper.setBlock(PRESS, with(press, "facing", "north"));
        helper.setBlock(MOTOR, with(motor, "facing", "south"));
        List<GlobalPos> edges = List.of(at(level, helper.absolutePos(INPUT)), at(level, helper.absolutePos(OUTPUT)));
        int[] units = new int[6]; // loaded start/end, replay start/end, dry start/end

        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> container(helper, INPUT).put(IRON_INGOT, 27 * 64))
                .thenIdle(200) // press and lab warm up
                .thenExecute(() -> units[0] = research.state().units(tech))
                .thenIdle(MEASURE_TICKS)
                .thenExecute(() -> {
                    units[1] = research.state().units(tech);
                    if (units[1] - units[0] <= 0) helper.fail("the Create kit line advanced no research while loaded");
                    network.getAdapters().simulateUnload(edges); // freeze the measured rates
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    for (BlockPos foreign : List.of(MOTOR, PRESS, DEPOT, FEED_HOPPER, DRAIN_HOPPER)) {
                        helper.setBlock(foreign, Blocks.AIR.defaultBlockState());
                    }
                    units[2] = research.state().units(tech);
                })
                .thenIdle(MEASURE_TICKS)
                .thenExecute(() -> {
                    units[3] = research.state().units(tech);
                    double loaded = (units[1] - units[0]) / (double) MEASURE_TICKS;
                    double replayed = (units[3] - units[2]) / (double) MEASURE_TICKS;
                    Manifold.LOGGER.info("[adapters] Create lab line: {} kits/tick loaded, {} kits/tick replayed", loaded, replayed);
                    if (Math.abs(replayed - loaded) > 0.2 * loaded + 4.0 / MEASURE_TICKS) {
                        helper.fail("replayed " + replayed + " kits/tick; the line showed " + loaded + " loaded");
                    }
                    // Leave 2 ingots in the input container and verify research stops once they run out.
                    container(helper, INPUT).clear();
                    container(helper, INPUT).put(IRON_INGOT, 2);
                })
                .thenWaitUntil(() -> helper.assertTrue(container(helper, INPUT).countOf(IRON_INGOT) == 0, "input container still holds ingots"))
                .thenExecute(() -> units[4] = research.state().units(tech))
                .thenIdle(400)
                .thenExecute(() -> {
                    units[5] = research.state().units(tech);
                    network.getAdapters().clearSimulatedUnload();
                    research.dequeue(level.getServer(), tech);
                    if (units[5] - units[4] > 1) {
                        helper.fail("research kept advancing after input ingots ran out: +" + (units[5] - units[4]));
                    }
                })
                .thenSucceed();
    }

    private static ContainerTank tank(GameTestHelper helper, BlockPos relative) {
        ContainerTank tank = ((ContainerBlockEntity) helper.getBlockEntity(relative)).getFluidHandler();
        if (tank == null) throw new IllegalStateException("the container at " + relative + " has not loaded its tank");
        return tank;
    }

    private static BlockState engineContainer() {
        return ManifoldBlocks.CONTAINER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
    }

    private static BlockState createBlock(String path) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create", path))
                .map(Block::defaultBlockState).orElse(null);
    }

    /** Sets a property by name, so no Create class is needed. */
    private static BlockState with(BlockState state, String name, String value) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        if (property == null) throw new IllegalStateException(state + " has no property " + name);
        return withValue(state, property, value);
    }

    private static <T extends Comparable<T>> BlockState withValue(BlockState state, Property<T> property, String value) {
        return state.setValue(property, property.getValue(value).orElseThrow());
    }

    private static Container container(GameTestHelper helper, BlockPos relative) {
        return ((ContainerBlockEntity) helper.getBlockEntity(relative)).getFactoryComponent();
    }

    private static int total(Container container) {
        int total = 0;
        for (Payload slot : container.snapshotSlots()) if (slot != null) total += slot.count();
        return total;
    }

    private static Map<ResourceLocation, Integer> byItem(Container container) {
        Map<ResourceLocation, Integer> items = new TreeMap<>();
        for (Payload slot : container.snapshotSlots()) if (slot != null) items.merge(slot.itemId(), slot.count(), Integer::sum);
        return items;
    }

    private static GlobalPos at(ServerLevel level, BlockPos pos) {
        return GlobalPos.of(level.dimension(), pos);
    }
}
