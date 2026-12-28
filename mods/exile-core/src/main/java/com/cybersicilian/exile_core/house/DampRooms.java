package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.DampExposure;
import com.cybersicilian.exile.rules.DryExposure;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomExposure;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** House and room walks discover rooms. Only the server clock can age one, even with several people inside. */
final class DampRooms {
    private static final int LIMIT = 256;
    private static final Map<ServerLevel, LinkedHashMap<BlockPos, Long>> ROOMS = new WeakHashMap<>();

    private DampRooms() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level) tick(level);
        });
    }

    /** Keep only a seed, never the old shape or humidity. A loaded cellar can grow while its owner is upstairs. */
    static void observe(ServerLevel level, RoomScan.Room room) {
        if (!room.enclosed() || room.interior().isEmpty() || !level.getServer().isSameThread()) return;
        BlockPos seed = seed(level, room);
        if (seed == null) return;
        var queue = ROOMS.computeIfAbsent(level, l -> new LinkedHashMap<>());
        queue.putIfAbsent(seed, level.getGameTime() + DampExposure.INTERVAL);
        if (queue.size() > LIMIT) queue.pollFirstEntry();
    }

    private static BlockPos seed(ServerLevel level, RoomScan.Room room) {
        // A light is in the interior but cannot start a fill. Prefer the same open cell from every doorway.
        LoadedBlockGrid grid = new LoadedBlockGrid(level);
        long first = Long.MAX_VALUE;
        long air = Long.MAX_VALUE;
        for (Pos p : room.interior()) {
            long key = BlockPos.asLong(p.x(), p.y(), p.z());
            if (key >= air || !LoadedBlockGrid.ready(level, p.x(), p.z())) continue;
            if (level.getBlockState(BlockPos.of(key)).isAir()) air = key;
            else if (key < first && Buildings.open(grid, p)) first = key;
        }
        // Prefer air. An open pool can freeze solid between pulses.
        if (air != Long.MAX_VALUE) return BlockPos.of(air);
        return first == Long.MAX_VALUE ? null : BlockPos.of(first);
    }

    private static void tick(ServerLevel level) {
        var queue = ROOMS.get(level);
        if (queue == null || queue.isEmpty() || queue.firstEntry().getValue() > level.getGameTime()) return;
        BlockPos seed = queue.pollFirstEntry().getKey(); // at most one scan per level per tick
        if (!level.isPositionEntityTicking(seed)) return;
        if (pulse(level, seed, level.getGameTime())) queue.put(seed, level.getGameTime() + DampExposure.INTERVAL);
    }

    static boolean pulse(ServerLevel level, BlockPos start, long now) {
        if (!LoadedBlockGrid.ready(level, start)) return false;
        var grid = new LoadedBlockGrid(level);
        var roofed = Buildings.roofed(level);
        Pos p = new Pos(start.getX(), start.getY(), start.getZ());
        if (!Buildings.open(grid, p) || !roofed.test(p)) return false;
        // Unlike a display card, an arch to the sky or an unloaded edge cannot act as a door.
        RoomScan.Room room = RoomScan.scan(grid, p, Buildings.ROOM_VOLUME,
                c -> LoadedBlockGrid.ready(level, c.x(), c.z()) && roofed.test(c));
        if (!room.enclosed() || !Buildings.built(grid, room)) return false;
        for (Pos d : room.doors()) {
            if (!LoadedBlockGrid.ready(level, d.x(), d.z()) || !roofed.test(d)) return false;
        }
        if (!start.equals(seed(level, room))) {
            observe(level, room); // a room split or merged, let the current seed own the next sample
            return false;
        }
        var shell = new HashSet<BlockPos>();
        var thermal = new ThermalWeathering();
        var effects = RoomSummaries.climate(level, room, shell, thermal::visit);
        var air = RoomClimate.read(effects, RoomClimates.outdoor(level, start), RoomClimates.sunNow(level, start));
        var exposure = RoomExposure.of(effects.enclosed(), air);
        boolean ongoing = thermal.apply(level, room, exposure.thermal(), now);
        if (exposure.damp()) RoomWeathering.apply(level, room, shell, now, exposure);
        else if (exposure.fire() != DryExposure.Risk.NONE) DryWeathering.apply(level, shell, now, exposure);
        else return ongoing;
        return true;
    }
}
