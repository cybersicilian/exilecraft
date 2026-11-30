package com.cybersicilian.exile_core.adrenaline.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.adrenaline.Adrenaline;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Adrenaline meter: a secondary reading on the HUD plate ({@code hud/client/HudPlate}), marked with a flame, shown
 * only while Adrenaline is on and the meter isn't empty. Full, it shows READY in the face's way (no "press to dodge"
 * line; the key is in Controls).
 */
public final class AdrenalineClient {
    static final ResourceLocation GAUGE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "adrenaline");
    static final KeyMapping DODGE = new KeyMapping("key.exile_core.adrenaline_dodge", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_X, "key.categories.exile_core"); // V is Iron's spell cast
    static final int BUILDING = 0xFFC0603A, FULL = 0xFFFFD27A;

    private AdrenalineClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(DODGE));
        HudPlate.gauge(GAUGE, HudPlate.ORDER_ADRENALINE, AdrenalineClient::read);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            while (DODGE.consumeClick()) {
                Adrenaline.Sync s = Adrenaline.ClientState.get();
                if (Minecraft.getInstance().player != null && s.enabled() && s.level() >= 1.0F) {
                    PacketDistributor.sendToServer(new Adrenaline.Dodge());
                }
            }
        });
    }

    static HudGauge.Reading read(LocalPlayer player, long now) {
        Adrenaline.Sync s = Adrenaline.ClientState.get();
        if (!s.enabled() || s.level() <= 0.0F) return null;
        boolean full = s.level() >= 1.0F;
        return new HudGauge.Reading(s.level(), full ? FULL : BUILDING, HudGlyph.FLAME,
                full ? HudGauge.Signal.READY : HudGauge.Signal.NONE);
    }
}
