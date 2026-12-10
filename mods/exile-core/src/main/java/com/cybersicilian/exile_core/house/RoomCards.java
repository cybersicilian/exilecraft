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
    /** Ticks between looks, how long a room's card stands, and how long a place in no room does. */
    private static final int EVERY = 20, ROOM_TICKS = 100, NOWHERE_TICKS = 60;
    /** How far a player moves before a place in no room is looked at again. */
    private static final int NOWHERE_REACH = 2;

    private record Last(ResourceKey<Level> dimension, BlockPos at, Set<Pos> interior, RoomCard sent, long until) {
        boolean stands(ServerLevel level, BlockPos feet, long now) {
            if (dimension != level.dimension() || now >= until) return false;
            return interior != null ? interior.contains(pos(feet)) || interior.contains(pos(feet.above()))
                    : at.distSqr(feet) <= NOWHERE_REACH * NOWHERE_REACH;
        }
    }

    private record Found(Set<Pos> interior, RoomCard card) {}

    private static final Map<UUID, Last> LAST = new HashMap<>();

    private RoomCards() {}

    public static void init() {
        CoreRoomFacts.init();
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % EVERY == 5) look(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> LAST.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> LAST.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> LAST.clear());
    }

    /**
     * The type of the room the player stands in, as their card has it while it stands; null when the card is stale or
     * was never sent (a client without the room card), so the caller scans ({@link RoomUses#typeAt}). "" outside rooms.
     */
    static String typeOf(ServerPlayer p) {
        Last last = LAST.get(p.getUUID());
        if (last == null || !last.stands(p.serverLevel(), p.blockPosition(), p.serverLevel().getGameTime())) return null;
        return last.sent.none() ? "" : last.sent.room();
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
                && new LoadedBlockGrid(level).kind(feet.getX(), feet.getY(), feet.getZ()) == BlockGrid.Kind.DOOR) return;
        Found found = find(p, level, feet);
        RoomCard card = found == null ? RoomCard.NONE : found.card;
        if (last == null || !card.equals(last.sent)) ToClient.send(p, card);
        LAST.put(p.getUUID(), new Last(level.dimension(), feet, found == null ? null : found.interior, card,
                now + (found == null ? NOWHERE_TICKS : ROOM_TICKS)));
    }

    /** The card for the closed room round {@code feet}, or null when they stand in none. */
    static Found find(ServerPlayer p, ServerLevel level, BlockPos feet) {
        if (feet.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, feet.getX(), feet.getZ())) return null;
        LoadedBlockGrid grid = new LoadedBlockGrid(level);
        Pos seed = pos(feet);
        if (!Buildings.open(grid, seed)) seed = seed.offset(0, 1, 0);   // standing on a slab or a carpet
        if (!Buildings.open(grid, seed) || !BuildingRules.closedIn(grid, seed, Buildings.REACH, Buildings.roofed(level))) return null;
        RoomScan.Room room = RoomScan.scan(grid, seed, Buildings.ROOM_VOLUME, Buildings.roofed(level));
        if (!room.enclosed() || room.interior().isEmpty() || !Buildings.built(grid, room)) return null;
        RoomSummary summary = RoomSummaries.of(level, room);
        String dim = level.dimension().location().toString();
        // As though it had just changed: the rules answer and the judge is left out of it.
        String type = ExileServices.roomTyper().type(summary, System.currentTimeMillis(), dim, null).type();
        long key = room.interior().stream().mapToLong(c -> new BlockPos(c.x(), c.y(), c.z()).asLong()).min().orElse(1);
        RoomFacts.Here here = new RoomFacts.Here(p, level, feet, room, summary, type);
        RoomCard card = new RoomCard(key == 0 ? 1 : key, type, owner(p, level, room.interior()), RoomFacts.of(here),
                more(level, feet, room, summary, type));
        return new Found(room.interior(), card);
    }

    /** How many types the card lists as near: what the room could become, or what it also reads as. */
    private static final int NEAR = 2;

    /** The card's grade, the types the room is near, and its floor for the outline. */
    private static RoomCard.More more(ServerLevel level, BlockPos feet, RoomScan.Room room, RoomSummary summary, String type) {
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
        return new RoomCard.More(grade(level, feet, room), near, floor);
    }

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
