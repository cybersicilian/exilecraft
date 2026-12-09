package com.cybersicilian.exile_core.alchemy;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Timed marks a thrown brew leaves on a place (#2190), saved with the level: a fumigated room vermin keep out of, a
 * fireproofed patch fire can't take. A mark is a box {@code radius} blocks out from its centre on every axis, alive until
 * its game tick. Other systems ask {@link #in}; it costs nothing while a level holds no marks.
 */
public final class SplashMarks extends SavedData {
    public enum Kind { FUMIGATED, FIREPROOF }

    record Mark(Kind kind, BlockPos at, int radius, long until) {
        boolean holds(BlockPos p) {
            return Math.abs(p.getX() - at.getX()) <= radius && Math.abs(p.getY() - at.getY()) <= radius
                    && Math.abs(p.getZ() - at.getZ()) <= radius;
        }
    }

    static final String NAME = "exile_splash_marks";
    private final List<Mark> marks = new ArrayList<>();

    static SplashMarks of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(SplashMarks::new, SplashMarks::load, null), NAME);
    }

    /** Marks the box around {@code at} as {@code kind} for {@code ticks}; marks that have run out are dropped. */
    public static void add(ServerLevel level, Kind kind, BlockPos at, int radius, long ticks) {
        SplashMarks m = of(level);
        long now = level.getGameTime();
        m.marks.removeIf(k -> k.until() <= now);
        m.marks.add(new Mark(kind, at.immutable(), radius, now + ticks));
        m.setDirty();
    }

    /** Whether {@code pos} lies in a live mark of {@code kind}. */
    public static boolean in(LevelReader level, Kind kind, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) return false;
        SplashMarks m = of(sl);
        if (m.marks.isEmpty()) return false;
        long now = sl.getGameTime();
        for (Mark k : m.marks) if (k.kind() == kind && k.until() > now && k.holds(pos)) return true;
        return false;
    }

    static SplashMarks load(CompoundTag tag, HolderLookup.Provider registries) {
        SplashMarks m = new SplashMarks();
        ListTag list = tag.getList("marks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            Kind kind;
            try {
                kind = Kind.valueOf(t.getString("kind"));
            } catch (IllegalArgumentException e) {
                continue;   // a kind this build no longer has
            }
            m.marks.add(new Mark(kind, BlockPos.of(t.getLong("at")), t.getInt("radius"), t.getLong("until")));
        }
        return m;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Mark k : marks) {
            CompoundTag t = new CompoundTag();
            t.putString("kind", k.kind().name());
            t.putLong("at", k.at().asLong());
            t.putInt("radius", k.radius());
            t.putLong("until", k.until());
            list.add(t);
        }
        tag.put("marks", list);
        return tag;
    }
}
