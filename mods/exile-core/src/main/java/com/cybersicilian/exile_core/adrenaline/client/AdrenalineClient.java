package com.cybersicilian.exile_core.adrenaline.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.adrenaline.Adrenaline;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;

/**
 * The Adrenaline meter: a secondary reading on the HUD plate ({@code hud/client/HudPlate}), marked with a flame, shown
 * only while Adrenaline is on and the meter isn't empty. Full, it shows READY: the next dodge roll is a burst (one dodge,
 * #1474; the roll key is Monster Expansion's).
 */
public final class AdrenalineClient {
    static final ResourceLocation GAUGE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "adrenaline");
    static final int BUILDING = 0xFFC0603A, FULL = 0xFFFFD27A;

    private AdrenalineClient() {}

    public static void init(IEventBus modBus) {
        HudPlate.gauge(GAUGE, HudPlate.ORDER_ADRENALINE, AdrenalineClient::read);
    }

    static HudGauge.Reading read(LocalPlayer player, long now) {
        Adrenaline.Sync s = Adrenaline.ClientState.get();
        if (!s.enabled() || s.level() <= 0.0F) return null;
        boolean full = s.level() >= 1.0F;
        return new HudGauge.Reading(s.level(), full ? FULL : BUILDING, HudGlyph.FLAME,
                full ? HudGauge.Signal.READY : HudGauge.Signal.NONE);
    }
}
