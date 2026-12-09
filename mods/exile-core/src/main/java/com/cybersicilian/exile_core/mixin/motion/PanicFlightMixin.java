package com.cybersicilian.exile_core.mixin.motion;

import com.cybersicilian.exile.rules.wild.Herd;
import com.cybersicilian.exile_core.motion.NaturalMotion;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Flight, not blind panic (#2722): a frightened animal runs up to {@link Herd#FLEE_RADIUS} blocks away from what
 * frightened it, not to any spot within five (vanilla's, often toward the attacker), and an animal whose kin was struck
 * near by takes fright too ({@link NaturalMotion#alarmed}), without turning on the attacker. A burning animal still
 * looks for water first, as vanilla has it.
 */
@Mixin(PanicGoal.class)
public abstract class PanicFlightMixin {
    @Shadow @Final protected PathfinderMob mob;
    @Shadow protected double posX;
    @Shadow protected double posY;
    @Shadow protected double posZ;

    @Inject(method = "shouldPanic", at = @At("RETURN"), cancellable = true)
    private void exile$alarmed(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && NaturalMotion.alarmed(mob)) cir.setReturnValue(true);
    }

    @Inject(method = "findRandomPosition", at = @At("HEAD"), cancellable = true)
    private void exile$away(CallbackInfoReturnable<Boolean> cir) {
        if (NaturalMotion.ownGait(mob)) return;
        Vec3 threat = NaturalMotion.threat(mob);
        if (threat == null) return;
        Vec3 to = DefaultRandomPos.getPosAway(mob, Herd.FLEE_RADIUS, 7, threat);
        if (to == null) return;
        posX = to.x;
        posY = to.y;
        posZ = to.z;
        cir.setReturnValue(true);
    }
}
