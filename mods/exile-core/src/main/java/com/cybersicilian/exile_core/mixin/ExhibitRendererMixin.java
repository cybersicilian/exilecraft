package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.CuratedFrames;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemFrameRenderer.class)
abstract class ExhibitRendererMixin {
    @ModifyReturnValue(method = "getLightVal", at = @At("RETURN"))
    private int exile$light(int light, ItemFrame frame, int glow, int regular) {
        return CuratedFrames.light(frame,light);
    }

    @ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/decoration/ItemFrame;)Z", at = @At("RETURN"))
    private boolean exile$readable(boolean original, ItemFrame frame) {
        var mc = Minecraft.getInstance();
        return original || Minecraft.renderNames() && frame.isCustomNameVisible() && frame.hasCustomName()
                && mc.crosshairPickEntity == frame && mc.player != null && mc.player.distanceToSqr(frame) <= 64;
    }

    @ModifyExpressionValue(method = "renderNameTag", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
    private Component exile$readCard(Component name, @Local(argsOnly = true) ItemFrame frame) {
        return frame.isCustomNameVisible() && frame.hasCustomName() ? frame.getCustomName() : name;
    }
}
