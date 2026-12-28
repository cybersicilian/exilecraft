package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.Aesthetics;
import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.BuildingRules;
import com.cybersicilian.exile.rules.RoomScore;
import com.cybersicilian.exile.rules.RoomTyper;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Works out each player's {@link RoomCard} once a second and tells their client when it changes. The room is the
 * room round their feet (the one room scanner, bounded by walls and the sky so a doorway with no door still makes a
 * room, rules typing, never the judge); its owner is whoever rents it,
 * else the building's owner ({@link Buildings}); its facts come from {@link RoomFacts}.
 *
 * <p>Like {@link Buildings}, a scan is made only under a roof with something on every side, never loads a chunk, and is
 * kept a few seconds while the player stays in the room, so standing still costs nothing.
 */
public final class RoomCards {
    /**
     * Ticks between looks, how long a player's card stands while clean, how long a cached room stands, and how long a
     * place in no room does. A cached room goes at once when a chunk of it changes ({@link ChunkStamps}); its lifetime
     * bounds what its reading takes from no block (animals come in, a creature is jarred, the cold turns), #3419.
     */
    private static final int EVERY = 20, ROOM_TICKS = 200, CACHED_ROOM_TICKS = 600, NOWHERE_TICKS = 60;
    /** Maximum cached rooms per dimension. */
    private static final int MAX_CACHED_ROOMS = 256;
    /** How far a player moves before a place in no room is looked at again. */
    private static final int NOWHERE_REACH = 2;

    private record CachedRoom(long key, Set<Pos> interior, long[] chunks, long stamp, long until,
                              RoomScan.Room room, RoomSummary summary, String type,
                              List<RoomCard.Near> near, List<Long> floor) {
        boolean holds(BlockPos p) { return interior.contains(pos(p)) || interior.contains(pos(p.above())); }
        boolean valid(ServerLevel level, long now) { return now < until && ChunkStamps.unchanged(level, chunks, stamp); }
    }

    private record Last(ResourceKey<Level> dimension, BlockPos at, Set<Pos> interior, long[] chunks, long stamp, RoomCard sent, long until) {
        boolean stands(ServerLevel level, BlockPos feet, long now) {
            if (dimension != level.dimension() || now >= until) return false;
            return interior != null
                    ? (interior.contains(pos(feet)) || interior.contains(pos(feet.above()))) && ChunkStamps.unchanged(level, chunks, stamp)
                    : at.distSqr(feet) <= NOWHERE_REACH * NOWHERE_REACH && ChunkStamps.unchangedChunk(level, at, stamp);
        }
    }

    private record Found(Set<Pos> interior, long[] chunks, long stamp, RoomCard card) {}

    private static final Map<UUID, Last> LAST = new HashMap<>();
    private static final Map<ResourceKey<Level>, List<CachedRoom>> ROOMS = new HashMap<>();
    private static long cacheHits, cacheMisses;

    private RoomCards() {}

