package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.compat.bees.BeeRooms;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A bee's temperature where it stands is its room's, when it is in one ({@link BeeRooms}, #751). Pseudo: skipped without Complicated Bees. */
@Pseudo
@Mixin(targets = "com.accbdd.complicated_bees.bees.gene.enums.EnumTemperature")
abstract class BeeRoomTemperatureMixin {
    @Inject(method = "getFromPosition", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$room(Level level, BlockPos pos, CallbackInfoReturnable<Object> cir) {
        Object room = BeeRooms.temperature(level, pos);
        if (room != null) cir.setReturnValue(room);
    }
}
