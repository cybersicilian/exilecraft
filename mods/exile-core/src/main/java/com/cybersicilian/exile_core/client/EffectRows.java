package com.cybersicilian.exile_core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;

/** Vanilla draws positive icons down to y=25 and all others down to y=51. */
public final class EffectRows {
    private EffectRows() {}

    /** First free y with a three-pixel gutter, or zero when no icons are drawn. */
    public static int clearance(Minecraft mc) {
        if (mc.player == null || mc.options.hideGui) return 0;
        if (mc.screen instanceof EffectRenderingInventoryScreen inventory && inventory.canSeeEffects()) return 0;
        int under = 0;
        for (MobEffectInstance e : mc.player.getActiveEffects()) {
            if (!e.showIcon() || !IClientMobEffectExtensions.of(e).isVisibleInGui(e)) continue;
            under = Math.max(under, e.getEffect().value().isBeneficial() ? 25 : 51);
        }
        return under == 0 ? 0 : under + 3 + (mc.isDemo() ? 15 : 0);
    }
}
