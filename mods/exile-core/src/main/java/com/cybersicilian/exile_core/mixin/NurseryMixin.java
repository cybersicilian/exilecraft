package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.GroveCare;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.dtteam.dynamictrees.tree.species.Species", remap = false)
abstract class NurseryMixin {
    @Inject(method = "biomeSuitability", at = @At("HEAD"), cancellable = true)
    private void exile$bed(Level level, BlockPos root, CallbackInfoReturnable<Float> result) {
        if (level instanceof ServerLevel server && GroveCare.nursery(server, root)) result.setReturnValue(1f);
    }
}
