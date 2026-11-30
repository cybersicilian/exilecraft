package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import com.cybersicilian.exile_core.hud.client.HudSide;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.capabilities.magic.RecastInstance;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import java.util.Comparator;
import java.util.Set;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Optional client adapter: load only when {@code irons_spellbooks} is present. Iron's bar is the plate's mana vital,
 * and a cast or a waiting recast is a plate gauge (a wand): it fills as a cast charges and drains as a recast's window
 * closes, lit when a recast is ready. Iron's own mana, cast and recast layers, which print numbers, are off (#340).
 */
public final class IronsSpellbooksCompat {
    private static final ResourceLocation GAUGE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mana");
    private static final ResourceLocation CASTING = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "casting");
    private static final Set<ResourceLocation> REPLACED = Set.of(irons("mana_overlay"), irons("cast_bar"), irons("recast_bar"));
    private static final int COLOUR = 0xFF8FC8FF;
    private static final float LOW_FRACTION = 0.15F;

    private IronsSpellbooksCompat() {}

    public static void init() {
        HudPlate.vital(GAUGE, HudPlate.ORDER_MANA, IronsSpellbooksCompat::read);
        HudPlate.gauge(CASTING, HudPlate.ORDER_CASTING, HudSide.RIGHT, IronsSpellbooksCompat::casting);
        // The local player's Resonance pool for client readers (the Ledger), from Iron's synced bar (#284).
        ResonancePool.installClient(new ResonancePool.Body() {
            @Override public float amount(Player player) { return (float) ClientMagicData.getPlayerMana(); }

            @Override public float capacity(Player player) {
                return (float) player.getAttributeValue(AttributeRegistry.MAX_MANA);
            }

            @Override public void set(Player player, float amount) {}
        });
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre event) -> {
            if (REPLACED.contains(event.getName())) event.setCanceled(true);
        });
    }

    private static ResourceLocation irons(String path) {
        return ResourceLocation.fromNamespaceAndPath("irons_spellbooks", path);
    }

    private static HudGauge.Reading read(LocalPlayer player, long nowMs) {
        double max = player.getAttributeValue(AttributeRegistry.MAX_MANA);
        if (max <= 0.0) return null;
        float fraction = (float) (ClientMagicData.getPlayerMana() / max);
        HudGauge.Signal signal = fraction >= 1.0F ? HudGauge.Signal.READY
                : fraction < LOW_FRACTION ? HudGauge.Signal.LOW : HudGauge.Signal.NONE;
        return new HudGauge.Reading(fraction, COLOUR, HudGlyph.MANA, signal);
    }

    /** A charging cast fills the wand; otherwise the longest waiting recast drains it, lit while it can be recast. */
    private static HudGauge.Reading casting(LocalPlayer player, long nowMs) {
        if (ClientMagicData.isCasting() && ClientMagicData.getCastDuration() > 0) {
            return HudGauge.Reading.of(ClientMagicData.getCastCompletionPercent(), COLOUR, HudGlyph.WAND);
        }
        var recasts = ClientMagicData.getRecasts();
        if (recasts == null) return null;
        return recasts.getActiveRecasts().stream()
                .filter(r -> r.getTicksToLive() > 0)
                .max(Comparator.comparingInt(RecastInstance::getTicksRemaining))
                .map(r -> new HudGauge.Reading((float) r.getTicksRemaining() / r.getTicksToLive(), COLOUR, HudGlyph.WAND,
                        HudGauge.Signal.READY))
                .orElse(null);
    }
}
