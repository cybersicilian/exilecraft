package com.cybersicilian.exile_core.mixin.motion;

import com.cybersicilian.exile.rules.motion.Gait;
import com.cybersicilian.exile_core.motion.NaturalMotion;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A walker's gait (#2722): it turns at its body's rate instead of vanilla's 90 degrees a tick, slows into a turn by
 * how far it faces from its way, gathers and sheds pace over a few ticks, and eases down as it arrives
 * ({@link Gait}). Reaches every mob whose move control is vanilla's or calls it; a mob in {@code #exile_core:own_gait}
 * keeps vanilla's.
 */
@Mixin(MoveControl.class)
public abstract class MoveControlGaitMixin {
    @Shadow @Final protected Mob mob;
    @Shadow protected double wantedX;
    @Shadow protected double wantedZ;

    /** The share of full speed the mob walks at now, and whether it walked this tick. */
    @Unique private double exile$pace;
    @Unique private boolean exile$walked;

    @Inject(method = "tick", at = @At("HEAD"))
    private void exile$begin(CallbackInfo ci) {
        exile$walked = false;
    }

    /** No walk this tick: pace falls away, so the next start gathers it again. */
    @Inject(method = "tick", at = @At("RETURN"))
    private void exile$idle(CallbackInfo ci) {
        if (!exile$walked) exile$pace = Gait.ease(exile$pace, 0);
    }

    @ModifyArg(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/control/MoveControl;rotlerp(FFF)F"), index = 2)
    private float exile$turn(float vanilla) {
        if (NaturalMotion.ownGait(mob)) return vanilla;
        return Gait.turnRate(mob.getBbWidth(), NaturalMotion.chasing(mob));
    }

    /** The second {@code setSpeed} in {@code tick} is the walk toward the wanted place (the first strafes, the third jumps). */
    @ModifyArg(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Mob;setSpeed(F)V", ordinal = 1))
    private float exile$pace(float full) {
        if (NaturalMotion.ownGait(mob)) return full;
        exile$walked = true;
        boolean chasing = NaturalMotion.chasing(mob);
        double way = Math.toDegrees(Math.atan2(wantedZ - mob.getZ(), wantedX - mob.getX())) - 90.0;
        double wanted = Gait.heading(way - mob.getYRot(), chasing) * Gait.arrival(NaturalMotion.remaining(mob));
        exile$pace = Gait.ease(exile$pace, wanted);
        return (float) (full * exile$pace);
    }
}
