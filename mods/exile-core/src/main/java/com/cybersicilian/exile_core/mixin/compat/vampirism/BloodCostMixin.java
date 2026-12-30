package com.cybersicilian.exile_core.mixin.compat.vampirism;

import com.cybersicilian.exile_core.skills.Overachiever;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Vampirism keeps its own thirst. The one-argument overload delegates here. */
@Pseudo
@Mixin(targets = "de.teamlapen.vampirism.entity.player.vampire.BloodStats", remap = false)
abstract class BloodCostMixin {
    @Shadow @Final private Player player;

    @ModifyVariable(method = "addExhaustion(FZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float exile$trainingCost(float cost) {
        return cost > 0 && player instanceof ServerPlayer p ? (float) (cost * Overachiever.appetite(p)) : cost;
    }
}
