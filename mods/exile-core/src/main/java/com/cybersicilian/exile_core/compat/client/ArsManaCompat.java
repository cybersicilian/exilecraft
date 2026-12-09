package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import com.cybersicilian.exile_core.hud.client.HudSide;
import com.hollingsworth.arsnouveau.client.gui.GuiManaHUD;
import com.hollingsworth.arsnouveau.common.capability.ManaCap;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Optional client adapter: load only when {@code ars_nouveau} is present. Until the Resonance Bridge folds Ars' pool
 * into Iron's (#2499), Ars keeps a mana pool of its own; its bar was Ars' purple strip at the bottom left, apart from
 * the Crown plate. That layer is off, and the pool is a thin plate gauge on the spend side, next to the wand, shown
 * when Ars would have shown its bar (a caster in hand, or the pool not full).
 */
public final class ArsManaCompat {
    private static final ResourceLocation GAUGE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ars_mana");
    private static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "mana_hud");
    /** A source gem, cut flat on top: Ars' pool, told apart from Iron's crystal ({@link HudGlyph#MANA}). */
    private static final HudGlyph SOURCE = HudGlyph.of(".###.", "#.#.#", "#####", ".#.#.", "..#..");
    private static final int COLOUR = 0xFFA884D0;
    private static final float LOW_FRACTION = 0.15F;

    private ArsManaCompat() {}

    public static void init() {
        HudPlate.gauge(GAUGE, HudPlate.ORDER_CASTING + 1, HudSide.RIGHT, ArsManaCompat::read);
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> {
            if (LAYER.equals(e.getName())) e.setCanceled(true);
        });
    }

    private static HudGauge.Reading read(LocalPlayer player, long nowMs) {
        if (!GuiManaHUD.shouldDisplayBar()) return null;
        ManaCap mana = CapabilityRegistry.getMana(player);
        if (mana == null || mana.getMaxMana() <= 0) return null;
        float fraction = (float) (mana.getCurrentMana() / mana.getMaxMana());
        HudGauge.Signal signal = fraction >= 1.0F ? HudGauge.Signal.READY
                : fraction < LOW_FRACTION ? HudGauge.Signal.LOW : HudGauge.Signal.NONE;
        return new HudGauge.Reading(fraction, COLOUR, SOURCE, signal);
    }
}
