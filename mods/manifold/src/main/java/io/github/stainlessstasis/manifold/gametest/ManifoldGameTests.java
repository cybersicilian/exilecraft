package io.github.stainlessstasis.manifold.gametest;

import io.github.stainlessstasis.manifold.Manifold;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory.LaneManager;
import io.github.stainlessstasis.manifold.factory_component.consumer.Consumer;
import io.github.stainlessstasis.manifold.factory_component.machine.Machine;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.recipe.MachineRecipe;
import io.github.stainlessstasis.manifold.recipe.ManifoldMachineRecipes;
import io.github.stainlessstasis.manifold.util.BeltConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * The engine runs factories nobody is near (docs/simulation-engine.md): a producer feeds a machine through a lane,
 * all of it far outside any loaded chunk, and the machine's output arrives. Built through the network's own
 * linking API, as the block entities would build it. Run with {@code ./gradlew runGameTestServer} through the game
 * slot (AGENTS.md).
 */
@GameTestHolder(Manifold.MODID)
@PrefixGameTestTemplate(false)
public final class ManifoldGameTests {
    private static final ResourceLocation RAW_IRON = ResourceLocation.withDefaultNamespace("raw_iron");
    private static final ResourceLocation BASIC_PROCESSING = Manifold.id("basic_processing");
    private static final int LANE_LENGTH = LaneManager.MAX_LANE_LENGTH; // one lane, 16 blocks
    private static final double LANE_SPEED = 0.5;

    private ManifoldGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void producerFeedsMachineThroughUnloadedLane(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FactoryNetwork network = FactoryNetwork.get(level);
        MachineRecipe recipe = ManifoldMachineRecipes.get(BASIC_PROCESSING);
        if (recipe == null) {
            helper.fail("machine recipe " + BASIC_PROCESSING + " did not load");
            return;
        }

        // Far east of the test, in chunks nothing has loaded, mid-chunk so the lane crosses into the next chunk.
        BlockPos test = helper.absolutePos(BlockPos.ZERO);
        BlockPos origin = new BlockPos(((test.getX() + 1_000_000) & ~15) + 8, test.getY(), test.getZ());
        GlobalPos producerPos = at(level, origin);
        List<GlobalPos> lane = new ArrayList<>();
        for (int i = 1; i <= LANE_LENGTH; i++) lane.add(at(level, origin.east(i)));
        GlobalPos machinePos = at(level, origin.east(LANE_LENGTH + 1));
        GlobalPos sinkPos = at(level, origin.east(LANE_LENGTH + 2));
        List<ChunkPos> chunks = List.of(new ChunkPos(producerPos.pos()), new ChunkPos(sinkPos.pos()));
        for (ChunkPos chunk : chunks) {
            if (level.hasChunk(chunk.x, chunk.z)) {
                helper.fail("test chunk " + chunk + " is already loaded");
                return;
            }
        }

        Producer producer = network.getOrCreateProducer(producerPos,
                () -> new Producer(RAW_IRON, 10, FactoryNetwork.NO_OP_PORT, network.getScheduler()));
        for (int i = 0; i < lane.size(); i++) {
            network.attachBeltBlock(lane.get(i), LANE_SPEED, BeltConstants.MIN_GAP,
                    i > 0 ? lane.get(i - 1) : null, i < lane.size() - 1 ? lane.get(i + 1) : null);
        }
        Machine machine = network.getOrCreateMachine(machinePos,
                () -> new Machine(recipe, network.getScheduler(), List.of(FactoryNetwork.NO_OP_PORT)));
        machine.assignInputFace(Direction.WEST, 0);
        Consumer sink = network.getOrCreateConsumer(sinkPos, () -> new Consumer(64, 0));

        network.linkProducerOutput(producerPos, lane.getFirst(), Direction.EAST);
        network.linkLaneOutput(lane.getLast(), machinePos, Direction.EAST);
        network.linkMachineOutput(machinePos, 0, sinkPos, Direction.EAST);
        if (network.getLaneManager().laneAt(lane.getFirst()) != network.getLaneManager().laneAt(lane.getLast())) {
            helper.fail("the belt blocks did not join into one lane");
            return;
        }

        helper.succeedWhen(() -> {
            for (ChunkPos chunk : chunks) {
                if (level.hasChunk(chunk.x, chunk.z)) helper.fail("the engine loaded chunk " + chunk);
            }
            if (sink.getConsumedCount() < 1) {
                helper.fail("no output yet: produced into lane " + producer.getBufferedCount() + " buffered, machine inputs "
                        + java.util.Arrays.toString(machine.getInputCounts()) + ", sink " + sink.getConsumedCount());
            }
            cleanUp(level, network, producerPos, lane, machinePos, sinkPos);
        });
    }

    private static GlobalPos at(ServerLevel level, BlockPos pos) {
        return GlobalPos.of(level.dimension(), pos);
    }

    private static void cleanUp(ServerLevel level, FactoryNetwork network, GlobalPos producerPos, List<GlobalPos> lane,
                                GlobalPos machinePos, GlobalPos sinkPos) {
        network.removeProducer(producerPos);
        for (GlobalPos belt : lane) network.detachBeltBlock(level, belt, FactoryNetwork.NO_OP_PORT);
        network.removeMachine(machinePos);
        network.removeConsumer(sinkPos);
    }
}
