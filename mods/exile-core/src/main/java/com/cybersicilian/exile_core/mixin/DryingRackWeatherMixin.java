package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.campfire.CampWeather;
import com.cybersicilian.exile_core.workshop.DryingRacks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Twilight Forest adds a tick just after updateDryingTime. A zero rate offsets that tick entirely.
 * A finished leather must stay available to the hand and hopper until deliberately hung again. */
@Pseudo
@Mixin(targets = "twilightforest.block.entity.DryingRackBlockEntity")
abstract class DryingRackWeatherMixin extends BlockEntity {
    @Shadow
    protected int dryTime;

    @Shadow protected int totalDryTime;
    @Shadow private ItemStack stack;
    @Shadow protected boolean drying;

    @Unique private double exile$rate = Double.NaN;
    @Unique private boolean exile$finishing;

    private DryingRackWeatherMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    // Only a new hang starts a finish. Rack products in older saves have no flag and remain collectible.
    @Inject(method = "setTheItem", at = @At("HEAD"))
    private void exile$hang(ItemStack next, CallbackInfo ci) {
        exile$finishing = stack.isEmpty() && next.is(Items.LEATHER);
        exile$rate = Double.NaN;
    }

    @Inject(method = "setTheItem", at = @At("RETURN"))
    private void exile$ready(ItemStack next, CallbackInfo ci) {
        if (next.is(Items.LEATHER) && !exile$finishing && drying) {
            drying = false;
            setChanged();
        }
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void exile$saveFinish(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo ci) {
        if (exile$finishing) tag.putBoolean(DryingRacks.FINISHING, true);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void exile$loadFinish(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo ci) {
        exile$finishing = tag.getBoolean(DryingRacks.FINISHING) && stack.is(Items.LEATHER);
        exile$rate = Double.NaN;
        if (stack.is(Items.LEATHER) && !tag.contains("drying")) drying = exile$finishing;
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void exile$keepLeather(Level level, BlockPos pos, BlockState state, @Coerce Object entity, CallbackInfo ci) {
        DryingRackWeatherMixin rack = (DryingRackWeatherMixin) entity;
        if (!rack.exile$finishing && rack.stack.is(Items.LEATHER)) ci.cancel();
    }

    @Inject(method = "updateDryingTime", at = @At("TAIL"))
    private void exile$weather(boolean active, CallbackInfo ci) {
        if (!active || level == null || level.isClientSide()) return;
        // A weather change during the last second must not let leather or timber finish in wet air.
        boolean lastStep = (exile$finishing || DryingRacks.curing(stack)) && exile$rate > 0
                && totalDryTime - dryTime <= com.cybersicilian.exile.rules.CampRules.MAX_RATE;
        if (lastStep || Double.isNaN(exile$rate) || Math.floorMod(level.getGameTime() + worldPosition.asLong(), 20L) == 0) {
            exile$rate = DryingRacks.rate(level, worldPosition, stack);
        }
        dryTime += CampWeather.extraTicks(exile$rate, level.random);
    }
}
