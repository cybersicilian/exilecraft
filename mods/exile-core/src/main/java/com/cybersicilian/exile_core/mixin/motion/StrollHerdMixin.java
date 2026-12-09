package com.cybersicilian.exile_core.mixin.motion;

import java.util.List;

import com.cybersicilian.exile.rules.wild.Herd;
import com.cybersicilian.exile_core.motion.NaturalMotion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Wild animals keep a herd and keep hours (#2722, {@link Herd}): outside its waking hours (by its own local sun) an
 * animal mostly stands and rests; awake, one that has drifted from its kin strolls back toward them, and one among
 * them grazes on short steps. Pets, leashed animals and monsters stroll as vanilla has them. Both happen where vanilla
 * has already decided to stroll, so they cost nothing on the ticks it doesn't.
 */
@Mixin(RandomStrollGoal.class)
public abstract class StrollHerdMixin {
    @Shadow @Final protected PathfinderMob mob;
    @Shadow protected boolean forceTrigger;

    @Inject(method = "canUse", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/RandomStrollGoal;getPosition()Lnet/minecraft/world/phys/Vec3;"))
    private void exile$rest(CallbackInfoReturnable<Boolean> cir) {
        if (forceTrigger || !NaturalMotion.herds(mob) || !NaturalMotion.resting(mob)) return;
        if (!Herd.stirs(mob.getRandom().nextInt(Herd.RESTLESS))) cir.setReturnValue(false);
    }

    @ModifyVariable(method = "canUse", at = @At("STORE"), ordinal = 0)
    private Vec3 exile$herd(Vec3 chosen) {
        if (chosen == null || forceTrigger || !NaturalMotion.herds(mob)) return chosen;
        List<? extends Entity> kin = NaturalMotion.kin(mob);
        if (kin.isEmpty()) return chosen;
        Vec3 middle = Vec3.ZERO;
        for (Entity e : kin) middle = middle.add(e.position());
        middle = middle.scale(1.0 / kin.size());
        int step = Herd.step(kin.size());
        Vec3 instead = Herd.drifted(mob.position().distanceTo(middle), kin.size())
                ? LandRandomPos.getPosTowards(mob, step, 7, middle)
                : chosen.distanceTo(mob.position()) > step ? LandRandomPos.getPos(mob, step, 7) : null;
        return instead != null ? instead : chosen;
    }
}
