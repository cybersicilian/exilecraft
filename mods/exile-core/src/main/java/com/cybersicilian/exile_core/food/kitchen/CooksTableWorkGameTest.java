package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.Kitchen;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.process.hub.Courier;
import net.minecraft.world.level.block.Blocks;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.cybersicilian.exile_core.work.StationWork;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

/**
 * A townsperson at the Cook's Table (#1233), on a test dish that needs no appliance (kelp dried at a bare table): the
 * <i>out</i> crate's lid sample orders it, the worker's stroke starts it from the <i>in</i> crate, and once cooked the
 * worker takes it into the out crate, stamped with the grade of its Cooking level (docs/progression/
 * design-calls-sweep-1130.md).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CooksTableWorkGameTest {
    private static final BlockPos TABLE = new BlockPos(1, 1, 1), IN = new BlockPos(2, 1, 1), OUT = new BlockPos(1, 1, 2);
    private static final int COOK_LEVEL = 10;

    private CooksTableWorkGameTest() {}

    private static void dish() {
        KitchenRecipes.INSTANCE.putForTest(new WorkshopRecipes.Recipe("kitchen",
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "test/dried_kelp"), Items.DRIED_KELP, 1, List.of(),
                List.of(new WorkshopRecipes.Ingredient("kelp", s -> s.is(Items.KELP), 2, Items.KELP, null)),
                List.of(), 0, 2, 0, 0.0, List.of(), 0, 0, Map.of()));
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "cooks_table")
    public static void aTownspersonCooksFromCrateToCrate(GameTestHelper helper) {
        dish();
        ServerLevel level = helper.getLevel();
        helper.setBlock(TABLE, ExileFood.COOKS_TABLE.get().defaultBlockState());
        helper.setBlock(IN, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        helper.setBlock(OUT, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
        ((WorkCrateBlockEntity) helper.getBlockEntity(IN)).setItem(0, new ItemStack(Items.KELP, 2));
        Worktop.place(level, helper.absolutePos(OUT), WorkCrateBlock.SAMPLE, new ItemStack(Items.DRIED_KELP), new Vector3f());
        BlockPos table = helper.absolutePos(TABLE);
        Worker cook = Worker.mob(helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 1, 3)),
                skill -> skill == Skill.COOKING ? COOK_LEVEL : 1, stack -> stack);
        StationWork.Result first = StationWork.step(level, table, cook, WorkCrates.supply(level, table), WorkCrates.output(level, table));
        helper.assertTrue(first.outcome() == StationWork.Outcome.STRUCK, "the cook's stroke starts the order, got " + first.outcome());
        helper.assertTrue(((WorkCrateBlockEntity) helper.getBlockEntity(IN)).getItem(0).isEmpty(), "the kelp came out of the in crate");
        helper.succeedWhen(() -> {
            StationWork.step(level, table, cook, WorkCrates.supply(level, table), WorkCrates.output(level, table));
            ItemStack dish = ((WorkCrateBlockEntity) helper.getBlockEntity(OUT)).getItem(0);
            helper.assertTrue(dish.is(Items.DRIED_KELP), "the dish went into the out crate");
            FoodStamp stamp = dish.get(ExileFood.STAMP.get());
            helper.assertTrue(stamp != null && stamp.cookLevel() == COOK_LEVEL, "stamped with the cook's level, got " + stamp);
            int floor = Math.min(ExileFood.CFG.maxGrade(), (int) Math.floor(Cuisine.expectedGrades(COOK_LEVEL, ExileFood.CFG)));
            helper.assertTrue(stamp.grade() >= floor, "graded at the cook's level (at least " + floor + "), got " + stamp.grade());
        });
    }

    /** A pot dish of {@link #POT_SECONDS}: two kelp boiled down to dried kelp in a cauldron. */
    private static final double POT_SECONDS = 10;
    private static final BlockPos POT_A = new BlockPos(0, 1, 1), POT_B = new BlockPos(1, 1, 0);

    private static WorkshopRecipes.Recipe potDish() {
        WorkshopRecipes.Recipe r = new WorkshopRecipes.Recipe("kitchen",
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "test/boiled_kelp"), Items.DRIED_KELP, 1, List.of(),
                List.of(new WorkshopRecipes.Ingredient("kelp", s -> s.is(Items.KELP), 2, Items.KELP, null)),
                List.of("pot"), 0, POT_SECONDS, 0, 0.0, List.of(), 0, 0, Map.of());
        KitchenRecipes.INSTANCE.putForTest(r);
        return r;
    }

    /**
     * The kitchen hub (#2671): two dishes started at the table go to the two pots, one each, show as two rows on the
     * Jobs band, and each cooks for its whole time there (the time the table kept alone), so both are done in one
     * dish's time plus the courier's walk, never sooner.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "cooks_table")
    public static void twoDishesCookAtTheirOwnPotsInFullTime(GameTestHelper helper) {
        WorkshopRecipes.Recipe r = potDish();
        helper.setBlock(TABLE, ExileFood.COOKS_TABLE.get().defaultBlockState());
        helper.setBlock(POT_A, Blocks.CAULDRON.defaultBlockState());
        helper.setBlock(POT_B, Blocks.CAULDRON.defaultBlockState());
        helper.setBlock(IN, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        ((WorkCrateBlockEntity) helper.getBlockEntity(IN)).setItem(0, new ItemStack(Items.KELP, 6));
        CooksTableBlockEntity be = (CooksTableBlockEntity) helper.getBlockEntity(TABLE);
        Worker cook = Worker.mob(helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 1, 3)),
                skill -> skill == Skill.COOKING ? COOK_LEVEL : 1, stack -> stack);
        helper.assertTrue(be.start(cook, r), "the first dish starts");
        helper.assertTrue(be.start(cook, r), "the second dish starts at the other pot");
        helper.assertFalse(be.start(cook, r), "a third waits: both pots are busy");
        List<Dish> dishes = be.dishes();
        helper.assertTrue(dishes.size() == 2 && !dishes.get(0).station.equals(dishes.get(1).station), "one dish to each pot");
        helper.assertTrue(new KitchenPanel(be).jobs().size() == 2, "both dishes show on the Jobs band");
        int cookTicks = (int) Math.ceil(Kitchen.cookSeconds(POT_SECONDS, KitchenScanner.scan(helper.getLevel(), be.getBlockPos()),
                ExileFood.CFG) * 20);
        for (Dish d : dishes)
            helper.assertTrue(d.cookTotal() == cookTicks, "each pot cooks the dish's whole time " + cookTicks + ", got " + d.cookTotal());
        BlockPos table = helper.absolutePos(TABLE);
        int walk = 2 * Math.max(Courier.ticks(table, helper.absolutePos(POT_A)), Courier.ticks(table, helper.absolutePos(POT_B)));
        long start = helper.getTick();
        helper.succeedWhen(() -> {
            List<Dish> now = be.dishes();
            helper.assertTrue(!be.ready().isEmpty() && now.size() == 1 && now.get(0).job.at(ProcessJob.Kind.COLLECT),
                    "one dish served onto the table, the other back and waiting its turn");
            long took = helper.getTick() - start;
            helper.assertTrue(took >= cookTicks, "never faster than by hand: " + took + " < " + cookTicks);
            helper.assertTrue(took <= cookTicks + walk + 5, "both in one dish's time plus the walk: " + took);
        });
    }

    /** A prep appliance touching the table (a crafting table is in {@code exile_core:kitchen/prep}). */
    private static final BlockPos BOARD = new BlockPos(1, 1, 2);

    /**
     * Prep then pot (#2856): a dish that needs both is prepared at the board, carried on to the pot and cooked there,
     * one Jobs row showing both work stages; the two share the dish's whole time (never less), and it is served in that
     * time plus the courier's three legs.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "cooks_table")
    public static void aPrepThenPotDishRunsBothStagesInItsWholeTime(GameTestHelper helper) {
        WorkshopRecipes.Recipe r = new WorkshopRecipes.Recipe("kitchen",
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "test/prepped_kelp"), Items.DRIED_KELP, 1, List.of(),
                List.of(new WorkshopRecipes.Ingredient("kelp", s -> s.is(Items.KELP), 2, Items.KELP, null)),
                List.of(Dish.PREP, "pot"), 0, POT_SECONDS, 0, 0.0, List.of(), 0, 0, Map.of());
        KitchenRecipes.INSTANCE.putForTest(r);
        helper.setBlock(TABLE, ExileFood.COOKS_TABLE.get().defaultBlockState());
        helper.setBlock(BOARD, Blocks.CRAFTING_TABLE.defaultBlockState());
        helper.setBlock(POT_A, Blocks.CAULDRON.defaultBlockState());
        helper.setBlock(IN, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        ((WorkCrateBlockEntity) helper.getBlockEntity(IN)).setItem(0, new ItemStack(Items.KELP, 2));
        CooksTableBlockEntity be = (CooksTableBlockEntity) helper.getBlockEntity(TABLE);
        Worker cook = Worker.mob(helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 1, 3)),
                skill -> skill == Skill.COOKING ? COOK_LEVEL : 1, stack -> stack);
        helper.assertTrue(be.start(cook, r), "the dish starts");
        Dish d = be.dishes().getFirst();
        BlockPos table = helper.absolutePos(TABLE), board = helper.absolutePos(BOARD), pot = helper.absolutePos(POT_A);
        helper.assertTrue(d.route.size() == 2 && d.route.get(0).at().equals(board) && d.station.equals(pot),
                "prepared at the board, cooked in the pot: " + d.route);
        List<com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Job> jobs = new KitchenPanel(be).jobs();
        long works = jobs.isEmpty() ? 0 : jobs.getFirst().chips().stream().filter(c -> c.kind() == ProcessJob.Kind.WORK).count();
        helper.assertTrue(jobs.size() == 1 && works == 2, "one row with both stages, got " + jobs.size() + " rows, " + works + " work chips");
        int cookTicks = (int) Math.ceil(Kitchen.cookSeconds(POT_SECONDS, KitchenScanner.scan(helper.getLevel(), be.getBlockPos()),
                ExileFood.CFG) * 20);
        helper.assertTrue(d.cookTotal() == cookTicks, "the two stages share the whole time " + cookTicks + ", got " + d.cookTotal());
        int walk = Courier.ticks(table, board) + Courier.ticks(board, pot) + Courier.ticks(pot, table);
        long start = helper.getTick();
        helper.succeedWhen(() -> {
            helper.assertTrue(!be.ready().isEmpty() && be.dishes().isEmpty(), "the dish is served onto the table");
            long took = helper.getTick() - start;
            helper.assertTrue(took >= cookTicks, "never faster than by hand: " + took + " < " + cookTicks);
            helper.assertTrue(took <= cookTicks + walk + 5, "its time plus the three legs: " + took);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "cooks_table")
    public static void aResearchGatedDishWaitsForItsPattern(GameTestHelper helper) {
        ResourceLocation pattern = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "test/secret_honey_" + System.nanoTime());
        WorkshopRecipes.Recipe r = new WorkshopRecipes.Recipe("kitchen",
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "test/secret_honey"), Items.HONEY_BOTTLE, 1, List.of(),
                List.of(new WorkshopRecipes.Ingredient("kelp", s -> s.is(Items.KELP), 2, Items.KELP, null)),
                List.of("pot"), 0, 2, 0, 0.0, List.of(), 0, 0, Map.of(), pattern);
        KitchenRecipes.INSTANCE.putForTest(r);
        ServerLevel level = helper.getLevel();
        helper.setBlock(TABLE, ExileFood.COOKS_TABLE.get().defaultBlockState());
        helper.setBlock(POT_A, Blocks.CAULDRON.defaultBlockState());
        helper.setBlock(IN, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        helper.setBlock(OUT, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
        ((WorkCrateBlockEntity) helper.getBlockEntity(IN)).setItem(0, new ItemStack(Items.KELP, 2));
        Worktop.place(level, helper.absolutePos(OUT), WorkCrateBlock.SAMPLE, new ItemStack(Items.HONEY_BOTTLE), new Vector3f());
        CooksTableBlockEntity be = (CooksTableBlockEntity) helper.getBlockEntity(TABLE);
        Worker cook = Worker.mob(helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 1, 3)),
                skill -> skill == Skill.COOKING ? COOK_LEVEL : 1, stack -> stack);
        be.show(r.id());
        helper.assertTrue(new KitchenPanel(be).recipe().locked(), "locked dish shows locked on KitchenPanel");
        helper.assertFalse(be.start(cook, r), "a research-gated dish cannot start before its pattern is learned");
        helper.assertTrue(be.next() instanceof Step.Blocked, "a townsperson cannot queue a locked dish from the out crate");

        Patterns.learnWorld(level.getServer(), pattern);
        helper.assertFalse(new KitchenPanel(be).recipe().locked(), "researched dish unlocks on KitchenPanel");
        helper.assertTrue(be.start(cook, r), "once researched, the dish starts cleanly");
        helper.succeed();
    }
}
