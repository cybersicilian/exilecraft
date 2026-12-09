package com.cybersicilian.exile_legends.hooks;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.realm.RealmTrade;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * What the Chronicle calls a place: the nearest Exile Commons settlement within its town radius ("Saltmarsh"), else
 * the named region it lies in once the realm has surveyed the map ("Hartmoor", Exile Wilderness's geography, #175),
 * else the biome's name ("the Dark Forest"). Landmark buildings (#157) do not name places yet.
 */
public final class PlaceNames {
    private PlaceNames() {}

    public static String of(ServerLevel level, BlockPos pos) {
        var town = SettlementData.get(level.getServer()).nearest(level, pos, SettlementData.TOWN_RADIUS);
        if (town.isPresent() && !town.get().settlement.name.isBlank()) return town.get().settlement.name;
        var land = RealmTrade.landAt(level.getServer(), level, pos);
        if (land.isPresent() && !land.get().name().isBlank()) return land.get().name();
        return level.getBiome(pos).unwrapKey()
                .map(k -> Notables.withArticle(Component.translatable(Util.makeDescriptionId("biome", k.location())).getString()))
                .orElse("the wilds");
    }
}
