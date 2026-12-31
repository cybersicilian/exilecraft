package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.ScheduleAuthor;
import com.simibubi.create.content.trains.schedule.Schedule;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Carry the signature through item, train, world save and returned schedule. */
@Mixin(value = Schedule.class, remap = false)
abstract class ScheduleMixin implements ScheduleAuthor {
    @Unique private UUID exile$author;
    @Unique private boolean exile$milk;

    @Override
    public boolean exile$milkRun() { return exile$milk; }

    @Override
    public UUID exile$writer() {
        return exile$author;
    }

    @Inject(method = "fromTag", at = @At("RETURN"), require = 1)
    private static void exile$read(HolderLookup.Provider lookup, CompoundTag tag, CallbackInfoReturnable<Schedule> cir) {
        if (tag.hasUUID("ExileAuthor") && cir.getReturnValue() != null) {
            var route = (ScheduleMixin) (Object) cir.getReturnValue();
            route.exile$author = tag.getUUID("ExileAuthor");
            route.exile$milk = tag.getBoolean("ExileMilkRun");
        }
    }

    @Inject(method = "write", at = @At("RETURN"), require = 1)
    private void exile$save(HolderLookup.Provider lookup, CallbackInfoReturnable<CompoundTag> cir) {
        if (exile$author != null) cir.getReturnValue().putUUID("ExileAuthor", exile$author);
        if (exile$milk) cir.getReturnValue().putBoolean("ExileMilkRun", true);
    }
}
