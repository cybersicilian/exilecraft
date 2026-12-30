package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.house.RoomUses;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.chunk.LevelChunk;

/** Follow successful fire-to-fire placements. A second match always starts a separate incident. */
public final class FireSpread {
    private record Room(UUID owner, BlockPos fire) {}
    private record Incident(UUID lighter, ArrayList<Room> rooms) {}
    private static final Map<LevelChunk, Map<Long, Incident>> sources = new WeakHashMap<>();

    private FireSpread() {}

    static void start(ServerPlayer player, ServerLevel level, BlockPos struck, BlockPos flame) {
        if (!level.hasChunkAt(flame) || !(level.getBlockState(flame).getBlock() instanceof BaseFireBlock)) return;
        com.cybersicilian.exile_core.food.campfire.Flues.firing(level, flame, player);
        // Direct ignitions are judged by Arson. Only secondary ignitions follow these links.
        if (ExileSkills.has(player, Arson.NOT_ME)) return;
        var incident = new Incident(Characters.id(player), new ArrayList<>());
        ExileServices.crimes().ownerOf(level, struck).ifPresent(owner -> incident.rooms.add(new Room(owner, flame.immutable())));
        remember(level, flame, incident);
    }

    private static void remember(ServerLevel level, BlockPos fire, Incident incident) {
        sources.computeIfAbsent(level.getChunkAt(fire), ignored -> new HashMap<>()).put(fire.asLong(), incident);
    }

    private static final Map<LevelChunk,java.util.Set<Long>> charred = new WeakHashMap<>();

    /** A piece of fuel was destroyed by this particular flame, not just adjacent to it. */
    public static void burned(ServerLevel level,BlockPos at) {
        charred.computeIfAbsent(level.getChunkAt(at), k -> new java.util.HashSet<>()).add(at.asLong());
    }

    public static boolean charred(ServerLevel level,BlockPos at) {
        var cells = charred.get(level.getChunkAt(at));
        return cells != null && cells.contains(at.asLong());
    }

    public static void removed(LevelChunk chunk, BlockPos fire) {
        var cells = charred.get(chunk);
        if (cells != null) cells.remove(fire.asLong());
        var map = sources.get(chunk);
        if (map != null) map.remove(fire.asLong());
    }

    public static void spread(ServerLevel level, BlockPos from, BlockPos to) {
        if (sources.isEmpty() || from.equals(to) || !level.hasChunkAt(from) || !level.hasChunkAt(to)) return;
        var cells = sources.get(level.getChunkAt(from));
        if (cells == null) return;
        var incident = cells.get(from.asLong());
        if (incident == null || !(level.getBlockState(to).getBlock() instanceof BaseFireBlock)) return;
        remember(level, to, incident);
        var player = Characters.awake(level.getServer(), incident.lighter);
        if (player == null || player.level() != level || incident.rooms.size() >= 64) return;
        var land = ExileServices.crimes();
        var struck = land.ownerOf(level, to).isPresent() ? to : to.below();
        var owner = land.ownerOf(level, struck).orElse(null);
        if (owner == null || Characters.is(player, owner)) return;
        for (var room : incident.rooms)
            if (room.owner.equals(owner) && (room.fire.closerThan(to, 1.5) || RoomUses.sharesRoom(level, to, room.fire))) return;
        incident.rooms.add(new Room(owner, to.immutable()));
        if (Arson.arsonAt(player, level, struck)) Arson.report(player, level, struck, owner);
    }
}
