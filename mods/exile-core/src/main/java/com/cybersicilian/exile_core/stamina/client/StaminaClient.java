package com.cybersicilian.exile_core.stamina.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A fixed green vital well; only the server owns or spends its value. */
public final class StaminaClient {
    private static final int COLOUR = 0xFF7FA84A;

    private StaminaClient() {}

    public static void init() {
        HudPlate.vital(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stamina"),
                HudPlate.ORDER_STAMINA, StaminaClient::read);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && !Stamina.canSprint(player)) player.setSprinting(false);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.LeftClickEmpty e) -> {
            if (Stamina.ClientState.get().enabled() && !e.getEntity().isCreative() && !e.getEntity().isSpectator()) {
                PacketDistributor.sendToServer(new Stamina.Miss());
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> Stamina.ClientState.clear());
    }

    static HudGauge.Reading read(LocalPlayer player, long nowMs) {
        Stamina.Sync state = Stamina.ClientState.get();
        if (!state.enabled() || player.isCreative() || player.isSpectator()) return null;
        float fraction = Stamina.fraction(player);
        HudGauge.Signal signal = Stamina.ClientState.shuddering(nowMs) ? HudGauge.Signal.SHUDDER
                : fraction >= 1.0F ? HudGauge.Signal.READY
                : fraction < 0.2F ? HudGauge.Signal.LOW : HudGauge.Signal.NONE;
        return new HudGauge.Reading(fraction, COLOUR, HudGlyph.STAMINA, signal);
    }
}
