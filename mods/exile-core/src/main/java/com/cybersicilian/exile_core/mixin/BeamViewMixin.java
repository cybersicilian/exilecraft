package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.SureFooting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class BeamViewMixin {
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void exile$steadyView(CallbackInfo ci) {
        if (Minecraft.getInstance().getCameraEntity() instanceof Player p && p.onGround()
                && !p.isPassenger() && Characters.has(p, "beam_walker")
                && (SureFooting.beam(p.getBlockStateOn()) || p.getInBlockState().is(Blocks.SCAFFOLDING))) ci.cancel();
    }
}
