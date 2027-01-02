package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile.rules.work.Dressing;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The ore ladder's dressing rungs (docs/progression/processing-ladders.md, ore; #2336), with yields measured against
 * Create's own recipes through {@link Dressing}'s rungs: raw iron spalls on the stone into one crushed iron and a gravel
 * after four blows and wears the hammer; a crushed iron rocks out into what fan washing guarantees (nine nuggets), only
 * with water beside the box; two raw iron fed to the stamp mill through its handler come out of the tray as two crushed
 * and two gravel. Worked by a townsperson-style worker, so no calories enter. Create supplies the recipes and the crushed
 * ore: a run without it, or without a forming hammer, skips with a warning.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DressingGameTest {
    private static final BlockPos AT = new BlockPos(3, 2, 3);
    private static final BlockPos WORKER = new BlockPos(1, 2, 1);

    private DressingGameTest() {}

    private static Worker worker(GameTestHelper helper, List<ItemStack> got) {
        Villager body = helper.spawnWithNoFreeWill(EntityType.VILLAGER, WORKER);
        return Worker.mob(body, skill -> 1, s -> {
            got.add(s.copy());
            return ItemStack.EMPTY;
        });
    }

    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** False (and the test passed as skipped) when Create's crushing recipe for raw iron is not loaded. */
    private static boolean createLoaded(GameTestHelper helper) {
        if (net.neoforged.fml.ModList.get().isLoaded("create")) {
            helper.assertTrue(OreDressing.breaks(helper.getLevel(), new ItemStack(Items.RAW_IRON)), "missing iron route with Create installed");
            return true;
        }
        ExileCore.LOGGER.warn("Dressing GameTest skipped: no create:crushing recipe for raw iron (Create not loaded)");
        helper.succeed();
        return false;
    }

    @GameTest(template = "room7")
    public static void oreStagesAreExclusive(GameTestHelper h) {
        var level = h.getLevel();
        for (var item : List.of(Items.COAL_ORE, Items.DIAMOND_ORE, Items.REDSTONE_ORE,
                Items.RAW_IRON_BLOCK, Items.IRON_NUGGET, Items.IRON_INGOT, Items.GRAVEL)) {
            h.assertTrue(OreFlows.gasMetal(level, new ItemStack(item)).isEmpty(), "gas must refuse " + item);
        }
        if (!createLoaded(h)) return;
        ItemStack raw = new ItemStack(Items.RAW_IRON);
        var crushed = OreDressing.handBroken(level, raw);
        var washed = OreDressing.handWashed(level, crushed);
        h.assertTrue(crushed.getCount() == 1 && washed.is(Items.IRON_NUGGET) && washed.getCount() == 9, "1 → 1 → 9");
        h.assertTrue(OreDressing.sample(washed).getCount() == 6 && washed.getCount() == 9, "field mesh leaves a third behind");
        h.assertTrue(SifterMesh.COPPER.sample(washed).getCount() == 7
                && SifterMesh.IRON.sample(washed).getCount() == 8 && washed.getCount() == 9,
                "mesh upgrades must preserve the wash recipe and leave a reason to build a box");
        h.assertTrue(!OreDressing.breaks(level, crushed) && !OreDressing.washes(level, washed), "no repeated step");
        h.assertTrue(OreFlows.gasMetal(level, crushed).isEmpty() && OreFlows.gasMetal(level, raw).is(Items.IRON_INGOT),
                "only unprocessed iron enters the gas plant");
        h.succeed();
    }

    @GameTest(template = "room7")
    public static void rawOreSpallsIntoCrushedOreAndGangue(GameTestHelper helper) {
        if (!createLoaded(helper)) return;
        Optional<ItemStack> found = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (found.isEmpty()) {
            ExileCore.LOGGER.warn("Dressing GameTest skipped: no item in #exile_core:forming_hammers");
            helper.succeed();
            return;
        }
        ItemStack hammer = found.get();
        helper.setBlock(AT, DressingRegistry.SPALLING_STONE.get().defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(AT);
        List<ItemStack> got = new ArrayList<>();
        Worker who = worker(helper, got);
        ItemStack crushed = OreDressing.handBroken(level, new ItemStack(Items.RAW_IRON));
        helper.assertTrue(!SpallingStoneBlock.lay(level, pos, new ItemStack(Items.COBBLESTONE), who), "cobblestone is no ore");
        ItemStack ores = new ItemStack(Items.RAW_IRON, 2);
        helper.assertTrue(SpallingStoneBlock.lay(level, pos, ores, who), "the ore goes on the stone");
        helper.assertTrue(!SpallingStoneBlock.lay(level, pos, ores, who), "one ore at a time");
        helper.assertTrue(ores.getCount() == 1, "the ore left the hand");
        for (int i = 0; i < Dressing.SPALLING.strokes(); i++) helper.assertTrue(SpallingStoneBlock.strike(level, pos, hammer, who), "blow " + i);
        int want = Dressing.SPALLING.yield(crushed.getCount());
        helper.assertTrue(count(got, crushed.getItem()) == want, "crushed ore " + want + ", got " + count(got, crushed.getItem()));
        helper.assertTrue(count(got, Items.GRAVEL) == Dressing.SPALLING.byproducts(), "a gravel of gangue");
        helper.assertTrue(!hammer.isDamageableItem() || hammer.getDamageValue() == 1, "the hammer wore by one");
        helper.assertTrue(!SpallingStoneBlock.strike(level, pos, hammer, who), "nothing left to strike");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void theRockerBoxWashesOnlyBesideWater(GameTestHelper helper) {
        if (!createLoaded(helper)) return;
        helper.setBlock(AT, DressingRegistry.ROCKER_BOX.get().defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(AT);
        List<ItemStack> got = new ArrayList<>();
        Worker who = worker(helper, got);
        ItemStack crushed = OreDressing.handBroken(level, new ItemStack(Items.RAW_IRON));
        ItemStack heavy = OreDressing.handWashed(level, crushed);
        helper.assertTrue(!heavy.isEmpty(), "crushed iron washes at Create's fan");
        helper.assertTrue(!RockerBoxBlock.tip(level, pos, new ItemStack(Items.RAW_IRON), who), "raw ore is spalled first");
        helper.assertTrue(RockerBoxBlock.tip(level, pos, crushed.copyWithCount(1), who), "the crushed ore goes in");
        helper.assertTrue(!RockerBoxBlock.rock(level, pos, who), "a dry box doesn't wash");
        helper.setBlock(AT.east(), Blocks.WATER.defaultBlockState());
        for (int i = 0; i < Dressing.ROCKER_BOX.strokes(); i++) helper.assertTrue(RockerBoxBlock.rock(level, pos, who), "rock " + i);
        int want = Dressing.ROCKER_BOX.yield(heavy.getCount());
        helper.assertTrue(count(got, heavy.getItem()) == want, "the heavy fraction " + want + ", got " + count(got, heavy.getItem()));
        helper.assertTrue(!RockerBoxBlock.rock(level, pos, who), "nothing left to rock");
        helper.assertTrue(RockerBoxBlock.tip(level, pos, crushed.copyWithCount(1), who), "another goes in");
        level.destroyBlock(pos, false);
        helper.assertItemEntityPresent(crushed.getItem(), AT, 2);
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void aCurrentHalvesWorkWithoutDoublingMetal(GameTestHelper h) {
        if (!createLoaded(h)) return;
        h.setBlock(AT, DressingRegistry.ROCKER_BOX.get().defaultBlockState());
        h.setBlock(AT.east(), Blocks.WATER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 1));
        var level = h.getLevel();
        var pos = h.absolutePos(AT);
        List<ItemStack> got = new ArrayList<>();
        var who = worker(h, got);
        var feed = OreDressing.handBroken(level, new ItemStack(Items.RAW_IRON));
        h.assertTrue(RockerBoxBlock.tip(level, pos, feed, who) && feed.isEmpty(), "spent one charge");
        for (int i = 0; i < Dressing.ROCKER_BOX.strokes() / 2; i++) {
            h.assertTrue(got.isEmpty() && RockerBoxBlock.rock(level, pos, who), "sluice stroke " + i);
        }
        h.assertTrue(count(got, Items.IRON_NUGGET) == 9 && !RockerBoxBlock.rock(level, pos, who), "one wash only");
        h.succeed();
    }

    @GameTest(template = "room7")
    public static void theBanksHoldFourCharges(GameTestHelper h) {
        if (!createLoaded(h)) return;
        h.setBlock(AT, DressingRegistry.ROCKER_BOX.get().defaultBlockState());
        h.setBlock(AT.east(), Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 1));
        h.setBlock(AT.north(), Blocks.OAK_LOG.defaultBlockState());
        var level = h.getLevel();
        var pos = h.absolutePos(AT);
        h.assertFalse(RockerBoxBlock.banked(level, pos), "one bank");
        h.setBlock(AT.south(), Blocks.OAK_LOG.defaultBlockState());
        List<ItemStack> got = new ArrayList<>();
        var who = worker(h, got);
        var feed = OreDressing.handBroken(level, new ItemStack(Items.RAW_IRON)).copyWithCount(5);
        h.assertTrue(RockerBoxBlock.tip(level, pos, feed, who) && feed.getCount() == 1, "four in the hopper");
        h.assertTrue(RockerBoxBlock.rock(level, pos, who), "first stroke");
        h.setBlock(AT.north(), Blocks.AIR.defaultBlockState());
        h.assertFalse(RockerBoxBlock.rock(level, pos, who), "cannot wash a batch without both banks");
        h.setBlock(AT.north(), Blocks.OAK_LOG.defaultBlockState());
        h.setBlock(AT.east(), Blocks.WATER.defaultBlockState());
        h.assertFalse(RockerBoxBlock.rock(level, pos, who), "batch requires flow");
        h.setBlock(AT.east(), Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 1));
        h.assertTrue(RockerBoxBlock.rock(level, pos, who) && got.isEmpty(), "no early catch");
        h.assertTrue(RockerBoxBlock.rock(level, pos, who) && count(got, Items.IRON_NUGGET) == 36, "four full catches");
        h.assertFalse(RockerBoxBlock.rock(level, pos, who), "paid once");
        h.succeed();
    }

    @GameTest(template = "room7")
    public static void oneLapGrindsOneBatch(GameTestHelper h) {
        if (!createLoaded(h)) return;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            h.setBlock(AT.offset(x, -1, z), Blocks.COBBLESTONE.defaultBlockState());
        h.setBlock(AT, DressingRegistry.SPALLING_STONE.get().defaultBlockState());
        var level = h.getLevel();
        var pos = h.absolutePos(AT);
        List<ItemStack> got = new ArrayList<>();
        var who = worker(h, got);
        var raw = new ItemStack(Items.RAW_IRON, 5);
        var crushed = OreDressing.handBroken(level, raw);
        h.assertFalse(Arrastra.load(level, pos, raw, who), "missing pivot");
        h.setBlock(AT.above(), Blocks.OAK_FENCE.defaultBlockState());
        h.assertTrue(Arrastra.load(level, pos, raw, who) && raw.getCount() == 1, "four in the mill");
        h.assertFalse(Arrastra.load(level, pos, raw, who), "no second load");
        var side = level.getBlockState(pos).getValue(HorizontalDirectionalBlock.FACING);
        for (int i = 0; i < 4; i++) {
            int x = side.getStepX(), z = side.getStepZ();
            if (i == 1) {
                h.setBlock(AT.west(), Blocks.OAK_LOG.defaultBlockState());
                h.assertFalse(Arrastra.push(level, pos, x, z, who), "obstructed sweep");
                h.setBlock(AT.west(), Blocks.AIR.defaultBlockState());
                h.setBlock(AT.east().below(), Blocks.AIR.defaultBlockState());
                h.assertFalse(Arrastra.push(level, pos, x, z, who), "broken floor");
                h.setBlock(AT.east().below(), Blocks.STONE.defaultBlockState());
            }
            h.assertTrue(got.isEmpty() && Arrastra.push(level, pos, x, z, who), "quarter turn " + i);
            h.assertFalse(Arrastra.push(level, pos, x, z, who), "no repeat from one side");
            side = side.getClockWise();
        }
        h.assertTrue(count(got, crushed.getItem()) == 4 && count(got, Items.GRAVEL) == 4, "one catch per ore");
        h.assertFalse(Arrastra.loaded(level, pos), "empty after one lap");
        var second = new ItemStack(Items.RAW_IRON, 3);
        h.assertTrue(Arrastra.load(level, pos, second, who) && second.isEmpty(), "partial batch");
        h.assertTrue(Arrastra.push(level, pos, side.getStepX(), side.getStepZ(), who), "start a new lap");
        h.setBlock(AT.above(), Blocks.AIR.defaultBlockState());
        var returned = Arrastra.unload(level, pos, who.body());
        h.assertTrue(returned.is(Items.RAW_IRON) && returned.getCount() == 3, "recover after losing pivot");
        h.assertTrue(Arrastra.unload(level, pos, who.body()).isEmpty(), "recover only once");
        h.succeed();
    }

    @GameTest(template = "room7")
    public static void theStampMillCrushesAFedStack(GameTestHelper helper) {
        if (!createLoaded(helper)) return;
        helper.setBlock(AT, DressingRegistry.CRANK_STAMP_MILL.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        CrankStampMillBlockEntity mill = (CrankStampMillBlockEntity) helper.getBlockEntity(AT);
        IItemHandler side = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(AT), Direction.UP);
        if (side == null) throw new IllegalStateException("the stamp mill has no item handler");
        ItemStack crushed = OreDressing.handBroken(helper.getLevel(), new ItemStack(Items.RAW_IRON));
        helper.assertTrue(side.insertItem(0, new ItemStack(Items.STICK), false).getCount() == 1, "sticks don't go in the box");
        helper.assertTrue(side.insertItem(0, new ItemStack(Items.RAW_IRON, 2), false).isEmpty(), "two ores go in");
        helper.assertTrue(side.insertItem(1, new ItemStack(Items.RAW_IRON), false).getCount() == 1, "nothing goes into the tray");
        helper.assertTrue(helper.getBlockState(AT).getValue(CrankStampMillBlock.LOADED), "the box shows its load");
        List<ItemStack> got = new ArrayList<>();
        Worker who = worker(helper, got);
        for (int i = 0; i < 2 * Dressing.CRANK_STAMP_MILL.strokes(); i++) helper.assertTrue(mill.stroke(who, ItemStack.EMPTY), "turn " + i);
        helper.assertTrue(!mill.stroke(who, ItemStack.EMPTY), "an empty box doesn't turn");
        helper.assertTrue(side.extractItem(0, 64, false).isEmpty(), "ore never comes out through the handler");
        List<ItemStack> tray = new ArrayList<>();
        for (int i = 1; i < side.getSlots(); i++) tray.add(side.extractItem(i, 64, false));
        int want = 2 * Dressing.CRANK_STAMP_MILL.yield(crushed.getCount());
        helper.assertTrue(count(tray, crushed.getItem()) == want, "crushed ore " + want + ", got " + count(tray, crushed.getItem()));
        helper.assertTrue(count(tray, Items.GRAVEL) == 2 * Dressing.CRANK_STAMP_MILL.byproducts(), "a gravel an ore");
        helper.assertTrue(!helper.getBlockState(AT).getValue(CrankStampMillBlock.LOADED), "the box is bare again");
        helper.succeed();
    }
}
