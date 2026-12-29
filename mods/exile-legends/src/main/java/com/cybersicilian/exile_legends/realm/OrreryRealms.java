package com.cybersicilian.exile_legends.realm;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;

/** Only annotate a town already known to the observer. No regional probing or undiscovered seats. */
public final class OrreryRealms {
    private OrreryRealms() {}
    public static void describe(MinecraftServer server,String key,CompoundTag pin) {
        var ix=RealmTrade.index(server).orElse(null);
        if (ix==null) return;
        for (var land:ix.w.lands()) {
            if (!land.regionKey().equals(key)) continue;
            ix.realmHouse(land.id()).ifPresent(house->{
                ix.realm(house).ifPresent(title->pin.putString("realm",
                        AtlasRealms.title(new RealmPages.Names(ix,server).holding(title))));
                for (var war:ix.s.wars()) if (war.involves(house)) { pin.putBoolean("war",true); break; }
            });
            return;
        }
    }
}
