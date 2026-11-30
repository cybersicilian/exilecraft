package com.cybersicilian.exile_legends.hooks;

import com.cybersicilian.exile_commons.world.SettlementData;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * What the Chronicle calls a place: the nearest Exile Commons settlement within its town radius ("Saltmarsh"),
 * else the biome's name ("the Dark Forest"). Named landmarks ("the Copper Ridge") are a later job.
 */
public final class PlaceNames {
    private PlaceNames() {}

    public static String of(ServerLevel level, BlockPos pos) {
        var town = SettlementData.get(level.getServer()).nearest(level, pos, SettlementData.TOWN_RADIUS);
        if (town.isPresent() && !town.get().settlement.name.isBlank()) return town.get().settlement.name;
        return level.getBiome(pos).unwrapKey()
                .map(k -> Notables.withArticle(Component.translatable(Util.makeDescriptionId("biome", k.location())).getString()))
                .orElse("the wilds");
    }
}
