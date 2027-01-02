package com.cybersicilian.exile_core.mixin.compat.superbwarfare;

import com.cybersicilian.exile_core.skills.Piloting;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Apply the seated pilot's efficiency to engine draw, before the native storage extracts energy. */
@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity", remap = false)
abstract class PilotEnergyMixin {
    @Shadow public abstract int getEnergy();
    @Shadow public abstract int getMaxEnergy();

    @ModifyVariable(method = "consumeEnergy(I)V", at = @At("HEAD"), argsOnly = true, require = 1)
    private int exile$flightDraw(int cost) {
        Entity craft = (Entity) (Object) this;
        return craft.level().isClientSide || !Piloting.aircraft(craft)
                ? cost : Piloting.draw(craft, cost, getEnergy(), getMaxEnergy());
    }
}
