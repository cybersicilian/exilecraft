package com.cybersicilian.exile_command.mixin;

import com.cybersicilian.exile_command.role.DamageHooks;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.DoorInteractGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A zombie breaking a door down removes it without an entity; record the door first. */
@Mixin(BreakDoorGoal.class)
public abstract class BreakDoorGoalMixin extends DoorInteractGoal {
    private BreakDoorGoalMixin(Mob mob) {
        super(mob);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private void exile_command$record(CallbackInfo ci) {
        DamageHooks.mobRemoves(mob.level(), doorPos, mob);
        DamageHooks.mobRemoves(mob.level(), doorPos.above(), mob);
    }
}
