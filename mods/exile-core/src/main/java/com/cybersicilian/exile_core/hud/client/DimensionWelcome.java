package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.geo.GeoText;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** A session starts with an arrival. Replacing the player in the same world isn't another one. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class DimensionWelcome {
    // tools/dimension_wordmarks.py packs the loop vertically, two ticks per frame.
    private static final int FRAMES = 24;
    private static final int HEIGHT = 85;
    private static final int DURATION = 90;
    private static final Component WELCOME = Component.translatableWithFallback(
            "hud.exile_core.welcome_to", "Welcome to");
    private static ResourceLocation dimension;
    private static ResourceLocation artwork;
    private static int age;

    private DimensionWelcome() {}

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        dimension = null;
        artwork = null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ResourceLocation here = mc.level.dimension().location();
        if (!here.equals(dimension)) {
            dimension = here;
            age = 0;
            var texture = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,
                    "textures/arrival/" + here.getNamespace() + "/" + here.getPath() + ".png");
            artwork = mc.getResourceManager().getResource(texture).isPresent() ? texture : null;
        }
        // Loading screens can last longer than the entire greeting.
        if (mc.screen == null && mc.getOverlay() == null && !mc.isPaused() && age < DURATION) age++;
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (dimension == null || age == 0 || age >= DURATION || mc.options.hideGui
                || mc.screen != null || mc.level == null || !dimension.equals(mc.level.dimension().location())) return;
        var g = event.getGuiGraphics();
        int center = g.guiWidth() / 2;
        int top = g.guiHeight() / 12;
        float opacity = Math.min(1f, Math.min(age / 10f, (DURATION - age) / 20f));
        int alpha = Math.round(255 * opacity) << 24;
        if (artwork == null) {
            g.drawCenteredString(mc.font, WELCOME, center, top, alpha | 0xffedbd);
            g.drawCenteredString(mc.font, GeoText.dimension(dimension), center, top + 13, alpha | 0xffffff);
            return;
        }
        int width = Math.min(320, Math.min(g.guiWidth() - 12, g.guiHeight() * 3 / 2));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, opacity);
        try {
            g.blit(artwork, center - width / 2, top, width, width * HEIGHT / 320,
                    0, (age / 2 % FRAMES) * HEIGHT, 320, HEIGHT, 320, HEIGHT * FRAMES);
        } finally {
            g.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
    }
}
