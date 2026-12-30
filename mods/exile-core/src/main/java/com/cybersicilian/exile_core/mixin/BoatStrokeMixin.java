package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.SkillStats;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.HelmPerks;
import net.minecraft.tags.BlockTags;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Constant;

/** A boat calls controlBoat on its steering client after applying surface friction. */
@Mixin(Boat.class)
abstract class BoatStrokeMixin {
    @Shadow private float deltaRotation;
    @Shadow private float invFriction;
    @Shadow private Boat.Status status;
    @Unique private boolean exile$carve;

    @Inject(method = "controlBoat", at = @At("HEAD"), cancellable = true)
    private void exile$helm(CallbackInfo ci) {
        Boat boat = (Boat)(Object)this;
        exile$carve = false;
        if (FightSync.clientHas(HelmPerks.BRAKE + boat.getUUID())) {
            deltaRotation = 0;
            boat.setDeltaMovement(0,boat.getDeltaMovement().y,0);
            boat.setPaddleState(false,false);
            ci.cancel();
            return;
        }
        if (status == Boat.Status.ON_LAND && invFriction > 0 && FightSync.clientHas(HelmPerks.ICE_RUN)
                && boat.level().getBlockState(boat.blockPosition().below()).is(BlockTags.ICE)) {
            deltaRotation *= .9f / invFriction;
            exile$carve = true;
        }
    }

    @Inject(method = "controlBoat", at = @At("TAIL"))
    private void exile$carveOnIce(CallbackInfo ci) {
        if (exile$carve) HelmPerks.carveIce((Boat)(Object)this);
    }

    @ModifyConstant(method = "controlBoat", constant = @Constant(floatValue = 0.04F), require = 1)
    private float exile$stroke(float base) {
        Boat boat = (Boat) (Object) this;
        return base * (float) (1 + SkillStats.predicted(boat.getControllingPassenger(), "helm.boat_ship_speed"));
    }
}
