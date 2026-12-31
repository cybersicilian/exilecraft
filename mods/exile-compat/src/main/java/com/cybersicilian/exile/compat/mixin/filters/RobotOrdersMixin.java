package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.minetorio.DepotEnd;
import com.projectreddog.minetorio.logistics.RoboportBlockEntity;
import com.projectreddog.minetorio.storage.ChestBlockEntity;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.logistics.LogisticNetworks", remap = false)
public abstract class RobotOrdersMixin {
    // After the union of overlapping roboports, including cached scans. A local scan can miss remote providers.
    @Inject(method = "chests", at = @At("RETURN"))
    private static void exile$orders(ServerLevel level, RoboportBlockEntity port,
                                     CallbackInfoReturnable<List<ChestBlockEntity>> result) {
        DepotEnd.resolveOrders(level, result.getReturnValue());
    }
}
