package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.StationStock;
import com.simibubi.create.content.trains.station.StationBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = StationBlockEntity.class, remap = false)
abstract class FreightStockMixin {
    @Inject(method = "tick", at = @At("TAIL"), require = 1)
    private void exile$stock(CallbackInfo ci) {
        StationStock.supply((StationBlockEntity) (Object) this);
    }
}
