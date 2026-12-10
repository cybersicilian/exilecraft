package com.cybersicilian.exile_core.mixin.compat.dynamictrees;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile_core.soil.SoilAcidRain;
import com.cybersicilian.exile_core.soil.SoilFertility;
import com.cybersicilian.exile_core.soil.SoilTable;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dynamic Trees' rooty soil reads and drains the same N-P-K as a field (#2501, {@link SoilFertility}): its fertility
 * (0 to 15) is never more than its nutrients allow against a tree's demand ({@link SoilTable#treeDemand}), and each
 * time a growing tree spends a unit of fertility it draws that demand from the soil. Rooty soil is in the soil table
 * by {@code #dynamictrees:rooty_soil}. Its tree follows the same growth slope as a crop (#2633, {@link
 * SoilNutrients#growthOdds}): DT rolls each random tick for growth, and below the soil's comfort level that roll goes
 * ahead only at the soil's odds, so a worn soil slows its tree gradually; the fertility cap stays for a spent soil,
 * which stops it. Checked against dynamictrees-neoforge-1.21.1-1.7.2 ({@code SoilBlock.getFertility(
 * BlockState, BlockGetter, BlockPos)}, {@code setFertility(Level, BlockPos, int)}, {@code randomTick(BlockState,
 * ServerLevel, BlockPos, RandomSource)}, property {@code fertility}). Only
 * vanilla types are named; applied with Dynamic Trees. {@code require = 0}: a DT change leaves rooty soil as it ships.
 */
@Pseudo
@Mixin(targets = "com.dtteam.dynamictrees.block.soil.SoilBlock", remap = false)
public abstract class RootySoilNutrientsMixin {
    @ModifyReturnValue(method = "getFertility(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I",
            at = @At("RETURN"), require = 0)
    private int exile$nutrientCap(int fertility, @Local(argsOnly = true) BlockGetter getter, @Local(argsOnly = true) BlockPos pos) {
        if (!(getter instanceof ServerLevel level) || fertility <= 0) return fertility;
        return SoilFertility.nutrients(level, pos)
                .map(n -> Math.min(fertility, (int) Math.floor(n.growthFactor(SoilTable.INSTANCE.treeDemand()) * 15)))
                .orElse(fertility);
    }

    /** The growth slope (#2633): below comfort, a random tick's growth goes ahead only at the soil's odds. */
    @Inject(method = "randomTick(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$slope(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        SoilAcidRain.rained(level, pos, true); // sulphurous rain through the canopy leaches it too (#2641)
        double odds = SoilFertility.odds(level, pos, SoilTable.INSTANCE.treeDemand());
        if (odds < 1 && random.nextDouble() >= odds) ci.cancel();
    }

    @Inject(method = "setFertility(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;I)V", at = @At("HEAD"), require = 0)
    private void exile$drain(Level level, BlockPos pos, int fertility, CallbackInfo ci) {
        if (!(level instanceof ServerLevel server)) return;
        int was = exile$raw(level.getBlockState(pos));
        if (was >= 0 && fertility < was) {
            SoilNutrients demand = SoilTable.INSTANCE.treeDemand();
            SoilFertility.draw(server, pos, demand);   // one unit spent: one draw, however far the stored value jumps
        }
    }

    /** The block's own fertility property, unread through the cap; -1 when it has none. */
    @Unique
    private static int exile$raw(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty i && p.getName().equals("fertility")) return state.getValue(i);
        }
        return -1;
    }
}
