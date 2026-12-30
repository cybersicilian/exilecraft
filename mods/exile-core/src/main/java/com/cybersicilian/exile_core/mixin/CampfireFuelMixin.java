package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.campfire.CampfireFuel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Campfires burn down (Design tab, By hand: Fire): a fuel store on vanilla's campfire block entity, saved with it,
 * sent in its update tag for the flames, spent on the lit server tick and reset on the unlit one. It also keeps when
 * the fire was doused (for the steam) and moves a fire put out some other way to its out or doused stage. The rules are in
 * {@link CampfireFuel}.
 */
@Mixin(CampfireBlockEntity.class)
abstract class CampfireFuelMixin implements CampfireFuel {
    @Unique private int exile$fuel;
    @Unique private boolean exile$burning;
    @Unique private boolean exile$vented;

    @Override public boolean exile$vented() { return exile$vented; }
    @Override public void exile$setVented(boolean value) { exile$vented = value; }
    @Unique private long exile$dousedAt;

    @Override public int exile$fuel() { return exile$fuel; }
    @Override public void exile$setFuel(int fuel) { exile$fuel = Math.max(0, fuel); }
    @Override public boolean exile$burning() { return exile$burning; }
    @Override public void exile$setBurning(boolean burning) { exile$burning = burning; }
    @Override public long exile$dousedAt() { return exile$dousedAt; }
    @Override public void exile$setDousedAt(long gameTime) { exile$dousedAt = gameTime; }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void exile$save(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        tag.putInt("exile_fuel", exile$fuel);
        tag.putBoolean("exile_burning", exile$burning);
        tag.putBoolean("exile_vented", exile$vented);
        tag.putLong("exile_doused_at", exile$dousedAt);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void exile$load(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        exile$fuel = Math.max(0, tag.getInt("exile_fuel"));
        exile$burning = tag.getBoolean("exile_burning");
        exile$vented = tag.getBoolean("exile_vented");
        exile$dousedAt = tag.getLong("exile_doused_at");
    }

    @Inject(method = "getUpdateTag", at = @At("RETURN"))
    private void exile$updateTag(HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> ci) {
        CompoundTag tag = ci.getReturnValue();
        if (tag != null) {
            tag.putInt("exile_fuel", exile$fuel);
            tag.putBoolean("exile_burning", exile$burning);
            tag.putBoolean("exile_vented", exile$vented);
            tag.putLong("exile_doused_at", exile$dousedAt);
        }
    }

    @Inject(method = "cookTick", at = @At("HEAD"), cancellable = true)
    private static void exile$burn(Level level, BlockPos pos, BlockState state, CampfireBlockEntity campfire, CallbackInfo ci) {
        if (level.isClientSide()) return;
        if (CampfireFuel.burnTick(level, pos, state, campfire)) ci.cancel();
    }

    @Inject(method = "cooldownTick", at = @At("HEAD"))
    private static void exile$cold(Level level, BlockPos pos, BlockState state, CampfireBlockEntity campfire, CallbackInfo ci) {
        CampfireFuel f = CampfireFuel.of(campfire);
        if (f.exile$burning()) {
            f.exile$setBurning(false);
            campfire.setChanged();
        }
        if (f.exile$vented() && level instanceof net.minecraft.server.level.ServerLevel server
                && !com.cybersicilian.exile_core.skills.BuiltWork.draws(server,pos)) {
            f.exile$setVented(false);
            if (!level.isClientSide()) CampfireFuel.sync(level, pos, state);
        }
        if (!level.isClientSide()) CampfireFuel.coldTick(level, pos, state, campfire);
    }
}
