package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeBlocks;
import com.cybersicilian.exile_core.pottery.KilnGameTest;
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
 * null side. A speed upgrade touching the bench runs a batch faster (#2406). The lab is the first process hub (#2669):
 * two batches at once are two rows on the Jobs band, each carried over, then worked in its full time.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LabGameTest {
    private static final BlockPos TABLE = new BlockPos(1, 1, 1), APPLIANCE = new BlockPos(0, 1, 1), FIRE = new BlockPos(2, 1, 1);

    private LabGameTest() {}

    @GameTest(template = "empty")
    public static void chemistryBeyondASixCellGrid(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("chemlib")) {
            ExileCore.LOGGER.info("SKIP chemistryBeyondASixCellGrid requires ChemLib");
            helper.succeed();
            return;
        }
        LabAccessChecks.verify(helper);
        helper.succeed();
    }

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

    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void moltenMagnesiumChlorideSplits(GameTestHelper helper) {
        Optional<WorkshopRecipes.Recipe> pick = WorkshopRecipes.WORKSHOPS.all("lab").stream()
                .filter(r -> r.id().toString().equals("exile_core:lab/electrolyse_molten_magnesium_chloride"))
                .findFirst();
        if (!net.neoforged.fml.ModList.get().isLoaded("chemlib")) {
            ExileCore.LOGGER.info("LabGameTest: magnesium split requires -PwithChemLib");
            helper.succeed();
            return;
        }
        helper.assertTrue(pick.isPresent(), "magnesium chloride split must load with ChemLib");
        WorkshopRecipes.Recipe r = pick.orElseThrow();
        helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(r.output()).toString().equals("chemlib:magnesium")
                && r.byproducts().size() == 1
                && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(r.byproducts().get(0).item()).toString().equals("chemlib:chlorine_bucket"),
                "split yields magnesium and chlorine");
        helper.assertTrue(r.needs().containsAll(List.of("electrolysis", "heat", "power")), "split requires cell, heat and power");
        helper.setBlock(TABLE, Workshops.CHEMISTS_BENCH.get().defaultBlockState());
        helper.setBlock(APPLIANCE, Workshops.ELECTROLYSIS_CELL.get().defaultBlockState());
        helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
        helper.onEachTick(() -> wire(helper));
        wire(helper);
        ServerPlayer chemist = MockPlayers.join(helper, "magnesium_split");
        for (WorkshopRecipes.Ingredient i : r.ingredients()) chemist.getInventory().add(i.icon().get());
        WorkshopTableBlockEntity lab = table(helper);
        lab.choose(r.id());
        lab.make(chemist);
        helper.succeedWhen(() -> {
            ApplianceBlockEntity cell = appliance(helper, APPLIANCE);
            var products = cell.shownDone();
            helper.assertTrue(products.stream().anyMatch(s -> s.is(r.output())), "cell holds magnesium");
            helper.assertTrue(r.byproducts().size() == 1 && products.stream().anyMatch(s -> s.is(r.byproducts().get(0).item())),
                    "cell holds chlorine");
            MockPlayers.leave(chemist);
        });
    }

    @GameTest(template = "empty")
    public static void cellNeedsTheWire(GameTestHelper helper) {
        helper.setBlock(TABLE, Workshops.CHEMISTS_BENCH.get().defaultBlockState());
        helper.setBlock(APPLIANCE, Workshops.ELECTROLYSIS_CELL.get().defaultBlockState());
        WorkshopTableBlockEntity lab = table(helper);
        List<String> needs = List.of("electrolysis", WorkshopScanner.POWER);
        helper.assertTrue(Workshop.check(lab.scan(), needs) == Workshop.Verdict.MISSING_APPLIANCE, "an unwired cell has no power");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(APPLIANCE), null) == null,
                "the cell takes no FE from the null side");
        wire(helper);
        helper.assertTrue(Workshop.check(lab.scan(), needs) == Workshop.Verdict.OK, "a wired cell is the lab's power");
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
        helper.assertTrue(Workshop.check(lab.scan(), needs) == Workshop.Verdict.MISSING_APPLIANCE, "an unlit campfire gives no heat");
        helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
        helper.assertTrue(Workshop.check(lab.scan(), needs) == Workshop.Verdict.OK, "a lit campfire touching the lab is its heat");
        helper.succeed();
    }

    /**
     * Machine upgrades (#2406): the same tub batch started again with a speed upgrade touching the bench (the bench is
     * the footprint: the room grows) takes fewer ticks: the brass speed upgrade, Act 1 like the table (#2404). It lights
     * while it counts.
     */
    @GameTest(template = "empty")
    public static void aSpeedUpgradeRunsTheBatchFaster(GameTestHelper helper) {
        Optional<WorkshopRecipes.Recipe> pick = runnable("tub");
        if (pick.isEmpty()) {
            ExileCore.LOGGER.info("LabGameTest: no runnable tub recipe without its mods; run with -PwithChemLib");
            helper.succeed();
            return;
        }
        WorkshopRecipes.Recipe r = pick.get();
        BlockState tub = Workshops.LEACHING_TUB.get().defaultBlockState();
        helper.setBlock(TABLE, Workshops.CHEMISTS_BENCH.get().defaultBlockState());
        helper.setBlock(APPLIANCE, tub);
        helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer chemist = MockPlayers.join(helper, "lab_upgrade");
        try {
            WorkshopTableBlockEntity lab = table(helper);
            lab.choose(r.id());
            int bare = startedTicks(helper, lab, chemist, r);
            helper.setBlock(APPLIANCE, Blocks.AIR);   // a fresh, idle tub for the second batch
            helper.setBlock(APPLIANCE, tub);
            helper.setBlock(TABLE.above(), KilnGameTest.upgrade("brass_speed_upgrade"));
            int faster = startedTicks(helper, lab, chemist, r);
            helper.assertTrue(lab.upgrades().count() == 1 && faster < bare,
                    "a brass speed upgrade on the bench left the batch at " + faster + " ticks of " + bare + " (" + lab.upgrades().count() + " read)");
            helper.assertTrue(helper.getBlockState(TABLE.above()).getValue(UpgradeBlocks.ADDON_USED), "the brass speed upgrade counts but didn't light");
            helper.succeed();
        } finally {
            MockPlayers.leave(chemist);
        }
    }

    /**
     * The hub (#2669, docs/process-command-centers.md): two tub batches started at once are two jobs on the Jobs band.
     * Each is carried over first, then worked; neither ends sooner than its carry and its full work time, and both end.
     */
    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void twoJobsShowAsRowsAndRunInFullTime(GameTestHelper helper) {
        Optional<WorkshopRecipes.Recipe> pick = runnable("tub");
        if (pick.isEmpty()) {
            ExileCore.LOGGER.info("LabGameTest: no runnable tub recipe without its mods; run with -PwithChemLib");
            helper.succeed();
            return;
        }
        WorkshopRecipes.Recipe r = pick.get();
        BlockPos second = TABLE.north();   // a second tub touching the bench
        helper.setBlock(TABLE, Workshops.CHEMISTS_BENCH.get().defaultBlockState());
        helper.setBlock(APPLIANCE, Workshops.LEACHING_TUB.get().defaultBlockState());
        helper.setBlock(second, Workshops.LEACHING_TUB.get().defaultBlockState());
        helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer chemist = MockPlayers.join(helper, "lab_jobs");
        WorkshopTableBlockEntity lab = table(helper);
        lab.choose(r.id());
        for (int n = 0; n < 2; n++) {
            for (WorkshopRecipes.Ingredient i : r.ingredients()) chemist.getInventory().add(i.icon().get());
            lab.make(chemist);
        }
        ApplianceBlockEntity a = appliance(helper, APPLIANCE), b = appliance(helper, second);
        helper.assertTrue(a.batch() != null && b.batch() != null, "both tubs took a batch");
        int least = Math.min(a.batch().job().ticksToGo(), b.batch().job().ticksToGo());
        helper.assertTrue(a.batch().carrying() && b.batch().carrying(), "each batch is carried over first");
        helper.assertTrue(a.batch().job().ticksToGo() == a.batch().job().stages().get(0).ticks() + a.batch().ticksLeft(),
                "a job takes its carry plus the work in full");
        List<MachinePanel.Job> rows = new WorkshopPanel(lab).jobs();
        helper.assertTrue(rows.size() == 2, "two jobs, two rows on the Jobs band, got " + rows.size());
        helper.assertTrue(rows.stream().allMatch(j -> j.chips().size() == 3
                && j.chips().get(0).status() == com.cybersicilian.exile.rules.ProcessJob.Status.RUNNING),
                "each row shows carry, work and collect, the carry running");
        long started = helper.getLevel().getGameTime();
        helper.succeedWhen(() -> {
            helper.assertTrue(!a.shownDone().isEmpty() && !b.shownDone().isEmpty(), "both tubs finished");
            long took = helper.getLevel().getGameTime() - started;
            helper.assertTrue(took >= least, "a job ended after " + took + " ticks, sooner than its " + least);
            MockPlayers.leave(chemist);
        });
    }

    private static ApplianceBlockEntity appliance(GameTestHelper helper, BlockPos at) {
        if (helper.getBlockEntity(at) instanceof ApplianceBlockEntity a) return a;
        throw new IllegalStateException("no appliance entity at " + at);
    }

    /** Starts a batch of {@code r} for {@code chemist} with fresh ingredients; the ticks the tub's batch takes. */
    private static int startedTicks(GameTestHelper helper, WorkshopTableBlockEntity lab, ServerPlayer chemist, WorkshopRecipes.Recipe r) {
        for (WorkshopRecipes.Ingredient i : r.ingredients()) chemist.getInventory().add(i.icon().get());
        lab.make(chemist);
        if (!(helper.getBlockEntity(APPLIANCE) instanceof ApplianceBlockEntity a) || a.batch() == null)
            throw new IllegalStateException("the tub took no batch");
        return a.batch().ticksLeft();
    }

    /** The first recipe of {@code kind} whose items all exist in this run. */
    private static Optional<WorkshopRecipes.Recipe> runnable(String kind) {
        return WorkshopRecipes.WORKSHOPS.all("lab").stream()
                .filter(r -> r.needs().contains(kind))
                .filter(r -> r.ingredients().stream().noneMatch(i -> i.icon().get().isEmpty()))
                .findFirst();
    }

    /** Builds the lab, hands a mock chemist the first runnable recipe's ingredients, and waits for its result. */
    private static void batch(GameTestHelper helper, BlockState appliance, String kind) {
        batch(helper, appliance, kind, () -> {});
    }

    /** {@code built} runs once the lab stands, before the batch is planned (the cell's first FE). */
    private static void batch(GameTestHelper helper, BlockState appliance, String kind, Runnable built) {
        Optional<WorkshopRecipes.Recipe> pick = runnable(kind);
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
