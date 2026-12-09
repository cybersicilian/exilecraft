package com.cybersicilian.exile_core.measure;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Buckets that measure ({@link Measure}): part pours, part fills, and a part bucket never passing for a whole one. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MeasureGameTest {
    private MeasureGameTest() {}

    /** A third out of a full water bucket leaves 667 mB in it, still a water bucket; the rest out, an empty one. */
    @GameTest(template = "empty")
    public static void aBucketGivesAPartAndKeepsTheRest(GameTestHelper h) {
        IFluidHandlerItem b = handler(h, new ItemStack(Items.WATER_BUCKET));
        FluidStack out = b.drain(333, FluidAction.EXECUTE);
        h.assertTrue(out.getAmount() == 333 && out.getFluid() == Fluids.WATER, "a third pours out, got " + out);
        ItemStack left = b.getContainer();
        h.assertTrue(left.is(Items.WATER_BUCKET) && Measure.part(left) && Measure.contents(left).getAmount() == 667,
                "the bucket keeps 667 mB, got " + left + " holding " + Measure.contents(left));
        IFluidHandlerItem rest = handler(h, left);
        h.assertTrue(rest.drain(Measure.FULL, FluidAction.EXECUTE).getAmount() == 667, "the rest pours out");
        h.assertTrue(rest.getContainer().is(Items.BUCKET) && !Measure.part(rest.getContainer()),
                "an emptied bucket is a plain empty bucket, got " + rest.getContainer());
        h.succeed();
    }

    /** An empty bucket takes 250 mB and is a water bucket holding 250; topped up, it is whole again. */
    @GameTest(template = "empty")
    public static void anEmptyBucketTakesAPart(GameTestHelper h) {
        IFluidHandlerItem b = handler(h, new ItemStack(Items.BUCKET));
        h.assertTrue(b.fill(new FluidStack(Fluids.WATER, 250), FluidAction.EXECUTE) == 250, "an empty bucket takes 250 mB");
        ItemStack part = b.getContainer();
        h.assertTrue(part.is(Items.WATER_BUCKET) && Measure.contents(part).getAmount() == 250, "it holds 250 mB, got " + part);
        h.assertTrue(handler(h, part).fill(new FluidStack(Fluids.LAVA, 100), FluidAction.SIMULATE) == 0, "no lava in a water bucket");
        IFluidHandlerItem top = handler(h, part);
        h.assertTrue(top.fill(new FluidStack(Fluids.WATER, Measure.FULL), FluidAction.EXECUTE) == 750, "it takes only its room");
        h.assertTrue(!Measure.part(top.getContainer()) && Measure.contents(top.getContainer()).getAmount() == Measure.FULL,
                "topped up, it is whole: " + top.getContainer());
        h.succeed();
    }

    /** A part bucket places no source, fills no recipe slot, and burns for its share. */
    @GameTest(template = "empty")
    public static void aPartBucketIsNoWholeOne(GameTestHelper h) {
        ItemStack part = new ItemStack(Items.WATER_BUCKET);
        part.set(Measure.MB.get(), 500);
        BlockPos rel = new BlockPos(1, 2, 1), at = h.absolutePos(rel);
        boolean placed = ((BucketItem) Items.WATER_BUCKET).emptyContents(null, h.getLevel(), at, null, part);
        h.assertTrue(!placed && h.getLevel().getFluidState(at).isEmpty(), "a part bucket places no source");
        Ingredient water = Ingredient.of(Items.WATER_BUCKET);
        h.assertTrue(!water.test(part) && water.test(new ItemStack(Items.WATER_BUCKET)), "only a whole bucket fills a recipe");
        ItemStack lava = new ItemStack(Items.LAVA_BUCKET);
        lava.set(Measure.MB.get(), 500);
        int whole = new ItemStack(Items.LAVA_BUCKET).getBurnTime(RecipeType.SMELTING), half = lava.getBurnTime(RecipeType.SMELTING);
        h.assertTrue(whole > 0 && half == whole / 2, "half a bucket of lava burns half as long: " + half + " of " + whole);
        h.succeed();
    }

    /** The cauldron's thirds: a bucket poured a third at a time reads 1000, 667, 333, 0. */
    @GameTest(template = "empty")
    public static void thirdsOfABucket(GameTestHelper h) {
        h.assertTrue(Measure.rest(1000, 3, 1) == 667 && Measure.rest(667, 3, 1) == 333 && Measure.rest(333, 3, 1) == 0,
                "thirds step 1000, 667, 333, 0");
        h.assertTrue(Measure.parts(333, 3) == 1 && Measure.parts(332, 3) == 0 && Measure.parts(1000, 3) == 3,
                "a rounded third counts, less doesn't");
        h.assertTrue(Measure.rest(400, 3, 1) == 0 && Measure.parts(250, 4) == 1, "off-grid mB goes with the last part");
        h.succeed();
    }

    /** With Meadow in, its wooden bucket measures as the iron one does, and empties to a wooden bucket. */
    @GameTest(template = "empty")
    public static void aWoodenBucketMeasures(GameTestHelper h) {
        Item wooden = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("meadow:wooden_water_bucket")).orElse(null);
        if (wooden == null) {
            h.succeed();
            return;
        }
        IFluidHandlerItem b = handler(h, new ItemStack(wooden));
        b.drain(500, FluidAction.EXECUTE);
        h.assertTrue(b.getContainer().is(wooden) && Measure.contents(b.getContainer()).getAmount() == 500,
                "a wooden bucket keeps 500 mB, got " + b.getContainer());
        b.drain(500, FluidAction.EXECUTE);
        h.assertTrue(BuiltInRegistries.ITEM.getKey(b.getContainer().getItem()).toString().equals("meadow:wooden_bucket"),
                "emptied, it is a wooden bucket, got " + b.getContainer());
        h.succeed();
    }

    private static IFluidHandlerItem handler(GameTestHelper h, ItemStack stack) {
        IFluidHandlerItem b = stack.getCapability(Capabilities.FluidHandler.ITEM);
        h.assertTrue(b instanceof MeasuredBucket, stack + " has the measuring handler, got " + b);
        return b;
    }
}
