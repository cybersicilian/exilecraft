package com.cybersicilian.exile_wilderness.world.tread;

import java.util.ArrayList;
import java.util.Collections;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.Set;
import java.util.TreeSet;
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
    private final Map<String, Road> routes = new TreeMap<>();
    private final Map<Long, String> stations = new TreeMap<>();
    private final Map<String, BitSet> installed = new TreeMap<>();
    private final Map<String, BlockPos[]> signs = new TreeMap<>();
    private final Set<String> caravans = new TreeSet<>();
    public record Road(BlockPos from, BlockPos to, List<BlockPos> points) {}

    public synchronized List<Road> roads() { return List.copyOf(routes.values()); }

    public static TreadRoutes get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** A generated waystation discovered in an already loaded chunk. */
    public synchronized void remember(BlockPos origin, String name) {
        if (stations.putIfAbsent(origin.asLong(), name) == null) setDirty();
    }

    public synchronized Map<Long, String> stations() { return Collections.unmodifiableMap(new TreeMap<>(stations)); }

    /** Placement is one-shot per point: a later player edit is never repaired over. */
    public synchronized boolean installed(Road road, int index) {
        BitSet done = installed.get(key(road.from(), road.to()));
        return done != null && done.get(index);
    }

    public synchronized boolean built(Road road) {
        BitSet done = installed.get(key(road.from(), road.to()));
        return done != null && done.nextClearBit(0) >= road.points().size();
    }

    public synchronized void markInstalled(Road road, int index) {
        if (index < 0 || index >= road.points().size()) throw new IllegalArgumentException("point index");
        BitSet done = installed.computeIfAbsent(key(road.from(), road.to()), ignored -> new BitSet());
        if (!done.get(index)) { done.set(index); setDirty(); }
    }

    public synchronized Optional<BlockPos> sign(Road road, boolean first) {
        BlockPos[] pair = signs.get(key(road.from(), road.to()));
        return pair == null ? Optional.empty() : Optional.ofNullable(pair[first ? 0 : 1]);
    }

    public synchronized void rememberSign(Road road, boolean first, BlockPos pos) {
        BlockPos[] pair = signs.computeIfAbsent(key(road.from(), road.to()), ignored -> new BlockPos[2]);
        int index = first ? 0 : 1;
        if (pair[index] == null) { pair[index] = pos.immutable(); setDirty(); }
    }

    public synchronized boolean hasCaravan(Road road) { return caravans.contains(key(road.from(), road.to())); }

    public synchronized void markCaravan(Road road) {
        if (caravans.add(key(road.from(), road.to()))) setDirty();
    }

    /** Canonical endpoint ordering makes discovery order and reload immaterial. */
    public static String key(BlockPos a, BlockPos b) {
        long x = a.asLong(), y = b.asLong();
        return Long.compare(x, y) <= 0 ? x + ":" + y : y + ":" + x;
    }

    public synchronized Optional<List<BlockPos>> route(BlockPos a, BlockPos b) {
        Road road = routes.get(key(a, b));
        if (road == null) return Optional.empty();
        List<BlockPos> path = road.points();
        if (road.from().equals(a)) return Optional.of(path);
        List<BlockPos> reversed = new ArrayList<>(path);
        Collections.reverse(reversed);
        return Optional.of(List.copyOf(reversed));
    }

    /** Idempotent: never replaces an existing route or stores an incomplete path. */
    public synchronized boolean put(List<BlockPos> points) {
        if (points.size() < 2) return false;
        return putBetween(points.get(0), points.get(points.size() - 1), points);
    }

    /** Route identity is the station pair, independent of the selected floor approaches. */
    public synchronized boolean putBetween(BlockPos a, BlockPos b, List<BlockPos> points) {
        if (a.equals(b) || points.size() < 2 || points.get(0).equals(points.get(points.size() - 1))) return false;
        for (int i = 1; i < points.size(); i++) {
            BlockPos previous = points.get(i - 1), next = points.get(i);
            if (Math.abs(previous.getX() - next.getX()) + Math.abs(previous.getZ() - next.getZ()) != 1
                    || Math.abs(previous.getY() - next.getY()) > 1) return false;
        }
        String key = key(a, b);
        if (routes.containsKey(key)) return false;
        List<BlockPos> copy = new ArrayList<>();
        for (BlockPos p : points) copy.add(p.immutable());
        BlockPos from = a.immutable(), to = b.immutable();
        if (Long.compare(a.asLong(), b.asLong()) > 0) {
            Collections.reverse(copy);
            from = b.immutable(); to = a.immutable();
        }
        routes.put(key, new Road(from, to, List.copyOf(copy)));
        setDirty();
        return true;
    }

    @Override public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        for (Road road : routes.values()) {
            List<BlockPos> path = road.points();
            CompoundTag entry = new CompoundTag();
            long[] positions = new long[path.size()];
            for (int i = 0; i < positions.length; i++) positions[i] = path.get(i).asLong();
            entry.putLongArray("points", positions);
            entry.putLong("from", road.from().asLong());
            entry.putLong("to", road.to().asLong());
            BitSet done = installed.get(key(road.from(), road.to()));
            if (done != null) entry.putByteArray("installed", done.toByteArray());
            entry.putBoolean("caravan", hasCaravan(road));
            BlockPos[] pair = signs.get(key(road.from(), road.to()));
            if (pair != null) {
                if (pair[0] != null) entry.putLong("signA", pair[0].asLong());
                if (pair[1] != null) entry.putLong("signB", pair[1].asLong());
            }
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
            CompoundTag entry = (CompoundTag) item;
            if (entry.contains("from") && entry.contains("to")) {
                result.putBetween(BlockPos.of(entry.getLong("from")), BlockPos.of(entry.getLong("to")), path);
            } else result.put(path);
            if (path.size() >= 2) {
                BlockPos from = entry.contains("from") ? BlockPos.of(entry.getLong("from")) : path.get(0);
                BlockPos to = entry.contains("to") ? BlockPos.of(entry.getLong("to")) : path.get(path.size() - 1);
                String routeKey = key(from, to);
                if (result.routes.containsKey(routeKey)) {
                    result.installed.put(routeKey, BitSet.valueOf(entry.getByteArray("installed")));
                    if (entry.getBoolean("caravan")) result.caravans.add(routeKey);
                    if (entry.contains("signA") || entry.contains("signB")) {
                        BlockPos[] pair = new BlockPos[2];
                        if (entry.contains("signA")) pair[0] = BlockPos.of(entry.getLong("signA"));
                        if (entry.contains("signB")) pair[1] = BlockPos.of(entry.getLong("signB"));
                        result.signs.put(routeKey, pair);
                    }
                }
            }
        }
        for (Tag item : tag.getList("stations", Tag.TAG_COMPOUND)) {
            CompoundTag place = (CompoundTag) item;
            result.stations.putIfAbsent(place.getLong("pos"), place.getString("name"));
        }
        return result;
    }
}
