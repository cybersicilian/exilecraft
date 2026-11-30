package io.github.stainlessstasis.manifold.gametest;

import io.github.stainlessstasis.manifold.Manifold;
import io.github.stainlessstasis.manifold.adapter.ForeignLines;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.container.Container;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerBlockEntity;
import io.github.stainlessstasis.manifold.registry.ManifoldBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
 */
@GameTestHolder(Manifold.MODID)
@PrefixGameTestTemplate(false)
public final class AdapterGameTests {
    private static final ResourceLocation IRON_INGOT = ResourceLocation.withDefaultNamespace("iron_ingot");
    private static final int MEASURE_TICKS = 1_200;
    private static final BlockPos MOTOR = new BlockPos(2, 3, 1), PRESS = new BlockPos(2, 3, 2), DEPOT = new BlockPos(2, 1, 2);
    private static final BlockPos FEED_HOPPER = new BlockPos(3, 1, 2), DRAIN_HOPPER = new BlockPos(2, 0, 2);
    private static final BlockPos INPUT = new BlockPos(3, 2, 2), OUTPUT = new BlockPos(3, 0, 2);

    private AdapterGameTests() {}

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
