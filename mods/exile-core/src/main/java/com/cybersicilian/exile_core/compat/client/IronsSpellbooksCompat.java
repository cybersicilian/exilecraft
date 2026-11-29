package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import net.minecraft.world.entity.player.Player;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Optional client adapter: load only when {@code irons_spellbooks} is present. */
public final class IronsSpellbooksCompat {
    private static final ResourceLocation GAUGE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mana");
    private static final ResourceLocation MANA_OVERLAY =
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "mana_overlay");
    private static final int COLOUR = 0xFF8FC8FF;
    private static final float LOW_FRACTION = 0.15F;

    private IronsSpellbooksCompat() {}

    public static void init() {
        HudPlate.vital(GAUGE, HudPlate.ORDER_MANA, IronsSpellbooksCompat::read);
        // The local player's Resonance pool for client readers (the Ledger), from Iron's synced bar (#284).
        ResonancePool.installClient(new ResonancePool.Body() {
            @Override public float amount(Player player) { return (float) ClientMagicData.getPlayerMana(); }

            @Override public float capacity(Player player) {
                return (float) player.getAttributeValue(AttributeRegistry.MAX_MANA);
            }

            @Override public void set(Player player, float amount) {}
        });
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre event) -> {
            if (MANA_OVERLAY.equals(event.getName())) event.setCanceled(true);
        });
    }

    private static HudGauge.Reading read(LocalPlayer player, long nowMs) {
        double max = player.getAttributeValue(AttributeRegistry.MAX_MANA);
        if (max <= 0.0) return null;
        float fraction = (float) (ClientMagicData.getPlayerMana() / max);
        HudGauge.Signal signal = fraction >= 1.0F ? HudGauge.Signal.READY
                : fraction < LOW_FRACTION ? HudGauge.Signal.LOW : HudGauge.Signal.NONE;
        return new HudGauge.Reading(fraction, COLOUR, HudGlyph.MANA, signal);
    }
}
