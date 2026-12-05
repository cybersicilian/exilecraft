package com.cybersicilian.exile_core.mixin.prep;

import com.cybersicilian.exile_core.client.prep.PrepPanel;
import com.cybersicilian.exile_core.world.prep.PrepLifecycle;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The world-making panel (PrepPanel) in place of vanilla's chunk square and spawn percentage, which counted only the
 * last ten seconds of the wait. The background (Seamless Loading Screen's) and anything other mods draw stay. The
 * screen's spawn count feeds the spawn stage, which the server can't see on its own.
 */
@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingScreenPrepMixin extends Screen {
    @Shadow @Final private StoringChunkProgressListener progressListener;

    protected LevelLoadingScreenPrepMixin(Component title) {
        super(title);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/LevelLoadingScreen;"
            + "renderChunks(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/server/level/progress/StoringChunkProgressListener;IIII)V"))
    private void exile$chunks(GuiGraphics g, StoringChunkProgressListener listener, int x, int y, int size, int gap, Operation<Void> original) {
        if (!PrepPanel.showing()) {
            original.call(g, listener, x, y, size, gap);
        }
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;"
            + "drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private void exile$percent(GuiGraphics g, Font font, Component text, int x, int y, int color, Operation<Void> original) {
        if (!PrepPanel.showing()) {
            original.call(g, font, text, x, y, color);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void exile$panel(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (PrepPanel.showing()) {
            PrepLifecycle.SPAWN.progress(progressListener.getProgress(), 100);
            PrepPanel.render(g, font, width, height);
        }
    }
}
