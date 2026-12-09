package com.cybersicilian.exile_core.mine;

import com.cybersicilian.exile.rules.world.MineAir;
import com.cybersicilian.exile.rules.world.MineAir.Pocket;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * One dimension's firedamp and blackdamp pockets (#321), one per 16-block section of workings, saved with the level
 * ({@code data/exile_core_mine_air.dat}). Each holds what it had when last sampled and the game time of that sample;
 * reading thins it by the half-life since ({@link MineAir#thin}), so nothing ticks. Kept apart from the chunk air
 * ({@code pollution/PollutionData}): smoke spreads between chunks at the surface, a pocket stays in its working.
 */
public final class GasPockets extends SavedData {
    private static final String NAME = "exile_core_mine_air";
    private static final Factory<GasPockets> FACTORY = new Factory<>(GasPockets::new, GasPockets::load);

    /** methane, blackdamp, game time of the sample. */
    private record Held(double methane, double blackdamp, long at) {}

    private final Map<Long, Held> pockets = new HashMap<>();

    public static GasPockets get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, NAME); }

    private static long key(BlockPos pos) { return SectionPos.asLong(pos); }

    /** The pocket round {@code pos} now, thinned since its last sample. */
    public Pocket at(ServerLevel level, BlockPos pos) {
        Held h = pockets.get(key(pos));
        if (h == null) return Pocket.EMPTY;
        double seconds = (level.getGameTime() - h.at()) / 20.0;
        Pocket p = MineAir.thin(new Pocket(h.methane(), h.blackdamp()), seconds, MineAirData.INSTANCE.rules());
        if (p.empty()) {
            pockets.remove(key(pos));
            setDirty();
            return Pocket.EMPTY;
        }
        return p;
    }

    /** Records the pocket round {@code pos} as sampled now; an empty one is forgotten. */
    public void set(ServerLevel level, BlockPos pos, Pocket p) {
        long k = key(pos);
        if (p.empty()) {
            if (pockets.remove(k) != null) setDirty();
            return;
        }
        pockets.put(k, new Held(p.methane(), p.blackdamp(), level.getGameTime()));
        setDirty();
    }

    private static GasPockets load(CompoundTag tag, HolderLookup.Provider registries) {
        GasPockets d = new GasPockets();
        ListTag list = tag.getList("pockets", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag one = list.getCompound(i);
            d.pockets.put(one.getLong("section"),
                    new Held(one.getDouble("methane"), one.getDouble("blackdamp"), one.getLong("at")));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<Long, Held> e : pockets.entrySet()) {
            CompoundTag one = new CompoundTag();
            one.putLong("section", e.getKey());
            one.putDouble("methane", e.getValue().methane());
            one.putDouble("blackdamp", e.getValue().blackdamp());
            one.putLong("at", e.getValue().at());
            list.add(one);
        }
        tag.put("pockets", list);
        return tag;
    }
}
