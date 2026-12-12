package com.cybersicilian.exile_core.strike;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * The war damage record of strikes (#3401; plan § 2.2: "every detonation is written to the war damage record"): who
 * set it off, where, with what, when, and the town it hit if any. Per level; the newest {@link #KEEP} are kept.
 */
public final class StrikeRecord extends SavedData {
    static final String NAME = "exile_core_strikes";
    static final int KEEP = 256;

    public record Strike(@Nullable UUID by, BlockPos at, String device, long time, @Nullable String town) {}

    private final List<Strike> strikes = new ArrayList<>();

    public static StrikeRecord get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(StrikeRecord::new, StrikeRecord::load, null), NAME);
    }

    public List<Strike> strikes() { return List.copyOf(strikes); }

    public void add(Strike s) {
        strikes.add(s);
        while (strikes.size() > KEEP) strikes.remove(0);
        setDirty();
    }

    static StrikeRecord load(CompoundTag tag, HolderLookup.Provider provider) {
        StrikeRecord r = new StrikeRecord();
        for (Tag t : tag.getList("strikes", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            r.strikes.add(new Strike(c.hasUUID("by") ? c.getUUID("by") : null, BlockPos.of(c.getLong("at")), c.getString("device"),
                    c.getLong("time"), c.contains("town") ? c.getString("town") : null));
        }
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Strike s : strikes) {
            CompoundTag c = new CompoundTag();
            if (s.by() != null) c.putUUID("by", s.by());
            c.putLong("at", s.at().asLong());
            c.putString("device", s.device());
            c.putLong("time", s.time());
            if (s.town() != null) c.putString("town", s.town());
            list.add(c);
        }
        tag.put("strikes", list);
        return tag;
    }
}
