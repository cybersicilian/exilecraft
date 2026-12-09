package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.AlchemyStep;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Create fan on the apothecary's bellows (#2741, #2675): an encased fan turned by a creative motor blows on a cauldron
 * over a campfire, steered by hand to its first effect, beside the Alchemy bench. The hub is ticked once a game tick
 * (set to Hold, so the bench's own tick stays out). The fan pumps one stroke at a time, never closer than
 * {@link ApothecaryHub#PUMP_TICKS} apart, so the effect takes no fewer than the hand's {@code heatPumps} strokes; the
 * board's bellows chip runs while the fan turns and stops with its why-mark when the motor is taken away; and once the
 * effect is in, the fan never pumps on alone toward a later one. Passes at once without Create; only Create's ids are
 * named, so the class loads without it.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ApothecaryFanGameTest {
    private static final BlockPos POT = new BlockPos(3, 2, 2), BENCH = POT.south(), FAN = POT.west(2), MOTOR = FAN.west();
    /** Ticks to let Create settle the network after the motor goes, before the stopped fan is judged. */
    private static final int SETTLE = 5;

    private ApothecaryFanGameTest() {}

    /** What the run has seen, tick by tick. */
    private static final class Watch {
        final List<Long> strokes = new ArrayList<>();
        long stoppedAt = -1, restartedAt = -1, brewedAt = -1, doneAt = -1;
        int effects, strokesAtStop;
        String fault;
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aTurningFanPumpsTheBellowsNoFasterThanTheHand(GameTestHelper h) {
        if (!ModList.get().isLoaded("create")) {
            h.succeed();
            return;
        }
        RememberedBrewsGameTest.Found f = RememberedBrewsGameTest.find();
        h.setBlock(POT.below(), Blocks.CAMPFIRE);
        h.setBlock(POT, AlchemyRegistry.CAULDRON.get());
        h.setBlock(BENCH, AlchemyRegistry.BENCH.get());
        h.setBlock(FAN, create("encased_fan").setValue(BlockStateProperties.FACING, Direction.EAST));
        motor(h);
        ServerPlayer p = MockPlayers.join(h, "exile_apothecary_fan");
        AlchemistCauldronBlockEntity pot = (AlchemistCauldronBlockEntity) h.getBlockEntity(POT);
        h.assertTrue(pot.fillWater(), "the pot takes a bucket of water");
        AlchemyTables.Ingredient ing = AlchemyTables.ingredientFor(new ItemStack(f.item()));
        for (int i = 0; i < f.n(); i++) h.assertTrue(pot.addIngredient(p, ing, 1f) == null, "the herb goes in");
        for (int i = 0; i < 200 && pot.stir(p) == null; i++) { /* stir to the path's end */ }
        h.assertTrue(ApothecaryHub.wantsBellows(pot), "the steered pot sits on its first effect");

        ApothecaryPanel panel = new ApothecaryPanel((AlchemyBenchBlockEntity) h.getBlockEntity(BENCH));
        MachineSettings.set(panel, MachineSettings.RUN, 1);   // held: only this test ticks the hub
        ServerLevel level = h.getLevel();
        BlockPos bench = h.absolutePos(BENCH), at = h.absolutePos(POT);
        CompoundTag data = panel.data();
        int pumps = AlchemyEffects.CFG.heatPumps(), watch = 2 * ApothecaryHub.DECIDE_EVERY + 4 * pumps * ApothecaryHub.PUMP_TICKS;
        Watch w = new Watch();
        h.onEachTick(() -> {
            long t = h.getTick();
            int before = heats(pot);
            ApothecaryHub.tick(level, bench, data);
            if (heats(pot) > before) w.strokes.add(t);
            AlchemyCauldron c = pot.cauldron();
            if (w.brewedAt < 0 && c != null && !c.landings().isEmpty()) {
                w.brewedAt = t;
                w.effects = c.landings().size();
            }
            if (w.fault != null || w.doneAt >= 0) return;
            if (w.stoppedAt < 0 && w.strokes.size() == 1) {   // the fan's first stroke: its chip runs, then the motor goes
                MachinePanel.Chip b = bellows(level, bench, data, at);
                if (b.status() != ProcessJob.Status.RUNNING || !ApothecaryHubGameTest.why(b).isEmpty())
                    w.fault = "a turning fan's bellows chip runs with no why: " + b;
                h.setBlock(MOTOR, Blocks.AIR);
                w.stoppedAt = t;
            } else if (w.stoppedAt >= 0 && w.restartedAt < 0 && t == w.stoppedAt + SETTLE) {
                w.strokesAtStop = w.strokes.size();
            } else if (w.stoppedAt >= 0 && w.restartedAt < 0 && t >= w.stoppedAt + SETTLE + ApothecaryHub.DECIDE_EVERY + 1) {
                MachinePanel.Chip b = bellows(level, bench, data, at);
                if (b.status() != ProcessJob.Status.STOPPED || !ApothecaryHubGameTest.why(b).equals(ApothecaryHub.BELLOWS))
                    w.fault = "a stopped fan's bellows chip stops with its why-mark: " + b;
                else if (w.strokes.size() != w.strokesAtStop || w.brewedAt >= 0)
                    w.fault = "a stopped fan pumped on: strokes at " + w.strokes;
                motor(h);
                w.restartedAt = t;
            } else if (w.brewedAt >= 0 && t >= w.brewedAt + watch) {
                w.doneAt = t;
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(w.fault == null, w.fault);
            h.assertTrue(w.doneAt >= 0, "the fan has not brewed the effect and been watched after: strokes at " + w.strokes);
            AlchemyCauldron c = pot.cauldron();
            List<Long> toBrew = w.strokes.stream().filter(s -> s <= w.brewedAt).toList();
            h.assertTrue(toBrew.size() == pumps, "the effect takes the hand's " + pumps + " strokes, took " + toBrew);
            for (int i = 1; i < w.strokes.size(); i++)
                h.assertTrue(w.strokes.get(i) - w.strokes.get(i - 1) >= ApothecaryHub.PUMP_TICKS, "strokes closer than the hand's: " + w.strokes);
            h.assertTrue(w.brewedAt - toBrew.get(0) + ApothecaryHub.PUMP_TICKS >= (long) pumps * ApothecaryHub.PUMP_TICKS,
                    "the effect came faster than " + pumps + " strokes of the hand: " + toBrew);
            h.assertTrue(w.strokes.size() == toBrew.size() && c.landings().size() == w.effects && c.heatingNode() == null,
                    "after its first effect the fan pumped on alone: strokes " + w.strokes + ", effects " + c.landings().size());
            MockPlayers.leave(p);
        });
    }

    /** A creative motor west of the fan, driving it at its starting speed. */
    private static void motor(GameTestHelper h) {
        h.setBlock(MOTOR, create("creative_motor").setValue(BlockStateProperties.FACING, Direction.EAST));
    }

    private static BlockState create(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", id)).defaultBlockState();
    }

    /** The bellows chip of the pot's row on the board, as it reads while the hub runs. */
    private static MachinePanel.Chip bellows(ServerLevel level, BlockPos bench, CompoundTag data, BlockPos at) {
        List<MachinePanel.Job> rows = HubBoard.jobs(ApothecaryHub.entries(level, bench, data, true), ApothecaryHub.lookups());
        return ApothecaryHubGameTest.row(rows, at).chips().get(3);
    }

    /** Every pump the pot has taken, by hand or by fan: its heat steps. */
    private static int heats(AlchemistCauldronBlockEntity pot) {
        AlchemyCauldron c = pot.cauldron();
        return c == null ? 0 : (int) c.steps().stream().filter(s -> s instanceof AlchemyStep.Heat).count();
    }
}
