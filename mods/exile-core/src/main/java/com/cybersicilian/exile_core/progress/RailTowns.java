package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.world.Towns;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * A train run between two towns ({@value #TRIGGER}, subject: the town reached): a player aboard a train at a station in
 * one town, then aboard it at a station in another. Each station call (a train leaving it, or arriving) is a
 * {@link #call}: the town whose ground holds the station ({@link Towns#at}) is remembered on every player aboard, and a
 * call in a different town from the one remembered fires the trigger. A station in no town leaves the memory alone, so
 * a run through open country between two towns still counts. Create-free: the caller ({@code compat.create.
 * TrainTownRunMixin}) reads the station and the riders off the train (Commons' Towns by rail, #907).
 */
public final class RailTowns {
    public static final String TRIGGER = "exile_core:rail_between_towns";
    static final String MEMO = "rail_town";

    private RailTowns() {}

    /** A train calls at the station at {@code station} in {@code level} with {@code aboard} riding it. */
    public static void call(ServerLevel level, BlockPos station, Iterable<ServerPlayer> aboard) {
        Towns.Town town = Towns.at(level, station).orElse(null);
        if (town == null) return;
        String here = level.dimension().location() + "@" + town.hall().asLong();
        for (ServerPlayer p : aboard) {
            if (p instanceof FakePlayer) continue;
            CompoundTag memo = NicheActs.memo(p);
            String before = memo.getString(MEMO);
            memo.putString(MEMO, here);
            if (!before.isEmpty() && !before.equals(here)) ExileHints.fire(p, TRIGGER, town.name());
        }
    }
}
