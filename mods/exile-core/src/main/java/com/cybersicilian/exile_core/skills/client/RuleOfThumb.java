package com.cybersicilian.exile_core.skills.client;

import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.Precision;
import com.cybersicilian.exile_core.skills.Senses;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Precision's Rule of Thumb (#2141): sneaking, the block under the crosshair shows how many blocks away it is, just
 * below the crosshair, read at the player's Precision like every other figure ({@link Figures#read}: "ish" until 45).
 */
public final class RuleOfThumb {
    /** How far the thumb measures, in blocks. */
    static final double RANGE = 256;
    /** Below the crosshair, and the figure's colour (white, mostly opaque). */
    static final int DROP = 8, COLOUR = 0xD8FFFFFF;

    private RuleOfThumb() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Post e) -> {
            if (e.getName().equals(VanillaGuiLayers.CROSSHAIR)) render(e.getGuiGraphics(), e.getPartialTick());
        });
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || !p.isCrouching() || !mc.options.getCameraType().isFirstPerson()
                || !FightSync.clientHas(Precision.RULE_OF_THUMB)) return;
        float partial = delta.getGameTimeDeltaPartialTick(true);
        HitResult hit = p.pick(RANGE, partial, false);
        if (hit.getType() != HitResult.Type.BLOCK) return;
        double blocks = p.getEyePosition(partial).distanceTo(hit.getLocation());
        Component text = Component.translatable("exile_core.precision.blocks_away", Figures.read(blocks, 0, true, Senses.precision()));
        g.drawCenteredString(mc.font, text, g.guiWidth() / 2, g.guiHeight() / 2 + DROP, COLOUR);
    }
}
