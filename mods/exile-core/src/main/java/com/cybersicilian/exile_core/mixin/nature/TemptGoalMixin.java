package com.cybersicilian.exile_core.mixin.nature;

import com.cybersicilian.exile_core.bestiary.Diet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A creature that comes to the food you hold has told you what it likes. */
@Mixin(TemptGoal.class)
public abstract class TemptGoalMixin {
    @Shadow @Final protected PathfinderMob mob;
    @Shadow protected Player player;

    @Inject(method = "start", at = @At("HEAD"))
    private void exile$learnFood(CallbackInfo ci) {
        if (!(player instanceof ServerPlayer p)) return;
        Diet.offer(p, mob, p.getMainHandItem());
        Diet.offer(p, mob, p.getOffhandItem());
    }
}
