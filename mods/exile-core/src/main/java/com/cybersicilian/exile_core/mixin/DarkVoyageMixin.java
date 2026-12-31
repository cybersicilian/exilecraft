package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.DarkVoyage;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class DarkVoyageMixin {
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true)
    private void exile$night(Entity entity,Frustum frustum,double x,double y,double z,CallbackInfoReturnable<Boolean> result) {
        if (DarkVoyage.hidden(entity,x,y,z)) result.setReturnValue(false);
    }
}
