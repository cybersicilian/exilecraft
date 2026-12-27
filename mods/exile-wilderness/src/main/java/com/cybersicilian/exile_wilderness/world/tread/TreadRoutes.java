package com.cybersicilian.exile_wilderness.world.tread;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-level route ledger. A route is published only after its whole path has been validated. */
public final class TreadRoutes extends SavedData {
    private static final String NAME = "exile_wilderness_tread_routes";
    private static final Factory<TreadRoutes> FACTORY = new Factory<>(TreadRoutes::new, TreadRoutes::load, null);
    private final Map<String, List<BlockPos>> routes = new TreeMap<>();
    private final Map<Long, String> stations = new TreeMap<>();

    public static TreadRoutes get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** A generated waystation discovered in an already loaded chunk. */
    public void remember(BlockPos origin, String name) {
        if (stations.putIfAbsent(origin.asLong(), name) == null) setDirty();
    }

    public Map<Long, String> stations() { return Collections.unmodifiableMap(stations); }

    /** Canonical endpoint ordering makes discovery order and reload immaterial. */
    public static String key(BlockPos a, BlockPos b) {
        long x = a.asLong(), y = b.asLong();
        return Long.compare(x, y) <= 0 ? x + ":" + y : y + ":" + x;
    }

    public Optional<List<BlockPos>> route(BlockPos a, BlockPos b) {
        List<BlockPos> path = routes.get(key(a, b));
        if (path == null) return Optional.empty();
        if (path.get(0).equals(a)) return Optional.of(path);
        List<BlockPos> reversed = new ArrayList<>(path);
        Collections.reverse(reversed);
        return Optional.of(List.copyOf(reversed));
    }

    /** Idempotent: never replaces an existing route or stores an incomplete path. */
    public boolean put(List<BlockPos> points) {
        if (points.size() < 2 || points.get(0).equals(points.get(points.size() - 1))) return false;
        for (int i = 1; i < points.size(); i++) {
            BlockPos a = points.get(i - 1), b = points.get(i);
            if (Math.abs(a.getX() - b.getX()) + Math.abs(a.getZ() - b.getZ()) != 1
                    || Math.abs(a.getY() - b.getY()) > 1) return false;
        }
        BlockPos a = points.get(0), b = points.get(points.size() - 1);
        String key = key(a, b);
        if (routes.containsKey(key)) return false;
        List<BlockPos> copy = new ArrayList<>();
        for (BlockPos p : points) copy.add(p.immutable());
        if (Long.compare(a.asLong(), b.asLong()) > 0) Collections.reverse(copy);
        routes.put(key, List.copyOf(copy));
        setDirty();
        return true;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        for (List<BlockPos> path : routes.values()) {
            CompoundTag entry = new CompoundTag();
            long[] positions = new long[path.size()];
            for (int i = 0; i < positions.length; i++) positions[i] = path.get(i).asLong();
            entry.putLongArray("points", positions);
            entries.add(entry);
        }
        tag.put("routes", entries);
        ListTag places = new ListTag();
        stations.forEach((pos, name) -> {
            CompoundTag place = new CompoundTag();
            place.putLong("pos", pos);
            place.putString("name", name);
            places.add(place);
        });
        tag.put("stations", places);
        return tag;
    }

    static TreadRoutes load(CompoundTag tag, HolderLookup.Provider registries) {
        TreadRoutes result = new TreadRoutes();
        for (Tag item : tag.getList("routes", Tag.TAG_COMPOUND)) {
            long[] positions = ((CompoundTag) item).getLongArray("points");
            List<BlockPos> path = new ArrayList<>(positions.length);
            for (long p : positions) path.add(BlockPos.of(p));
            result.put(path);
        }
        for (Tag item : tag.getList("stations", Tag.TAG_COMPOUND)) {
            CompoundTag place = (CompoundTag) item;
            result.stations.putIfAbsent(place.getLong("pos"), place.getString("name"));
        }
        return result;
    }
}
