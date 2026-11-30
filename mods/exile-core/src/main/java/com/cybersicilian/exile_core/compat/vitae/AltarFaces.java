package com.cybersicilian.exile_core.compat.vitae;

import com.breakinblocks.neovitae.common.blockentity.NVTiles;
import com.breakinblocks.neovitae.common.fluid.NVFluids;
import com.cybersicilian.exile.rules.units.ResonanceUnit;
import com.cybersicilian.exile_core.compat.resonance.RelabelledFluidHandler;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Neo Vitae's altar (the Ara Vitae) speaks Liquid Resonance (#384, docs/progression/magic-roots.md, Hold). The altar
 * already pipes its own Essentia Vitae (LP, 1 mB each: fill goes to its input tank, drain comes from its output
 * tank), so its face is its own handler with the fluid renamed ({@link RelabelledFluidHandler}): a pipe of Liquid
 * Resonance fills it, and what a pipe drains is Liquid Resonance. Essentia Vitae still goes in, and comes out when
 * asked for by name.
 *
 * <p>Neo Vitae registers its own fluid handler on the altar, and NeoForge asks providers in registration order, so
 * Exile Core loads before Neo Vitae ({@code ordering="BEFORE"} in neoforge.mods.toml).
 */
public final class AltarFaces {
    private AltarFaces() {}

    public static void init(IEventBus modBus) {
        // Renaming works only at 1 mB = 1 R; a different LP rate needs a ResonanceStore instead.
        if (ResonanceUnit.VITAE_LP.perMb != 1) throw new IllegalStateException("The altar face assumes 1 LP = 1 mB");
        modBus.addListener(AltarFaces::register);
    }

    private static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, NVTiles.ARA_VITAE_TYPE.get(),
                (altar, side) -> new RelabelledFluidHandler(altar, NVFluids.ESSENTIA_VITAE_SOURCE));
    }
}
