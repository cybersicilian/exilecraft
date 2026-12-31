package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ExileCompat;
import com.cybersicilian.exile_core.measure.Measure;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1082, #1246: a base's bucket fills an empty cauldron with its map, and the bucket comes back; brine is a real fluid.
 * Water buckets pour and draw by measure (thirds of a bucket, {@link CauldronBuckets}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AlchemyBaseFillGameTest {
    private AlchemyBaseFillGameTest() {}

    @GameTest(template = "empty")
    public static void aMilkBucketFillsTheMilkMap(GameTestHelper h) { fills(h, new ItemStack(Items.MILK_BUCKET), "milk"); }

    /** #1246: Core's brine bucket fills the brine map. */
    @GameTest(template = "empty")
    public static void aBrineBucketFillsTheBrineMap(GameTestHelper h) { fills(h, new ItemStack(Brine.BUCKET.get()), "brine"); }

    /** #1246: brine moves like any fluid: its bucket empties into a tank as 1000 mB, and a bucket fills back from it. */
    @GameTest(template = "empty")
    public static void brineGoesInAndOutOfABucket(GameTestHelper h) {
        IFluidHandlerItem bucket = new ItemStack(Brine.BUCKET.get()).getCapability(Capabilities.FluidHandler.ITEM);
        h.assertTrue(bucket != null, "the brine bucket has a fluid handler");
        FluidStack out = bucket.drain(FluidType.BUCKET_VOLUME, IFluidHandler.FluidAction.SIMULATE);
        h.assertTrue(out.getFluid() == Brine.SOURCE.get() && out.getAmount() == FluidType.BUCKET_VOLUME, "a bucket holds 1000 mB of brine, got " + out);
        ItemStack back = FluidUtil.getFilledBucket(new FluidStack(Brine.SOURCE.get(), FluidType.BUCKET_VOLUME));
        h.assertTrue(back.is(Brine.BUCKET.get()), "1000 mB of brine fills a bucket of brine, got " + back);
        h.succeed();
    }

    /** #1246: with Create loaded, the mixer stirs water and salt into brine (the recipe loads under its condition). */
    @GameTest(template = "empty")
    public static void theMixerMakesBrine(GameTestHelper h) {
        if (ModList.get().isLoaded(ExileCompat.CREATE)) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mixing/brine");
            h.assertTrue(h.getLevel().getRecipeManager().byKey(id).isPresent(), "the brine mixing recipe is loaded");
        }
        h.succeed();
    }

    /**
     * Ian, 3 Dec 2026: buckets measure. A full bucket into a pot two thirds full pours one third and comes back holding
     * 667 mB; poured again into a pot a third full, it gives its last two; an empty bucket draws the thirds there are.
     */
    @GameTest(template = "empty")
    public static void aBucketPoursOnlyWhatThePotTakes(GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 2, 1), at = h.absolutePos(rel);
        h.setBlock(rel, AlchemyRegistry.CAULDRON.get());
        ServerPlayer p = player(h);
        use(h, p, at, new ItemStack(Items.WATER_BUCKET));
        AlchemistCauldronBlockEntity be = (AlchemistCauldronBlockEntity) h.getLevel().getBlockEntity(at);
        h.assertTrue(be != null && be.plainWater() && be.waterLevels() == 3, "a bucket fills the pot with three thirds");
        h.assertTrue(AlchemistCauldronBlockEntity.isWaterBath(h.getLevel(), at), "filled iron bath");
        var station = at.east();
        h.assertTrue(com.cybersicilian.exile_core.workshop.WorkshopScanner.room(h.getLevel(), station, "smithy")
                .kinds().contains("quench"), "the smithy should see the bath");
        be.drawWater();
        use(h, p, at, new ItemStack(Items.WATER_BUCKET));
        ItemStack held = p.getMainHandItem();
        h.assertTrue(be.waterLevels() == 3, "the pot is full again, at " + be.waterLevels());
        h.assertTrue(held.is(Items.WATER_BUCKET) && Measure.part(held) && Measure.contents(held).getAmount() == 667,
                "the bucket keeps 667 mB, holds " + held + " with " + Measure.contents(held));
        be.drawWater();
        be.drawWater();
        use(h, p, at, held);
        h.assertTrue(be.waterLevels() == 3 && p.getMainHandItem().is(Items.BUCKET), "the part bucket tops the pot up and empties, "
                + be.waterLevels() + " thirds, hand " + p.getMainHandItem());
        be.drawWater();
        use(h, p, at, p.getMainHandItem());
        h.assertFalse(AlchemistCauldronBlockEntity.isWaterBath(h.getLevel(), at), "empty bath");
        h.assertFalse(com.cybersicilian.exile_core.workshop.WorkshopScanner.room(h.getLevel(), station, "smithy")
                .kinds().contains("quench"), "empty iron should not grant a tier");
        h.assertTrue(!be.hasLiquid() && Measure.contents(p.getMainHandItem()).getAmount() == 667,
                "an empty bucket draws two thirds as 667 mB, hand " + p.getMainHandItem());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void lavaCanBeCollectedWithoutMixing(GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 2, 1), at = h.absolutePos(rel);
        h.setBlock(rel, AlchemyRegistry.CAULDRON.get());
        ServerPlayer p = player(h);
        AlchemistCauldronBlockEntity be = (AlchemistCauldronBlockEntity) h.getLevel().getBlockEntity(at);
        h.assertTrue(be.fillLava() && be.hasLava(), "lava fills an empty cauldron");
        h.assertTrue(!be.fillLava() && !be.pourWater(AlchemyTables.map("water"), p), "lava cannot mix with a drip");
        use(h, p, at, new ItemStack(Items.BUCKET));
        h.assertTrue(!be.hasLiquid() && p.getMainHandItem().is(Items.LAVA_BUCKET), "bucket extracts lava");
        h.succeed();
    }

    private static void fills(GameTestHelper h, ItemStack bucket, String map) {
        BlockPos rel = new BlockPos(1, 2, 1), at = h.absolutePos(rel);
        h.setBlock(rel, AlchemyRegistry.CAULDRON.get());
        ServerPlayer p = player(h);
        use(h, p, at, bucket);
        AlchemistCauldronBlockEntity be = (AlchemistCauldronBlockEntity) h.getLevel().getBlockEntity(at);
        h.assertTrue(be != null && map.equals(be.mapId()), bucket + " fills the " + map + " map, got " + (be == null ? null : be.mapId()));
        h.assertTrue(p.getMainHandItem().is(Items.BUCKET), "the empty bucket comes back, the hand holds " + p.getMainHandItem());
        h.succeed();
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("exile_base_fill".getBytes()), "exile_base_fill"));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);   // creative keeps the bucket full
        p.getInventory().clearContent();
        return p;
    }

    /** The player uses {@code stack} on the cauldron at {@code at}, from the main hand. */
    private static void use(GameTestHelper h, ServerPlayer p, BlockPos at, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.getLevel().getBlockState(at).useItemOn(p.getMainHandItem(), h.getLevel(), p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }
}
