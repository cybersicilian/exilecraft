package com.matthewperiut.clay;

import com.matthewperiut.clay.network.SyncUpgradesPayload;
import com.matthewperiut.clay.registry.ClayEntities;
import com.matthewperiut.clay.registry.ClayItems;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Clay Soldiers Reborn (matthewperiut, MIT), ported from Architectury to plain NeoForge 1.21.1 for Friendsgiving 2027.
 * What changed from upstream, and the owner layer this port adds, are in FORK.md.
 */
@Mod(ClayMod.MOD_ID)
public final class ClayMod {
    public static final String MOD_ID = "clay";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ClayMod(IEventBus modBus) {
        ClayEntities.register(modBus);
        ClayItems.register(modBus);
        modBus.addListener(SyncUpgradesPayload::register);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
