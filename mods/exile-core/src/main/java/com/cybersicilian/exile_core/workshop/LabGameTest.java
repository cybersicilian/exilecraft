package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile.rules.units.Electrolysis;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Chemist's lab (#1120, docs/progression/chemistry-early.md): a bench, one appliance and a lit campfire make one
 * batch of a recipe that needs that appliance, which the appliance holds when done (#1156). Products are ChemLib's, so without ChemLib (a plain
 * {@code runGameTestServer}) only rows whose items exist load; run with {@code -PwithChemLib} to work every appliance.
 * The fire test needs no ChemLib: a hearth recipe is refused until the campfire touching the lab is lit. The
 * electrolysis cell (#2294) is fed FE each tick as a wire would; unwired it is refused, and it never takes FE from the
 * null side.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LabGameTest {
    private static final BlockPos TABLE = new BlockPos(1, 1, 1), APPLIANCE = new BlockPos(0, 1, 1), FIRE = new BlockPos(2, 1, 1);

    private LabGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void tubMakesABatch(GameTestHelper helper) { batch(helper, Workshops.LEACHING_TUB.get().defaultBlockState(), "tub"); }

    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void hearthMakesABatch(GameTestHelper helper) { batch(helper, Workshops.ROASTING_HEARTH.get().defaultBlockState(), "hearth"); }

    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void retortMakesABatch(GameTestHelper helper) { batch(helper, Workshops.RETORT.get().defaultBlockState(), "retort"); }

    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void cupelMakesABatch(GameTestHelper helper) { batch(helper, Workshops.CUPEL_HEARTH.get().defaultBlockState(), "cupel"); }

    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void cellMakesABatch(GameTestHelper helper) {
        helper.onEachTick(() -> wire(helper));
        batch(helper, Workshops.ELECTROLYSIS_CELL.get().defaultBlockState(), "electrolysis", () -> wire(helper));
    }

    @GameTest(template = "empty")
    public static void cellNeedsTheWire(GameTestHelper helper) {
        helper.setBlock(TABLE, Workshops.CHEMISTS_BENCH.get().defaultBlockState());
        helper.setBlock(APPLIANCE, Workshops.ELECTROLYSIS_CELL.get().defaultBlockState());
        WorkshopTableBlockEntity lab = table(helper);
        List<String> needs = List.of("electrolysis", WorkshopScanner.POWER);
        helper.assertTrue(Workshop.check(lab.scan(), needs, 3, 3) == Workshop.Verdict.MISSING_APPLIANCE, "an unwired cell has no power");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(APPLIANCE), null) == null,
                "the cell takes no FE from the null side");
        wire(helper);
        helper.assertTrue(Workshop.check(lab.scan(), needs, 3, 3) == Workshop.Verdict.OK, "a wired cell is the lab's power");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(TABLE), Direction.UP) == null,
                "the bench takes no FE");
        helper.succeed();
    }

    /** What a wire gives the cell in a tick: enough to keep its buffer full. */
    private static void wire(GameTestHelper helper) {
        IEnergyStorage e = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(APPLIANCE), Direction.UP);
        if (e != null) e.receiveEnergy(Electrolysis.BUFFER_FE, false);
    }

    @GameTest(template = "empty")
    public static void heatNeedsALitFire(GameTestHelper helper) {
        helper.setBlock(TABLE, Workshops.CHEMISTS_BENCH.get().defaultBlockState());
        helper.setBlock(APPLIANCE, Workshops.ROASTING_HEARTH.get().defaultBlockState());
        helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        WorkshopTableBlockEntity lab = table(helper);
        List<String> needs = List.of("hearth", WorkshopScanner.HEAT);
        helper.assertTrue(Workshop.check(lab.scan(), needs, 3, 3) == Workshop.Verdict.MISSING_APPLIANCE, "an unlit campfire gives no heat");
        helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
        helper.assertTrue(Workshop.check(lab.scan(), needs, 3, 3) == Workshop.Verdict.OK, "a lit campfire touching the lab is its heat");
        helper.succeed();
    }

    /** Builds the lab, hands a mock chemist the first runnable recipe's ingredients, and waits for its result. */
    private static void batch(GameTestHelper helper, BlockState appliance, String kind) {
        batch(helper, appliance, kind, () -> {});
    }

    /** {@code built} runs once the lab stands, before the batch is planned (the cell's first FE). */
    private static void batch(GameTestHelper helper, BlockState appliance, String kind, Runnable built) {
        Optional<WorkshopRecipes.Recipe> pick = WorkshopRecipes.WORKSHOPS.all("lab").stream()
                .filter(r -> r.needs().contains(kind))
                .filter(r -> r.ingredients().stream().noneMatch(i -> i.icon().get().isEmpty()))
                .findFirst();
        if (pick.isEmpty()) {   // its products' mod is not loaded in this run: nothing of this appliance to test
            ExileCore.LOGGER.info("LabGameTest: no runnable {} recipe without its mods; run with -PwithChemLib", kind);
            helper.succeed();
            return;
        }
        WorkshopRecipes.Recipe r = pick.get();
        helper.setBlock(TABLE, Workshops.CHEMISTS_BENCH.get().defaultBlockState());
        helper.setBlock(APPLIANCE, appliance);
        helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
        built.run();
        ServerPlayer chemist = MockPlayers.join(helper, "lab_" + kind);
        for (WorkshopRecipes.Ingredient i : r.ingredients()) chemist.getInventory().add(i.icon().get());
        WorkshopTableBlockEntity lab = table(helper);
        lab.choose(r.id());
        lab.make(chemist);
        ItemStack out = r.result();
        helper.succeedWhen(() -> {
            if (!(helper.getBlockEntity(APPLIANCE) instanceof ApplianceBlockEntity a)) throw new IllegalStateException("no appliance entity");
            helper.assertTrue(a.shownDone().stream().anyMatch(s -> s.is(out.getItem())), "the " + kind + " holds " + out);
            MockPlayers.leave(chemist);
        });
    }

    private static WorkshopTableBlockEntity table(GameTestHelper helper) {
        if (helper.getBlockEntity(TABLE) instanceof WorkshopTableBlockEntity be) return be;
        throw new IllegalStateException("the Chemist's bench has no table entity");
    }
}
