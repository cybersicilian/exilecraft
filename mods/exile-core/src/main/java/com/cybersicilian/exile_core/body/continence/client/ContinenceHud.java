package com.cybersicilian.exile_core.body.continence.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.continence.ContinenceEvents;
import com.cybersicilian.exile_core.body.continence.ContinenceSync;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;

/**
 * Continence as a thin row in the HUD's body wing (a chamber pot), so it joins the one instrument instead of drawing
 * its own bar over the hotbar. Hidden while nearly empty so it only shows when it has something to say; its liquid
 * turns amber when you need to go and it reads as low (pulsing) when it is urgent.
 */
public final class ContinenceHud {
    static final ResourceLocation GAUGE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "continence");
    static final float SHOW_FROM = 0.25f;
    static final int CALM = 0xFFB8A878, NEED = 0xFFD08A2E, URGENT = 0xFFB03A2E;

    private ContinenceHud() {}

    public static void init(IEventBus modBus) {
        HudPlate.gauge(GAUGE, HudPlate.ORDER_CONTINENCE, ContinenceHud::read);
    }

    static HudGauge.Reading read(LocalPlayer player, long nowMs) {
        float fill = ContinenceSync.clientFill;
        if (fill < SHOW_FROM) return null;
        boolean urgent = fill >= ContinenceEvents.CFG.urgentAt();
        int colour = urgent ? URGENT : fill >= ContinenceEvents.CFG.needAt() ? NEED : CALM;
        return new HudGauge.Reading(fill, colour, HudGlyph.POT, urgent ? HudGauge.Signal.LOW : HudGauge.Signal.NONE);
    }
}
