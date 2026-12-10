package com.li64.tide.compat.seasons;

import com.li64.tide.Tide;
import com.li64.tide.compat.CatchGates;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.List;

public class SeasonsCompat {
    private static final List<String> SEASON_MODS = List.of("seasons", "eclipticseasons", "sereneseasons");

    /** Exilecraft fork (FORK.md, change 13): the season at a place, when another mod says the season differs by place. */
    public static Season getSeason(Level level, BlockPos pos) {
        String local = isActive() ? CatchGates.season(level, pos) : null;
        if (local == null) return getSeason(level);
        return switch (local) {
            case "summer" -> Season.SUMMER;
            case "autumn" -> Season.FALL;
            case "winter" -> Season.WINTER;
            default -> Season.SPRING;
        };
    }

    public static Season getSeason(Level level) {
        /*? if fabric*/if (Tide.PLATFORM.isModLoaded("seasons")) return FabricSeasonsCompat.getSeason(level);
        /*? if neoforge || forge*//*if (Tide.PLATFORM.isModLoaded("eclipticseasons")) return EclipticSeasonsCompat.getSeason(level);*/
        if (Tide.PLATFORM.isModLoaded("sereneseasons")) return SereneSeasonsCompat.getSeason(level);
        return Season.SPRING;
    }

    public static boolean isActive() {
        return SEASON_MODS.stream().anyMatch(Tide.PLATFORM::isModLoaded);
    }
}