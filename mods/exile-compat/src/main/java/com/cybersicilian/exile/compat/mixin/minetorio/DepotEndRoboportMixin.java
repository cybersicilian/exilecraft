package com.cybersicilian.exile.compat.mixin.minetorio;

import com.cybersicilian.exile.compat.minetorio.DepotEnds;
import com.projectreddog.minetorio.logistics.RoboportBlockEntity;
import com.projectreddog.minetorio.storage.ChestBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A roboport's chests in range also hold the Create depots and weighted ejectors in the same area (its bounds widened
 * by 25), as {@link com.cybersicilian.exile.compat.minetorio.DepotEnd}s (#2369, #3399). MineTorio's network cache,
 * requests, deliveries and active-provider sweep all read this list, so depots join every one of them.
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.logistics.RoboportBlockEntity", remap = false)
public abstract class DepotEndRoboportMixin {
    @Inject(method = "chestsInRange", remap = false, cancellable = true, at = @At("RETURN"))
    private void exile_compat$depotEnds(ServerLevel server, CallbackInfoReturnable<List<ChestBlockEntity>> cir) {
        List<ChestBlockEntity> depots = DepotEnds.inArea(server, ((RoboportBlockEntity) (Object) this).bounds().inflatedBy(25));
        if (depots.isEmpty()) return;
        List<ChestBlockEntity> all = new ArrayList<>(cir.getReturnValue());
        all.addAll(depots);
        cir.setReturnValue(all);
    }
}
