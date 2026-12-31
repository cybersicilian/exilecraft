package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.RailFreight;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.trains.graph.DiscoveredPath;
import com.simibubi.create.content.trains.schedule.ScheduleRuntime;
import com.simibubi.create.content.trains.schedule.destination.DestinationInstruction;
import com.simibubi.create.content.trains.station.GlobalStation;
import java.util.ArrayList;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DestinationInstruction.class, remap = false)
abstract class FreightRouteMixin {
    @Inject(method = "start", at = @At(value = "INVOKE", target =
            "Lcom/simibubi/create/content/trains/entity/Navigation;findPathTo(Ljava/util/ArrayList;D)Lcom/simibubi/create/content/trains/graph/DiscoveredPath;"),
            cancellable = true, require = 1)
    private void exile$mail(ScheduleRuntime runtime, Level level, CallbackInfoReturnable<DiscoveredPath> cir,
                            @Local ArrayList<GlobalStation> stations) {
        if (RailFreight.skip(runtime, level.getServer(), stations)) cir.setReturnValue(null);
    }
}
