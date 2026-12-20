package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.crafting.RackPayloads;
import com.cybersicilian.exile_core.work.StationWork;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

/**
 * Workshops in the world (docs/workshops-in-the-world.md, #1156-#1161), on a lab recipe that needs no other mod (an
 * oak log soaked to charcoal in the tub, added for the test). The progression guard is checked where it can be: a
 * batch left alone takes the time it always did, and the world and strokes only take time off.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WorkshopWorldGameTest {
    private static final BlockPos TABLE = new BlockPos(1, 1, 1), TUB = new BlockPos(0, 1, 1), WATER = new BlockPos(0, 1, 0),
            IN = new BlockPos(2, 1, 1), OUT = new BlockPos(1, 1, 2);
    /** 10 seconds in a room of one kind: 200 ticks, the time it takes with nothing done to it. */
    private static final int PLAIN_TICKS = 200;

    private WorkshopWorldGameTest() {}

    @GameTest(template = "room7", batch = "workshop_plate", timeoutTicks = 200)
    public static void anApproachingPlayerSeesTheWorkshopPlate(GameTestHelper helper) {
        helper.setBlock(IN.below(), Blocks.STONE);
        helper.setBlock(IN, Blocks.AIR);
        helper.setBlock(IN.above(), Blocks.AIR);
        WorkshopTableBlockEntity bench = lab(helper, false);
        BlockPlates.refresh(bench, java.util.Optional.empty());
        ServerPlayer viewer = chemist(helper, "ws_plate", 0);
        viewer.moveTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(IN)));
        helper.runAfterDelay(2L * MachinePlates.REFRESH_TICKS + 2, () ->
                MockPlayers.check(helper, List.of(viewer), () -> {
                    var plate = BlockPlates.of(bench);
                    if (plate.isEmpty()) return "the bench never refreshed for the nearby player";
                    var gauges = plate.get().gauges();
                    return gauges.size() == 3 && gauges.get(1).figure().equals("0/1")
                            ? null : "the bench should show one idle tub: " + gauges;
                }));
    }

    private static WorkshopRecipes.Recipe recipe() {
        WorkshopRecipes.Recipe r = new WorkshopRecipes.Recipe("lab", ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "test/charcoal"),
                Items.CHARCOAL, 1, List.of(),
                List.of(new WorkshopRecipes.Ingredient("log", s -> s.is(Items.OAK_LOG), 1, Items.OAK_LOG, null)),
                List.of("tub"), 3, 10, 0, 0.0, List.of(), 0, 0, Map.of());
        WorkshopRecipes.WORKSHOPS.putForTest(r);
        return r;
    }

    private static WorkshopTableBlockEntity lab(GameTestHelper helper, boolean wet) {
        helper.setBlock(TABLE, Workshops.CHEMISTS_BENCH.get().defaultBlockState());
        helper.setBlock(TUB, Workshops.LEACHING_TUB.get().defaultBlockState());
        if (wet) helper.setBlock(WATER, Blocks.WATER.defaultBlockState());
        return (WorkshopTableBlockEntity) helper.getBlockEntity(TABLE);
    }

    private static ApplianceBlockEntity tub(GameTestHelper helper) { return (ApplianceBlockEntity) helper.getBlockEntity(TUB); }

    private static ServerPlayer chemist(GameTestHelper helper, String name, int logs) {
        ServerPlayer p = MockPlayers.join(helper, name);
        if (logs > 0) p.getInventory().add(new ItemStack(Items.OAK_LOG, logs));
        return p;
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBatchSitsInItsApplianceAndComesOutByHand(GameTestHelper helper) {
        WorkshopRecipes.Recipe r = recipe();
        WorkshopTableBlockEntity lab = lab(helper, false);
        ServerPlayer p = chemist(helper, "ws_hand", 1);
        lab.choose(r.id());
        lab.make(p);
        helper.assertTrue(tub(helper).working(), "the tub took the batch");
        helper.assertTrue(tub(helper).shownWorking().is(Items.OAK_LOG), "the tub shows the log while it works");
        helper.succeedWhen(() -> {
            helper.assertTrue(!tub(helper).shownDone().isEmpty(), "the tub is done");
            tub(helper).use(Worker.of(p), ItemStack.EMPTY);
            helper.assertTrue(p.getInventory().countItem(Items.CHARCOAL) == 1, "taken by hand");
            helper.assertTrue(!tub(helper).busy(), "the tub is free again");
            MockPlayers.leave(p);
        });
    }

    @GameTest(template = "empty")
    public static void aLeftBatchKeepsItsTimeAndStrokesOnlyTakeTimeOff(GameTestHelper helper) {
        WorkshopRecipes.Recipe r = recipe();
        WorkshopTableBlockEntity lab = lab(helper, false);
        ServerPlayer p = chemist(helper, "ws_stroke", 1);
        lab.choose(r.id());
        lab.make(p);
        Batch b = tub(helper).batch();
        helper.assertTrue(b != null && b.ticksLeft() == PLAIN_TICKS, "left alone it takes " + PLAIN_TICKS + " ticks, got " + (b == null ? -1 : b.ticksLeft()));
        helper.assertTrue(b.carrying() && !tub(helper).stroke(Worker.of(p), ItemStack.EMPTY), "a batch still carried over takes no stroke (#2669)");
        while (b.carrying()) b.tick();   // the courier sets it down: the work starts in full
        helper.assertTrue(b.ticksLeft() == PLAIN_TICKS, "the carry took nothing off the work, got " + b.ticksLeft());
        tub(helper).stroke(Worker.of(p), ItemStack.EMPTY);
        helper.assertTrue(b.ticksLeft() == PLAIN_TICKS - 10, "a bare-handed stroke takes 5% off, got " + b.ticksLeft());
        tub(helper).stroke(Worker.of(p), new ItemStack(AlchemyRegistry.PADDLE.get()));
        helper.assertTrue(b.ticksLeft() == PLAIN_TICKS - 30, "the paddle takes 10% off, got " + b.ticksLeft());
        MockPlayers.leave(p);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void waterTouchingTheTubHalvesItsTime(GameTestHelper helper) {
        WorkshopRecipes.Recipe r = recipe();
        WorkshopTableBlockEntity lab = lab(helper, true);
        ServerPlayer p = chemist(helper, "ws_water", 1);
        lab.choose(r.id());
        lab.make(p);
        Batch b = tub(helper).batch();
        helper.assertTrue(b != null && b.ticksLeft() == PLAIN_TICKS / 2, "a tub in water soaks in half the time, got " + (b == null ? -1 : b.ticksLeft()));
        MockPlayers.leave(p);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theRackLightsWhatCanBeMadeAndDimsOneShort(GameTestHelper helper) {
        WorkshopRecipes.Recipe r = recipe();
        WorkshopTableBlockEntity lab = lab(helper, false);
        ServerPlayer rich = chemist(helper, "ws_rich", 1), poor = chemist(helper, "ws_poor", 0);
        List<RackPayloads.Card> lit = WorkshopRack.cards(List.of(r), WorkshopScanner.sources(helper.getLevel(), lab.scan(), rich, null));
        List<RackPayloads.Card> dim = WorkshopRack.cards(List.of(r), WorkshopScanner.sources(helper.getLevel(), lab.scan(), poor, null));
        helper.assertTrue(lit.size() == 1 && lit.get(0).ready(), "with a log the card is lit");
        helper.assertTrue(dim.size() == 1 && !dim.get(0).ready(), "a log short, the card is dimmed");
        MockPlayers.leave(rich);
        MockPlayers.leave(poor);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTownspersonWorksItFromCrateToCrate(GameTestHelper helper) {
        recipe();
        lab(helper, false);
        ServerLevel level = helper.getLevel();
        BlockPos table = helper.absolutePos(TABLE);
        helper.setBlock(IN, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        helper.setBlock(OUT, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
        ((WorkCrateBlockEntity) helper.getBlockEntity(IN)).setItem(0, new ItemStack(Items.OAK_LOG, 2));
        Worktop.place(level, helper.absolutePos(OUT), WorkCrateBlock.SAMPLE, new ItemStack(Items.CHARCOAL), new Vector3f());
        ServerPlayer hand = chemist(helper, "ws_worker", 0);
        StationWork.Result first = StationWork.step(level, table, Worker.of(hand), WorkCrates.supply(level, table), WorkCrates.output(level, table));
        helper.assertTrue(first.outcome() == StationWork.Outcome.STRUCK, "the worker's stroke starts the order, got " + first.outcome());
        helper.assertTrue(tub(helper).working(), "the tub took the order's batch");
        helper.succeedWhen(() -> {
            WorkCrateBlockEntity out = (WorkCrateBlockEntity) helper.getBlockEntity(OUT);
            helper.assertTrue(out.getItem(0).is(Items.CHARCOAL), "the charcoal went into the out crate");
            MockPlayers.leave(hand);
        });
    }
}
