package com.cybersicilian.exile_core.compat.vitae;

import com.breakinblocks.neovitae.common.event.AraVitaeCraftEvent;
import com.cybersicilian.exile_core.event.StationActs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The blood altar finishing a craft trains Arcana ({@code neovitae:altar}, more per altar tier, #1030). The altar runs
 * on its own, so the nearest player tending it is paid ({@link StationActs#near}); it drinks from players standing by
 * anyway. Loaded only when Neo Vitae is.
 */
public final class AltarActs {
    public static final ResourceLocation ACT = ResourceLocation.fromNamespaceAndPath("neovitae", "altar");

    private AltarActs() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, AltarActs::crafted);
    }

    static void crafted(AraVitaeCraftEvent.Crafting e) {
        if (!e.isCanceled() && e.getLevel() instanceof ServerLevel level) StationActs.near(level, e.getPos(), ACT, null, e.getTier());
    }
}
