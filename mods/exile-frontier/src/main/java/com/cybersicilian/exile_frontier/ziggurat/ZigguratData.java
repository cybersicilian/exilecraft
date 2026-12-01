package com.cybersicilian.exile_frontier.ziggurat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The overworld's ziggurats, standing or spent, and the Sands patches already found too small to hold one, so a patch
 * is only ever searched once. Saved with the overworld.
 */
public final class ZigguratData extends SavedData {
    private static final String NAME = "exile_frontier_ziggurats";
    private final List<Ziggurat> all = new ArrayList<>();
    /** Packed (x, z) of barren patches' deepest points. */
    private final List<Long> barren = new ArrayList<>();
    private int nextId = 1;

    public static ZigguratData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ZigguratData::new, ZigguratData::load, null), NAME);
    }

    public List<Ziggurat> all() {
        return all;
    }

    /** A new ziggurat site, not yet raised. */
    Ziggurat add(int x, int z, long seed) {
        Ziggurat zg = new Ziggurat(nextId++, x, z, seed);
        all.add(zg);
        setDirty();
        return zg;
    }

    /** Forgets every ziggurat close enough to overlap one centred here (a raise over an old site replaces it). */
    void forgetOverlapping(int x, int z) {
        int span = 2 * com.cybersicilian.exile.rules.ziggurat.ZigguratPlan.plinthHalf();
        if (all.removeIf(zg -> Math.abs(zg.x - x) <= span && Math.abs(zg.z - z) <= span)) {
            setDirty();
        }
    }

    void markBarren(int x, int z) {
        barren.add(BlockPos.asLong(x, 0, z));
        setDirty();
    }

    /** The ziggurat whose bounds hold this position, if any. */
    public Optional<Ziggurat> at(BlockPos pos) {
        for (Ziggurat zg : all) {
            if (zg.contains(pos)) {
                return Optional.of(zg);
            }
        }
        return Optional.empty();
    }

    /** The nearest ziggurat site (raised or not, spent or not) to a column. */
    public Optional<Ziggurat> nearest(int x, int z) {
        Ziggurat best = null;
        long bestD = Long.MAX_VALUE;
        for (Ziggurat zg : all) {
            long d = (long) (zg.x - x) * (zg.x - x) + (long) (zg.z - z) * (zg.z - z);
            if (d < bestD) {
                bestD = d;
                best = zg;
            }
        }
        return Optional.ofNullable(best);
    }

    /** True when a barren patch's heart lies within {@code r} of the column. */
    boolean barrenWithin(int x, int z, int r) {
        long r2 = (long) r * r;
        for (long b : barren) {
            int bx = BlockPos.getX(b), bz = BlockPos.getZ(b);
            if ((long) (bx - x) * (bx - x) + (long) (bz - z) * (bz - z) <= r2) {
                return true;
            }
        }
        return false;
    }

    /** Marks the data to be saved after a ziggurat's state changed. */
    public void changed() {
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        all.forEach(zg -> list.add(zg.save()));
        tag.put("ziggurats", list);
        tag.put("barren", new LongArrayTag(barren.stream().mapToLong(Long::longValue).toArray()));
        tag.putInt("next_id", nextId);
        return tag;
    }

    private static ZigguratData load(CompoundTag tag, HolderLookup.Provider registries) {
        ZigguratData d = new ZigguratData();
        for (Tag t : tag.getList("ziggurats", Tag.TAG_COMPOUND)) {
            d.all.add(Ziggurat.load((CompoundTag) t));
        }
        for (long b : tag.getLongArray("barren")) {
            d.barren.add(b);
        }
        d.nextId = Math.max(tag.getInt("next_id"), d.all.size() + 1);
        return d;
    }
}
