package com.cybersicilian.exile_core.greenhouse;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every formed greenhouse in a level (#2381), saved with it ({@code data/exile_core_greenhouses.dat}) and looked up by
 * the chunks its beds cover, so a crop's growth tick asks one map ({@link #at}) and pays nothing outside a greenhouse.
 * Houses join on {@code formed} and leave on {@code unforming}; the stove's burn is copied here so a lookup never reads
 * the master's block entity.
 */
final class GreenhouseIndex extends SavedData {
    private static final String NAME = "exile_core_greenhouses";
    private static final Factory<GreenhouseIndex> FACTORY = new Factory<>(GreenhouseIndex::new, GreenhouseIndex::load);

    /** One house: its master (the stove), the box of its beds, when the stove's burn ends, and its roof vents. */
    record House(BlockPos master, BoundingBox beds, long burnsUntil, List<BlockPos> vents) {
        House withBurn(long until) { return new House(master, beds, until, vents); }
    }

    private final Map<BlockPos, House> byMaster = new HashMap<>();
    private final Long2ObjectMap<List<House>> byChunk = new Long2ObjectOpenHashMap<>();

    static GreenhouseIndex get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, NAME); }

    /** The house whose beds hold {@code pos}, or null. */
    @Nullable
    House at(BlockPos pos) {
        if (byMaster.isEmpty()) return null;
        List<House> here = byChunk.get(ChunkPos.asLong(pos));
        if (here != null) for (House h : here) if (h.beds().isInside(pos)) return h;
        return null;
    }

    @Nullable
    House of(BlockPos master) { return byMaster.get(master); }

    void put(House h) {
        add(h);
        setDirty();
    }

    private void add(House h) {
        drop(h.master());
        byMaster.put(h.master(), h);
        chunks(h.beds(), c -> {
            List<House> l = byChunk.get(c);
            if (l == null) byChunk.put(c, l = new ArrayList<>());
            l.add(h);
        });
    }

    void remove(BlockPos master) { if (drop(master)) setDirty(); }

    private boolean drop(BlockPos master) {
        House h = byMaster.remove(master);
        if (h == null) return false;
        chunks(h.beds(), c -> {
            List<House> l = byChunk.get(c);
            if (l != null && l.remove(h) && l.isEmpty()) byChunk.remove(c);
        });
        return true;
    }

    private static void chunks(BoundingBox b, LongConsumer each) {
        for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++)
            for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) each.accept(ChunkPos.asLong(cx, cz));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (House h : byMaster.values()) {
            CompoundTag e = new CompoundTag();
            e.putLong("master", h.master().asLong());
            BoundingBox b = h.beds();
            e.putIntArray("beds", new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()});
            e.putLong("burns_until", h.burnsUntil());
            e.putLongArray("vents", h.vents().stream().mapToLong(BlockPos::asLong).toArray());
            list.add(e);
        }
        tag.put("houses", list);
        return tag;
    }

    private static GreenhouseIndex load(CompoundTag tag, HolderLookup.Provider registries) {
        GreenhouseIndex index = new GreenhouseIndex();
        for (Tag t : tag.getList("houses", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            int[] b = e.getIntArray("beds");
            if (b.length != 6) continue;
            List<BlockPos> vents = Arrays.stream(e.getLongArray("vents")).mapToObj(BlockPos::of).toList();
            index.add(new House(BlockPos.of(e.getLong("master")), new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]),
                    e.getLong("burns_until"), vents));
        }
        return index;
    }
}
