package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile.rules.pottery.BlastRules;
import com.cybersicilian.exile.rules.work.StationPace;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.pottery.KilnGameTest;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.work.StationWork;
import com.cybersicilian.exile_core.work.Worker;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The furnace is retired and the blast furnace is a hearth under a brick shaft (docs/progression/vanilla-rework.md,
 * sections 1 and 2): a furnace with ore and coal cooks nothing; a hearth with coke and ore smelts it only while a
 * bellows keeps the blast going, and an empty hand taps the metal. A brass speed upgrade against the shaft shortens each
 * smelt (#2405, #2404).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SmeltingGameTest {
    private static final GameProfile SMITH =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-00000000c073"), "blast_test");
    private static final BlockPos HEARTH = new BlockPos(3, 1, 3);

    private SmeltingGameTest() {}

    private static ServerPlayer smith(GameTestHelper helper) {
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), SMITH);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        return p;
    }

    /** A hearth with a walled shaft three blocks tall above it, open at the top, charged with raw iron and fuel. */
    private static BlastFurnaceBlockEntity build(GameTestHelper helper, int ore) {
        helper.setBlock(HEARTH, SmeltingRegistry.BLAST_FURNACE.get().defaultBlockState().setValue(BlastFurnaceBlock.FACING, Direction.NORTH));
        for (int y = 1; y <= 3; y++) {
            BlockPos c = HEARTH.above(y);
            for (Direction d : Direction.Plane.HORIZONTAL) helper.setBlock(c.relative(d), PotteryRegistry.FIREBRICKS.get());
        }
        BlastFurnaceBlockEntity be = (BlastFurnaceBlockEntity) helper.getBlockEntity(HEARTH);
        be.scan();
        be.stoke(16 * 3200);
        ItemStack iron = new ItemStack(Items.RAW_IRON, ore);
        int took = be.take(iron, false);
        if (took != ore) helper.fail("The hearth took " + took + " of " + ore + " raw iron (shaft " + be.height() + ")");
        return be;
    }

    @GameTest(template = "room7")
    public static void shaftNeedsFurnaceLining(GameTestHelper helper) {
        var hearth = build(helper, 1);
        var wall = HEARTH.above(2).north();
        helper.setBlock(wall, Blocks.BRICKS);
        hearth.scan();
        helper.assertTrue(hearth.height() == 0, "Ordinary bricks sealed a shaft");
        helper.setBlock(wall, PotteryRegistry.KILN_BRICKS.get());
        hearth.scan();
        helper.assertTrue(hearth.height() == 0, "Unvitrified Kiln Bricks sealed a shaft");
        helper.setBlock(wall, PotteryRegistry.FIREBRICKS.get());
        hearth.scan();
        helper.assertTrue(hearth.height() == 3, "Firebricks failed to seal the shaft");
        helper.succeed();
    }

    @GameTest(template = "room7", timeoutTicks = 1600)
    public static void retiredFurnacesHaveNoRecipes(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();
        helper.assertTrue(recipes.getAllRecipesFor(RecipeType.SMELTING).isEmpty(), "Vanilla smelting survived");
        helper.assertTrue(recipes.getAllRecipesFor(RecipeType.BLASTING).isEmpty(), "Vanilla blasting survived");
        var raw = new ItemStack(Items.RAW_IRON);
        helper.assertTrue(com.cybersicilian.exile_core.pottery.KilnRecipes.metal(level, raw).is(Items.IRON_INGOT),
                "The hearth lost raw iron");
        helper.assertTrue(recipes.getRecipeFor(ThermalRecipe.BLAST.get(), new SingleRecipeInput(raw), level)
                .orElseThrow().id().getNamespace().equals(ExileCore.MODID), "Retired recipe ID survived");
        helper.succeed();
    }

    @GameTest(template = "room7", timeoutTicks = 1600)
    public static void pumpedCokeSmeltsIron(GameTestHelper helper) {
        BlastFurnaceBlockEntity be = build(helper, 2);
        ServerPlayer p = smith(helper);
        helper.onEachTick(() -> {
            if (helper.getTick() % 50 == 0) be.pump(p);
        });
        helper.succeedWhen(() -> {
            be.handUse(p);
            int ingots = p.getInventory().countItem(Items.IRON_INGOT);
            helper.assertTrue(ingots == 2, "Tapped " + ingots + " iron ingots at " + Math.round(be.celsius()) + "°C");
        });
    }

    /**
     * A worker that isn't a player runs the hearth from a supply (docs/station-work.md, #692): the ore goes in, the
     * bellows from the supply is pumped at a worker's pace until the metal is done, and the metal is tapped out.
     */
    @GameTest(template = "room7", timeoutTicks = 1600)
    public static void aWorkerRunsTheHearthFromItsSupply(GameTestHelper helper) {
        BlastFurnaceBlockEntity be = build(helper, 0);
        Worker who = Worker.mob(helper.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 1, 1)), skill -> 1, stack -> stack);
        ItemStackHandler in = new ItemStackHandler(4), out = new ItemStackHandler(4);
        in.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 2));
        in.setStackInSlot(1, new ItemStack(AlchemyRegistry.BELLOWS.get()));
        BlockPos at = helper.absolutePos(HEARTH);
        helper.onEachTick(() -> {
            if (helper.getTick() % StationPace.DEFAULT_STROKE_TICKS == 0) StationWork.step(helper.getLevel(), at, who, in, out);
        });
        helper.succeedWhen(() -> {
            int ingots = out.getStackInSlot(0).is(Items.IRON_INGOT) ? out.getStackInSlot(0).getCount() : 0;
            helper.assertTrue(ingots == 2, "Tapped " + ingots + " iron ingots at " + Math.round(be.celsius()) + "°C");
            helper.assertTrue(in.getStackInSlot(0).isEmpty(), "All the ore should have gone in");
            helper.assertTrue(in.getStackInSlot(1).is(AlchemyRegistry.BELLOWS.get()), "The bellows should be back in the supply");
        });
    }

    @GameTest(template = "room7", timeoutTicks = 500)
    public static void withoutABlastNothingSmelts(GameTestHelper helper) {
        BlastFurnaceBlockEntity be = build(helper, 2);
        ServerPlayer p = smith(helper);
        helper.runAfterDelay(400, () -> {
            be.handUse(p);
            if (p.getInventory().countItem(Items.IRON_INGOT) != 0 || be.celsius() > BlastRules.AMBIENT) {
                helper.fail("Coke with no blast reached " + Math.round(be.celsius()) + "°C and smelted");
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "room7", timeoutTicks = 400)
    public static void theFurnaceIsRetired(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Blocks.FURNACE);
        FurnaceBlockEntity f = (FurnaceBlockEntity) helper.getBlockEntity(at);
        f.setItem(0, new ItemStack(Items.RAW_IRON, 2));
        f.setItem(1, new ItemStack(Items.COAL, 2));
        helper.runAfterDelay(300, () -> {
            if (!f.getItem(2).isEmpty() || f.getItem(1).getCount() != 2) {
                helper.fail("A retired furnace still burned coal or cooked: " + f.getItem(2));
                return;
            }
            helper.succeed();
        });
    }

    /**
     * Machine upgrades (#2405, #2404): a brass (Act 1) speed upgrade standing against the shaft's east wall is read at the
     * next scan, and each smelt takes fewer ticks than {@link BlastRules#SMELT_TICKS}, the bare shaft's.
     */
    @GameTest(template = "room7")
    public static void aSpeedUpgradeShortensTheSmelt(GameTestHelper helper) {
        BlastFurnaceBlockEntity be = build(helper, 0);
        if (be.upgrades().count() != 0 || be.upgrades().ticks(BlastRules.SMELT_TICKS) != BlastRules.SMELT_TICKS) {
            helper.fail("A bare shaft read upgrades: " + be.upgrades());
            return;
        }
        helper.setBlock(HEARTH.above(2).east(2), KilnGameTest.upgrade("brass_speed_upgrade"));
        be.scan();
        int smelt = be.upgrades().ticks(BlastRules.SMELT_TICKS);
        if (be.upgrades().count() != 1 || smelt >= BlastRules.SMELT_TICKS) {
            helper.fail("A brass speed upgrade on the shaft left a smelt at " + smelt + " ticks of " + BlastRules.SMELT_TICKS
                    + " (" + be.upgrades().count() + " upgrades read)");
            return;
        }
        helper.succeed();
    }
}
