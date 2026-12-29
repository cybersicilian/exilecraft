package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.SkillStats;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Constant;

/** The rider simulates rowing. Scale forward thrust, never accumulated velocity, turning or drifting. */
@Mixin(Boat.class)
abstract class BoatStrokeMixin {
    @ModifyConstant(method = "controlBoat", constant = @Constant(floatValue = 0.04F), require = 1)
    private float exile$stroke(float base) {
        Boat boat = (Boat) (Object) this;
        return base * (float) (1 + SkillStats.predicted(boat.getControllingPassenger(), "helm.boat_ship_speed"));
    }
}
