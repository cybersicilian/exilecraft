package com.cybersicilian.exile.compat.mixin.witherreincarnated;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.entity.EntityTypeTest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Wither Reincarnated gives every pathfinding mob, butterflies included, a goal to flee withers, and the goal searches
 * 64 blocks round the mob for one about every other tick (2% of the integrated server's tick in the 30 Nov run, and
 * most of what was charged to Sable and Bok's Butterflies). It now asks only while the level holds a wither, which is
 * checked once a second per level; a wither that appears is fled from at most a second later (FPS pass, 4 Dec).
 */
@Pseudo
@Mixin(targets = "com.alexander.witherreincarnated.events.ModifyAIEvent$5", remap = false)
public abstract class AvoidWitherGateMixin {
    /** Per level: the game time it was last looked over and whether it held a wither then. Server thread only. */
    @Unique
    private static final Map<ServerLevel, long[]> exile_compat$withers = new WeakHashMap<>();

    @Inject(method = "canUse()Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_compat$onlyWithWithers(CallbackInfoReturnable<Boolean> cir) {
        Mob mob = ((AvoidEntityGoalAccess) (Object) this).exile_compat$mob();
        if (mob.level() instanceof ServerLevel level && !exile_compat$any(level)) cir.setReturnValue(false);
    }

    @Unique
    private static boolean exile_compat$any(ServerLevel level) {
        long[] seen = exile_compat$withers.computeIfAbsent(level, l -> new long[]{Long.MIN_VALUE, 0});
        long now = level.getGameTime();
        if (now - seen[0] >= 20 || now < seen[0]) {
            seen[0] = now;
            seen[1] = level.getEntities(EntityTypeTest.forClass(WitherBoss.class), w -> true).isEmpty() ? 0 : 1;
        }
        return seen[1] != 0;
    }
}