    public static void init() {
        ChunkStamps.init();
        CoreRoomFacts.init();
        DampRooms.init();
        NeoForge.EVENT_BUS.register(TimberSeal.class);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 5) return;
            look(p);
            if (!p.isSpectator() && p.isAlive() && "sauna".equals(typeOf(p))) {
                CachedRoom r = roomAt(p.serverLevel(), p.blockPosition());
                if (r != null && "sauna".equals(r.type) && closed(p.serverLevel(), r.room)) Sauna.visit(p, r.key, r.summary);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> LAST.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> LAST.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            LAST.clear();
            ROOMS.clear();
            cacheHits = 0;
            cacheMisses = 0;
        });
    }

    public static long cacheHits() { return cacheHits; }
    public static long cacheMisses() { return cacheMisses; }

    /**
     * The type of the room the player stands in, as their card has it while it stands; null when the card is stale or
     * was never sent (a client without the room card), so the caller scans ({@link RoomUses#typeAt}). "" outside rooms.
     */
    static String typeOf(ServerPlayer p) {
        Last last = LAST.get(p.getUUID());
        if (last == null || !last.stands(p.serverLevel(), p.blockPosition(), p.serverLevel().getGameTime())) return null;
        return last.sent.none() ? "" : last.sent.room();
    }

    /** Cached room type at {@code pos} if an unchanged scan already covers it; null on cache miss (#3419). */
    static String cachedType(ServerLevel level, BlockPos pos) {
        List<CachedRoom> kept = ROOMS.get(level.dimension());
        if (kept == null || kept.isEmpty()) return null;
        long now = level.getGameTime();
        kept.removeIf(r -> !r.valid(level, now));
        for (CachedRoom r : kept) {
            if (r.holds(pos)) {
                cacheHits++;
                return r.type;
            }
        }
        return null;
    }

    /** Looks again at once (a room's blocks or owner changed under them). */
    public static void forget(ServerPlayer p) { LAST.remove(p.getUUID()); }

    private static void look(ServerPlayer p) {
        if (!ToClient.canReceive(p, RoomCard.TYPE)) return;
        ServerLevel level = p.serverLevel();
        BlockPos feet = p.blockPosition();
        long now = level.getGameTime();
        Last last = LAST.get(p.getUUID());
        if (last != null && last.stands(level, feet, now)) return;
        // In the doorway of the room it was in: the card stays rather than flicker off and on (2026-12-09).
        if (last != null && last.interior != null && last.dimension == level.dimension()
                && ChunkStamps.unchanged(level, last.chunks, last.stamp)
                && new LoadedBlockGrid(level).kind(feet.getX(), feet.getY(), feet.getZ()) == BlockGrid.Kind.DOOR) return;
        long stamp = ChunkStamps.version(level);
        Found found = find(p, level, feet);
        RoomCard card = found == null ? RoomCard.NONE : found.card;
        if (last == null || !card.equals(last.sent)) ToClient.send(p, card);
        LAST.put(p.getUUID(), new Last(level.dimension(), feet, found == null ? null : found.interior,
                found == null ? null : found.chunks, found == null ? stamp : found.stamp, card,
                now + (found == null ? NOWHERE_TICKS : ROOM_TICKS)));
    }

    /** The card for the closed room round {@code feet}, or null when they stand in none. */
    static Found find(ServerPlayer p, ServerLevel level, BlockPos feet) {
        CachedRoom cached = roomAt(level, feet);
        if (cached == null) return null;
        RoomFacts.Here here = new RoomFacts.Here(p, level, feet, cached.room, cached.summary, cached.type);
        RoomCard card = new RoomCard(cached.key, cached.type, owner(p, level, cached.interior), RoomFacts.of(here),
                new RoomCard.More(grade(level, feet, cached.room), cached.near, cached.floor));
        return new Found(cached.interior, cached.chunks, cached.stamp, card);
    }

    /** A card may call an open arch a door. A curing room or steam bath must actually hold its air. */
    private static boolean closed(ServerLevel level, RoomScan.Room room) {
        var roofed = Buildings.roofed(level);
        return room.enclosed() && room.doors().stream().allMatch(d -> LoadedBlockGrid.ready(level, d.x(), d.z()) && roofed.test(d));
    }

    /** A loaded built room for the rack. A wall-mounted rack may occupy a boundary cell. */
    public static RoomSummary enclosedAt(ServerLevel level, BlockPos at) {
        if (!LoadedBlockGrid.ready(level, at)) return null;
        var grid = new LoadedBlockGrid(level);
        if (Buildings.open(grid, pos(at))) {
            CachedRoom r = roomAt(level, at);
            return r != null && r.interior.contains(pos(at)) && closed(level, r.room) ? r.summary : null;
        }
        // A non-walkable rack sits in the shell. Its room is on the free side, usually underneath it.
        for (var face : net.minecraft.core.Direction.values()) {
            BlockPos next = at.relative(face);
            if (!LoadedBlockGrid.ready(level, next) || !Buildings.open(grid, pos(next))) continue;
            CachedRoom r = roomAt(level, next);
            if (r != null && r.interior.contains(pos(next)) && closed(level, r.room)) return r.summary;
        }
        return null;
    }

    /** Cached or freshly scanned room around {@code feet}, keyed by interior and invalidated by dirty chunks (#3419). */
    private static CachedRoom roomAt(ServerLevel level, BlockPos feet) {
        long now = level.getGameTime();
        List<CachedRoom> kept = ROOMS.computeIfAbsent(level.dimension(), d -> new ArrayList<>());
        kept.removeIf(r -> !r.valid(level, now));
        for (CachedRoom r : kept) {
            if (r.holds(feet)) {
                cacheHits++;
                return r;
            }
        }
        if (feet.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, feet.getX(), feet.getZ())) return null;
        cacheMisses++;
        long stamp = ChunkStamps.version(level);
        LoadedBlockGrid grid = new LoadedBlockGrid(level);
        Pos seed = pos(feet);
        if (!Buildings.open(grid, seed)) seed = seed.offset(0, 1, 0);   // standing on a slab or a carpet
        if (!Buildings.open(grid, seed) || !BuildingRules.closedIn(grid, seed, Buildings.REACH, Buildings.roofed(level))) return null;
        RoomScan.Room room = RoomScan.scan(grid, seed, Buildings.ROOM_VOLUME, Buildings.roofed(level));
        if (!room.enclosed() || room.interior().isEmpty() || !Buildings.built(grid, room)) return null;
        DampRooms.observe(level, room);
        Set<Pos> footprint = new java.util.HashSet<>();
        RoomSummary summary = RoomSummaries.of(level, room, footprint);
        String dim = level.dimension().location().toString();
        // As though it had just changed: the rules answer and the judge is left out of it.
        String type = ExileServices.roomTyper().type(summary, System.currentTimeMillis(), dim, null).type();
        long key = room.interior().stream().mapToLong(c -> new BlockPos(c.x(), c.y(), c.z()).asLong()).min().orElse(1);
        List<RoomCard.Near> near = new ArrayList<>();
        for (RoomTyper.Progress pr : ExileServices.roomTyper().progress(summary, type, NEAR)) {
            near.add(new RoomCard.Near(pr.type(), pr.close(),
                    pr.checks().stream().map(c -> new RoomCard.Need(c.need(), c.done())).toList()));
        }
        List<Long> floor = new ArrayList<>();
        for (Pos c : room.interior()) {
            if (floor.size() >= RoomCard.More.OUTLINE_MAX) break;
            if (!room.interior().contains(c.offset(0, -1, 0))) floor.add(BlockPos.asLong(c.x(), c.y(), c.z()));
        }
        CachedRoom built = new CachedRoom(key == 0 ? 1 : key, room.interior(), ChunkStamps.chunksOf(footprint),
                stamp, now + CACHED_ROOM_TICKS, room, summary, type, List.copyOf(near), List.copyOf(floor));
        if (kept.size() >= MAX_CACHED_ROOMS) kept.remove(0);
        kept.add(built);
        return built;
    }

    /** How many types the card lists as near: what the room could become, or what it also reads as. */
    private static final int NEAR = 2;

    /**
     * The Realtor's grade where a home's room was assessed, else the grade its furnishing earns on the same points scale
     * ({@link Aesthetics.Grade#points}, against {@link RoomScore#total}; a default until Ian tunes it).
     */
    static String grade(ServerLevel level, BlockPos feet, RoomScan.Room room) {
        String dim = level.dimension().location().toString();
        for (HouseData.House h : HouseData.get(level.getServer()).all()) {
            if (!dim.equals(h.dimension)) continue;
            for (HouseData.Room r : h.rooms) if (r.holds(feet) && r.reading().assessed()) return r.reading().grade();
        }
        double total = RoomScore.of(room, 0).total();
        Aesthetics.Grade earned = Aesthetics.Grade.BARE;
        for (Aesthetics.Grade g : Aesthetics.Grade.values()) if (total >= g.points()) earned = g;
        return earned.id();
    }

    /** Whoever rents the room, else whoever owns the building, else nobody. */
    private static Component owner(ServerPlayer p, ServerLevel level, Set<Pos> interior) {
        String dim = level.dimension().location().toString();
        long today = OthersBeds.today(level);
        for (Map.Entry<UUID, HouseData.Lease> e : HouseData.get(level.getServer()).leases().entrySet()) {
            HouseData.Lease l = e.getValue();
            if (!l.runs(today) || !dim.equals(l.dimension()) || !interior.contains(pos(l.bed().above()))) continue;
            if (Characters.is(p, e.getKey())) {
                return Component.translatable("exile_core.room_card.rented_you", l.until() - today + 1);
            }
            Optional<Component> name = Buildings.name(level, e.getKey());
            if (name.isPresent()) return Component.translatable("exile_core.room_card.rented", name.get());
        }
        return Buildings.at(p).map(Buildings.Building::owner)
                .orElseGet(() -> Component.translatable("exile_core.building.owner_none"));
    }

    static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }
}
