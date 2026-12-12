package com.hbm.ntm;

import com.hbm.ntm.client.HbmClient;
import com.hbm.ntm.cycle.CycleRegistry;
import com.hbm.ntm.fuel.NuclearFluids;
import com.hbm.ntm.fuel.NuclearItems;
import com.hbm.ntm.rbmk.RbmkRegistry;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * HBM's Nuclear Tech, ported to NeoForge 1.21.1 and trimmed for Exilecraft (docs/plans/hbm-port.md; FORK.md). Slice 1
 * (#2523) is the front of the fuel cycle: yellowcake, hydrogen fluoride, uranium hexafluoride by grade, and the
 * uranium grades. Slice 3 (#2525) is the RBMK ({@code rbmk/}). Slice 4 (#2526) is the back of the cycle ({@code cycle/}):
 * PUREX, waste drums, the Chicago Pile and the RTG. The port talks to the pack only through data and the
 * seams in {@code api/} (plan § 3, point 4): it never imports Exile Core.
 */
@Mod(HbmNtm.MODID)
public final class HbmNtm {
    public static final String MODID = "hbm";

    public HbmNtm(IEventBus modBus) {
        NuclearItems.init(modBus);
        NuclearFluids.init(modBus);
        RbmkRegistry.init(modBus);
        CycleRegistry.init(modBus);
        com.hbm.ntm.nuke.NukeRegistry.init(modBus);   // slice 5 (#2527): the crater engine, the devices (#3400)
        com.hbm.ntm.missile.MissileRegistry.init(modBus);   // slice 6 (#2528): the strategic missile, pad, ABM battery
        com.hbm.ntm.place.PlaceRegistry.init(modBus);   // slice 7 (#2529): the crashed bomb, trinitite
        com.hbm.ntm.laser.LaserRegistry.init(modBus); // slice 8 (#2530): SILEX and ICF on the laser grid
        if (FMLEnvironment.dist == Dist.CLIENT) HbmClient.init(modBus);
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(MODID, path); }
}
