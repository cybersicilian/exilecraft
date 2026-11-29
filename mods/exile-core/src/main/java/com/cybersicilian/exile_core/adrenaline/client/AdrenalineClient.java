package com.cybersicilian.exile_core.adrenaline.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.adrenaline.Adrenaline;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Adrenaline meter on the HUD: a thin bar centred just above the hotbar, the free spot near it (top left is the
 * body, the food bar has its own layer, top right is the alchemy scheme). Shown only while Adrenaline is on and the
 * meter isn't empty. Full, it glows and names the dodge key.
 */
public final class AdrenalineClient {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "adrenaline");
    static final KeyMapping DODGE = new KeyMapping("key.exile_core.adrenaline_dodge", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V, "key.categories.exile_core");
    private static final int WIDTH = 81;

    private AdrenalineClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(DODGE));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, AdrenalineClient::render));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            while (DODGE.consumeClick()) {
                Adrenaline.Sync s = Adrenaline.ClientState.get();
                if (Minecraft.getInstance().player != null && s.enabled() && s.level() >= 1.0F) {
                    PacketDistributor.sendToServer(new Adrenaline.Dodge());
                }
            }
        });
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Adrenaline.Sync s = Adrenaline.ClientState.get();
        if (mc.options.hideGui || mc.player == null || !s.enabled() || s.level() <= 0.0F) return;
        int x = (g.guiWidth() - WIDTH) / 2;
        int y = g.guiHeight() - 32 - 22;
        boolean full = s.level() >= 1.0F;
        g.fill(x - 1, y - 1, x + WIDTH + 1, y + 4, 0xFF1A1208);
        g.fill(x, y, x + Math.round(WIDTH * Math.min(1.0F, s.level())), y + 3, full ? 0xFFFFD27A : 0xFFC0603A);
        if (full) {   // ready: a glint runs along the full bar (no "press to dodge" line; the key is in Controls)
            int at = (int) ((System.currentTimeMillis() / 6) % (WIDTH + 24)) - 12;
            for (int i = 0; i < 6; i++) {
                int gx = x + at + i;
                if (gx >= x && gx < x + WIDTH) g.fill(gx, y, gx + 1, y + 3, 0x90FFFFFF - (Math.abs(i - 3) << 29));
            }
        }
    }
}
