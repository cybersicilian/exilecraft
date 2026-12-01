package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import com.cybersicilian.exile_core.hud.client.HudSide;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.capabilities.magic.RecastInstance;
import io.redspace.ironsspellbooks.config.ClientConfigs;
import io.redspace.ironsspellbooks.gui.overlays.SpellBarOverlay;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import io.redspace.ironsspellbooks.player.ClientRenderCache;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Optional client adapter: load only when {@code irons_spellbooks} is present. Iron's bar is the plate's mana vital,
 * and a cast or a waiting recast is a plate gauge (a wand): it fills as a cast charges and drains as a recast's window
 * closes, lit when a recast is ready. Iron's own mana, cast and recast layers, which print numbers, are off (#340).
 * Iron's spell bar (glyphs only, its frames recoloured into the kit by {@code tools/gui/kit_textures.py}) stands on
 * the plate's left wing instead of beside the hotbar, where the wing now sits; the wheel is restyled by
 * {@code mixin/compat/irons/client/SpellWheelKitMixin}.
 */
public final class IronsSpellbooksCompat {
    private static final ResourceLocation GAUGE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mana");
    private static final ResourceLocation CASTING = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "casting");
    private static final Set<ResourceLocation> REPLACED = Set.of(irons("mana_overlay"), irons("cast_bar"), irons("recast_bar"));
    private static final ResourceLocation SPELL_BAR = irons("spell_bar");
    /** Iron's spell bar slot sprite, and the air between the bar and the wing it stands on. */
    private static final int SLOT = 22, GAP = 2;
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
            else if (SPELL_BAR.equals(event.getName()) && onWing(event)) event.setCanceled(true);
        });
    }

    /**
     * Draws Iron's spell bar moved to stand centred on the left wing, and says so; false (Iron's draws it where it
     * likes) while the plate is hidden, before the bar has laid out its slots, or when the player has anchored or
     * offset it themselves in Iron's client config.
     */
    private static boolean onWing(RenderGuiLayerEvent event) {
        HudPlate.Bounds wing = HudPlate.leftWing();
        List<Vec2> slots = ClientRenderCache.relativeSpellBarSlotLocations;
        if (wing == null || slots.isEmpty() || ClientConfigs.SPELL_BAR_ANCHOR.get() != SpellBarOverlay.Anchor.Hotbar
                || ClientConfigs.SPELL_BAR_X_OFFSET.get() != 0 || ClientConfigs.SPELL_BAR_Y_OFFSET.get() != 0) return false;
        GuiGraphics g = event.getGuiGraphics();
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (Vec2 v : slots) {
            minX = Math.min(minX, v.x);
            maxX = Math.max(maxX, v.x);
            maxY = Math.max(maxY, v.y);
        }
        // Iron's centre for its Hotbar anchor (SpellBarOverlay.render), then the shift that stands the bar on the wing.
        int w = g.guiWidth(), h = g.guiHeight();
        int cx = w / 2 - Math.max(110, w / 4) - slots.size() / 3 * 5, cy = h - Math.max(55, h / 8);
        float dx = wing.x() + wing.w() / 2F - (cx + (minX + maxX + SLOT) / 2F);
        float dy = wing.y() - GAP - (cy + maxY + SLOT);
        g.pose().pushPose();
        g.pose().translate(Math.round(dx), Math.round(dy), 0);
        event.getLayer().render(g, event.getPartialTick());
        g.pose().popPose();
        return true;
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
