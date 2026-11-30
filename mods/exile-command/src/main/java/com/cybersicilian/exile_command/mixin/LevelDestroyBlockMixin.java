package com.cybersicilian.exile_command.mixin;

import com.cybersicilian.exile_command.role.DamageHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mob destroying a block (a breacher, a wither, a zombie through a door) is recorded before the block goes. */
@Mixin(Level.class)
public abstract class LevelDestroyBlockMixin {
    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z", at = @At("HEAD"))
    private void exile_command$record(BlockPos pos, boolean drop, Entity by, int recursionLeft,
                                      CallbackInfoReturnable<Boolean> cir) {
        if (by != null) DamageHooks.mobRemoves((Level) (Object) this, pos, by);
    }
}
