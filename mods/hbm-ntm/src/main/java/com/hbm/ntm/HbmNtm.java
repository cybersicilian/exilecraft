package com.hbm.ntm;

import com.hbm.ntm.client.HbmClient;
import com.hbm.ntm.fuel.NuclearFluids;
import com.hbm.ntm.fuel.NuclearItems;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * HBM's Nuclear Tech, ported to NeoForge 1.21.1 and trimmed for Exilecraft (docs/plans/hbm-port.md; FORK.md). Slice 1
 * (#2523) is the front of the fuel cycle: yellowcake, hydrogen fluoride, uranium hexafluoride by grade, and the
 * uranium grades. The port talks to the pack only through data (plan § 3, point 4): it never imports Exile Core.
 */
@Mod(HbmNtm.MODID)
public final class HbmNtm {
    public static final String MODID = "hbm";

    public HbmNtm(IEventBus modBus) {
        NuclearItems.init(modBus);
        NuclearFluids.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) HbmClient.init(modBus);
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(MODID, path); }
}
