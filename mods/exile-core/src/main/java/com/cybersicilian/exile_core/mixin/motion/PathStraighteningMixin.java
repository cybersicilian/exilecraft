package com.cybersicilian.exile_core.mixin.motion;

import com.cybersicilian.exile_core.motion.NaturalMotion;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Walkers cut straight across open ground (#2722): every few ticks a ground path is read a few nodes ahead, and the
 * mob heads for the furthest node it can walk to in a straight line on its own level
 * ({@link NaturalMotion#straight}), instead of stepping block centre to block centre in a zigzag.
 */
@Mixin(PathNavigation.class)
public abstract class PathStraighteningMixin {
    @Shadow @Final protected Mob mob;
    @Shadow @Nullable protected Path path;

    @Shadow
    protected abstract Vec3 getTempMobPos();

    @Inject(method = "followThePath", at = @At("TAIL"))
    private void exile$lookAhead(CallbackInfo ci) {
        Path p = path;
        if (p == null || p.isDone() || !((Object) this instanceof GroundPathNavigation)) return;
        if (mob.tickCount % NaturalMotion.LOOK_EVERY != 0 || NaturalMotion.ownGait(mob)) return;
        int next = p.getNextNodeIndex();
        int last = Math.min(p.getNodeCount() - 1, next + NaturalMotion.AHEAD);
        Vec3 from = getTempMobPos();
        int furthest = next;
        for (int i = next + 1; i <= last && NaturalMotion.straight(mob, from, p, next, i); i++) furthest = i;
        if (furthest > next) p.setNextNodeIndex(furthest);
    }
}
