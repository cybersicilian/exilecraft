package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.measure.Measure;
import com.cybersicilian.exile_core.measure.Measures;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;

/**
 * The cauldron's buckets, by measure ({@link Measure}): the pot counts plain water in thirds of a bucket, so a bucket
 * pours only the thirds it has room for and keeps the rest (a full bucket into a pot two thirds full comes back
 * holding 667 mB), and an empty bucket draws every third there is (two thirds give a bucket of 667 mB). Any bucket
 * kind that holds water does (iron, wooden). A brew base other than water takes a whole bucket.
 */
final class CauldronBuckets {
    /** Thirds of a bucket: the cauldron's measure. */
    private static final int THIRDS = AlchemistCauldronBlockEntity.WATER_FULL;

    private CauldronBuckets() {}

    /** The held container holds water: the click is the cauldron's, on the client too. */
    static boolean water(ItemStack stack) { return Measure.holds(stack, Fluids.WATER); }

    /** Pours water from the held bucket into an empty pot or plain water, as many thirds as fit; false when none. */
    static boolean pour(ItemStack stack, AlchemistCauldronBlockEntity be, ServerPlayer player, InteractionHand hand,
                        Level level, BlockPos pos) {
        if (!water(stack) || (be.hasLiquid() && !be.plainWater())) return false;
        AlchemyTables.MapEntry water = AlchemyTables.map("water");
        if (water == null) return false;
        int room = THIRDS - (be.hasLiquid() ? be.waterLevels() : 0);
        int thirds = Measures.pourParts(player, hand, Fluids.WATER, THIRDS, room);
        if (thirds <= 0) return false;
        for (int i = 0; i < thirds; i++) be.pourWater(water, player);
        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1f, 1f);
        return true;
    }

    /** An empty bucket draws all the plain water's thirds; false when it can't. */
    static boolean draw(AlchemistCauldronBlockEntity be, ServerPlayer player, InteractionHand hand, Level level, BlockPos pos) {
        if (Measure.part(player.getItemInHand(hand)) || !be.plainWater()) return false;
        int thirds = Measures.drawParts(player, hand, Fluids.WATER, THIRDS, be.waterLevels());
        if (thirds <= 0) return false;
        for (int i = 0; i < thirds; i++) be.drawWater();
        level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1f, 1f);
        return true;
    }
}
