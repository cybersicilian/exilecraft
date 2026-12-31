package io.github.stainlessstasis.manifold.gametest;

import io.github.stainlessstasis.manifold.Manifold;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.consumer.Consumer;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerBlockEntity;
import io.github.stainlessstasis.manifold.factory_component.machine.MachineBlockEntity;
import io.github.stainlessstasis.manifold.factory_power.network.PowerGrid;
import io.github.stainlessstasis.manifold.registry.ManifoldBlocks;
import io.github.stainlessstasis.manifold.util.BeltConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/**
 * The engine's edges with the rest of the pack: FE into the grid interface powers a machine, and items put into a
 * container through its item handler ride a lane to a consumer. Real blocks, found through NeoForge capabilities as
 * another mod would find them. Block entities load on the tick after placement, so each test idles a tick first.
 */
@GameTestHolder(Manifold.MODID)
@PrefixGameTestTemplate(false)
public final class EdgeGameTests {
    private EdgeGameTests() {}

    @GameTest(template = "empty_5x3x5", timeoutTicks = 40)
    public static void extractingFromAFullProducerWakesItOnce(GameTestHelper helper) {
        var clock = new io.github.stainlessstasis.manifold.util.Scheduler();
        var producer = new io.github.stainlessstasis.manifold.factory_component.producer.Producer(
                io.github.stainlessstasis.manifold.util.ItemUtils.idOf(Items.RAW_IRON), 10, FactoryNetwork.NO_OP_PORT, clock);
        var port = io.github.stainlessstasis.manifold.factory_component.PortItemHandlers.producer(() -> producer);
        int cap = producer.getBufferCapacity();
        producer.restoreBuffered(cap);
        clock.tick(10);
        if (port.extractItem(0, 2, true).getCount() != 2 || producer.getBufferedCount() != cap
                || !clock.isEmpty()) helper.fail("a quote mutated the full output");
        port.extractItem(0, 1, false);
        port.extractItem(0, 1, false);
        if (clock.pendingCount() != 1) helper.fail("expected a single restart");
        clock.tick(19);
        if (producer.getBufferedCount() != cap - 2) helper.fail("early output");
        producer.setPowered(false);
        clock.tick(30);
        if (producer.getBufferedCount() != cap - 2) helper.fail("output without power");
        producer.setPowered(true);
        clock.tick(31);
        if (producer.getBufferedCount() != cap - 1) helper.fail("lost remaining cycle");
        clock.tick(41);
        if (producer.getBufferedCount() != cap) helper.fail("wrong refill");
        helper.succeed();
    }

    @GameTest(template = "empty_5x3x5", timeoutTicks = 200)
    public static void feIntoTheGridInterfacePowersAMachine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos edgeAt = new BlockPos(1, 1, 1), machineAt = new BlockPos(3, 1, 1);
        helper.setBlock(edgeAt, ManifoldBlocks.GRID_INTERFACE.get());
        helper.setBlock(machineAt, ManifoldBlocks.MACHINE.get());
        GlobalPos edge = at(level, helper.absolutePos(edgeAt)), machine = at(level, helper.absolutePos(machineAt));
        PowerGrid grid = FactoryNetwork.get(level).getPowerGrid();
        double[] storedAtInsert = new double[1];

        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    if (grid.getDemand(machine) != 40_000) helper.fail("the machine reserves " + grid.getDemand(machine) + " W, not its kind's 40 kW");
                    if (!grid.addEdge(edge, machine)) helper.fail("could not link the grid interface to the machine");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    if (grid.isPowered(machine)) helper.fail("the machine is powered with no FE in the grid interface");
                    IEnergyStorage fe = level.getCapability(Capabilities.EnergyStorage.BLOCK, edge.pos(), null);
                    if (fe == null) helper.fail("the grid interface exposes no FE capability");
                    else if (fe.receiveEnergy(1_000, false) != 1_000) helper.fail("the grid interface took less than 1,000 FE");
                    else storedAtInsert[0] = fe.getEnergyStored();
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    IEnergyStorage fe = level.getCapability(Capabilities.EnergyStorage.BLOCK, edge.pos(), null);
                    MachineBlockEntity machineBE = (MachineBlockEntity) helper.getBlockEntity(machineAt);
                    if (!grid.isPowered(machine) || !machineBE.getFactoryComponent().isPowered()) {
                        helper.fail("FE in the grid interface did not power the machine");
                    }
                    int drawn = (int) storedAtInsert[0] - (fe == null ? 0 : fe.getEnergyStored());
                    if (drawn < 5 * 20 || drawn > 8 * 20) {
                        helper.fail("drew " + drawn + " FE in about 5 ticks; 40 kW is 20 FE a tick");
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = "empty_5x3x5", timeoutTicks = 200)
    public static void itemsInsertedIntoAContainerRideALaneToAConsumer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FactoryNetwork network = FactoryNetwork.get(level);
        BlockPos containerAt = new BlockPos(1, 1, 2);
        helper.setBlock(containerAt, ManifoldBlocks.CONTAINER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        BlockPos container = helper.absolutePos(containerAt);
        // The lane and consumer are engine components only (no blocks), east of the container.
        List<GlobalPos> lane = List.of(at(level, container.east(1)), at(level, container.east(2)), at(level, container.east(3)));
        GlobalPos sinkPos = at(level, container.east(4));
        Consumer sink = network.getOrCreateConsumer(sinkPos, () -> new Consumer(64, 0));
        for (int i = 0; i < lane.size(); i++) {
            network.attachBeltBlock(lane.get(i), 0.5, BeltConstants.MIN_GAP,
                    i > 0 ? lane.get(i - 1) : null, i < lane.size() - 1 ? lane.get(i + 1) : null);
        }
        network.linkLaneOutput(lane.getLast(), sinkPos, Direction.EAST);

        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ((ContainerBlockEntity) helper.getBlockEntity(containerAt)).relink(network);
                    IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, container, Direction.UP);
                    if (items == null) {
                        helper.fail("the container exposes no item handler");
                        return;
                    }
                    ItemStack left = items.insertItem(0, new ItemStack(Items.RAW_IRON, 64), false);
                    if (left.getCount() != 44) helper.fail("took " + (64 - left.getCount()) + " of 64 at once; the burst is 20");
                })
                .thenWaitUntil(() -> {
                    if (sink.getConsumedCount() < 20) helper.fail("the consumer has " + sink.getConsumedCount() + " of 20");
                })
                .thenExecute(() -> {
                    for (GlobalPos belt : lane) network.detachBeltBlock(level, belt, FactoryNetwork.NO_OP_PORT);
                    network.removeConsumer(sinkPos);
                })
                .thenSucceed();
    }

    private static GlobalPos at(ServerLevel level, BlockPos pos) {
        return GlobalPos.of(level.dimension(), pos);
    }
}
