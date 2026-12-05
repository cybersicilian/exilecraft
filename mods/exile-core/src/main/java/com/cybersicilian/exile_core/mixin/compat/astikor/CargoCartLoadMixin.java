package com.cybersicilian.exile_core.mixin.compat.astikor;

import com.cybersicilian.exile_core.compat.astikor.CargoHolds;
import com.cybersicilian.exile_core.compat.astikor.CartLoad;
import com.jusipat.astikorcartsredux.entity.AbstractCargoCart;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Goods carts weigh their hold on every change ({@link CargoHolds#weigh}) and sync the share loaded, for the pile the
 * renderer draws; automation puts in only what the open slots and the weight allow.
 */
@Mixin(value = AbstractCargoCart.class, remap = false)
abstract class CargoCartLoadMixin implements CartLoad {
    @Unique
    private static final EntityDataAccessor<Float> EXILE_LOAD = SynchedEntityData.defineId(AbstractCargoCart.class, EntityDataSerializers.FLOAT);

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void exile$defineLoad(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(EXILE_LOAD, 0.0F);
    }

    @Inject(method = "onContentsChanged", at = @At("TAIL"))
    private void exile$weigh(int slot, CallbackInfo ci) {
        CargoHolds.weigh((AbstractCargoCart) (Object) this);
    }

    @Override
    public float exile$load() {
        return ((Entity) (Object) this).getEntityData().get(EXILE_LOAD);
    }

    @Override
    public void exile$setLoad(float share) {
        ((Entity) (Object) this).getEntityData().set(EXILE_LOAD, share);
    }

    /** {@link net.minecraft.world.Container#canPlaceItem}: hoppers and item handlers ask this. */
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return CargoHolds.canPlace((AbstractCargoCart) (Object) this, slot, stack);
    }
}
