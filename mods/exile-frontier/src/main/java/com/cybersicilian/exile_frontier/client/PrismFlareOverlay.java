package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.prism.PrismChoirEntity;
import com.cybersicilian.exile_frontier.boss.prism.PrismChoirHeart;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * The Prism Choir's Flare on the screen (docs/bosses/19-prism-choir.md § Phase 3; #3199): a white wash over
 * everything but the interface's own layers above it, at its whitest when the Flare lands, half gone 20 ticks on and
 * gone at 60 ({@link PrismChoirHeart#wash}). The server picks who is washed (line of sight, facing within 70° of the
 * heart) and sends that player one entity event ({@link PrismChoirEntity#WASH}); this draws it. It takes no damage
 * and hides no sound: every tell still carries.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PrismFlareOverlay {
    private PrismFlareOverlay() {
    }

    /** The game time the last wash landed on this client, or a time long past. */
    private static long washedAt = Long.MIN_VALUE / 2;

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        PrismChoirEntity.washHook = PrismFlareOverlay::washed;
        event.registerAboveAll(ExileFrontier.id("prism_flare"), PrismFlareOverlay::draw);
    }

    private static void washed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) washedAt = mc.level.getGameTime();
    }

    private static void draw(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float age = mc.level.getGameTime() - washedAt + delta.getGameTimeDeltaPartialTick(false);
        float white = PrismChoirHeart.wash(age);
        if (white <= 0.004F) return;
        int alpha = Math.min(255, Math.round(white * 255.0F));
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha << 24 | 0xFFFFFF);
    }
}
