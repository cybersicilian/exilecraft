package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile_core.api.ExileServices;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.machine.Machine;
import io.github.stainlessstasis.manifold.pollution.ManifoldPollution;
import io.github.stainlessstasis.manifold.recipe.MachineRecipe;
import io.github.stainlessstasis.manifold.recipe.ManifoldMachineRecipes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** The bodies of {@link ManifoldAirGameTest}; loaded only with Manifold and Exile Core. */
final class ManifoldAirChecks {
    private static final ResourceLocation BASIC_PROCESSING = ResourceLocation.fromNamespaceAndPath("manifold", "basic_processing");

    private ManifoldAirChecks() {}

    /** Mid-chunk, far east of the test, in a chunk nothing has loaded. */
    private static BlockPos farAway(GameTestHelper helper, int offset) {
        BlockPos test = helper.absolutePos(BlockPos.ZERO);
        return new BlockPos(((test.getX() + offset) & ~15) + 8, test.getY(), test.getZ());
    }

    private static void requireUnloaded(GameTestHelper helper, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        if (helper.getLevel().hasChunk(chunk.x, chunk.z)) helper.fail("chunk " + chunk + " is loaded");
    }

    static void emittedPollutionLandsInAnUnloadedChunk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = farAway(helper, 2_000_000);
        requireUnloaded(helper, pos);
        if (ManifoldPollution.sink() == ManifoldPollution.NONE) helper.fail("the bridge installed no pollution sink");

        double before = ExileServices.pollution().airAt(level, pos);
        ManifoldPollution.emit(GlobalPos.of(level.dimension(), pos), 5);
        double after = ExileServices.pollution().airAt(level, pos);
        helper.assertTrue(Math.abs(after - before - 5) < 1e-9, "5 air added, got " + (after - before));
        requireUnloaded(helper, pos);
        helper.succeed();
    }

    static void aMachineFarAwayPollutesItsChunk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FactoryNetwork network = FactoryNetwork.get(level);
        MachineRecipe recipe = ManifoldMachineRecipes.get(BASIC_PROCESSING);
        if (recipe == null) {
            helper.fail("machine recipe " + BASIC_PROCESSING + " did not load");
            return;
        }
        BlockPos pos = farAway(helper, 3_000_000);
        requireUnloaded(helper, pos);
        GlobalPos machinePos = GlobalPos.of(level.dimension(), pos);
        Machine machine = network.getOrCreateMachine(machinePos,
                () -> new Machine(recipe, network.getScheduler(), List.of(FactoryNetwork.NO_OP_PORT)));
        Port input = machine.inputPort(0);
        Payload ore = new Payload(recipe.inputs().getFirst().itemId(), 1);
        for (int i = 0; i < 3 && input.canAccept(ore); i++) input.accept(ore);
        double before = ExileServices.pollution().airAt(level, pos);

        helper.succeedWhen(() -> {
            requireUnloaded(helper, pos);
            double added = ExileServices.pollution().airAt(level, pos) - before;
            // manifold:basic_machine pollutes 0.5 a minute; each 40-tick craft adds 1/60.
            if (added < 2 / 60.0 - 1e-9) helper.fail("air rose by " + added + " after its crafts");
            network.removeMachine(machinePos);
        });
    }
}
