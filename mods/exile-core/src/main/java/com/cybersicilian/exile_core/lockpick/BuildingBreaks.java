package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.lockpick.BreakIns;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Breaking buildings is a crime (Ian, 2026-12-01): a block of a building whose locked door keeps the breaker out is a
 * {@link CrimeKind#BREAK_IN} against the lock's owner; any other block the law says someone else owns (a town's
 * buildings) is {@link CrimeKind#VANDALISM} against its owner ({@link BreakIns}). A building is the house
 * {@link HouseScan} finds behind a locked door, scanned once on the first break near it (while still whole) and kept
 * a while, since the walls stop enclosing it as they come down. Reports are rationed per breaker, victim and kind,
 * so tearing down a wall is one crime, not one per block.
 *
 * <p>Known gap: a door the law locks only through {@code CrimeAccess.ownerOf} (no fitted record) isn't searched for
 * here; breaking that building is still vandalism when the law owns its blocks.
 */
final class BuildingBreaks {
    /** How far from a broken block a locked door is looked for. */
    static final int SEARCH = 16;
    /** How long a building's scan is kept, and how long until the same crime is reported again, in ticks. */
    static final long SCAN_TICKS = 6000, BREAK_IN_EVERY = 1200, VANDALISM_EVERY = 200;

    private record Scan(Set<Pos> interior, long until) {}

    private static final Map<String, Scan> SCANS = new ConcurrentHashMap<>();
    private static final Map<String, Long> LAST = new ConcurrentHashMap<>();

    private BuildingBreaks() {}

    /** {@code p} is breaking {@code pos}; {@code lockHere} is a lock on the block itself, if any. */
    static void broken(ServerLevel level, BlockPos pos, ServerPlayer p, Optional<LockRecord> lockHere) {
        if (p.isCreative() || p.isSpectator()) return;
        Optional<UUID> lockedOwner = lockHere.filter(l -> Locks.keepsOut(level, pos, l, p)).map(LockRecord::owner)
                .or(() -> lockedBuilding(level, pos, p));
        Optional<UUID> lawOwner = ExileServices.crimes().ownerOf(level, pos).filter(o -> !Characters.is(p, o));
        Optional<CrimeKind> kind = BreakIns.kind(lockedOwner.isPresent(), lawOwner.isPresent());
        if (kind.isEmpty()) return;
        UUID victim = lockedOwner.orElseGet(lawOwner::get);
        String key = p.getUUID() + "|" + victim + "|" + kind.get();
        long now = level.getGameTime();
        Long last = LAST.get(key);
        if (last != null && now - last < (kind.get() == CrimeKind.BREAK_IN ? BREAK_IN_EVERY : VANDALISM_EVERY)) return;
        LAST.put(key, now);
        LockPicking.report(level, pos, p, kind.get(), victim);
    }

    /** The owner of a locked door near {@code pos} that keeps {@code p} out and whose building {@code pos} is part of. */
    private static Optional<UUID> lockedBuilding(ServerLevel level, BlockPos pos, ServerPlayer p) {
        Pos block = new Pos(pos.getX(), pos.getY(), pos.getZ());
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (!level.hasChunk(cx + dx, cz + dz)) continue;
            LevelChunk c = level.getChunk(cx + dx, cz + dz);
            if (!c.hasData(Locks.LOCKS)) continue;
            for (Map.Entry<Long, LockRecord> e : Map.copyOf(c.getData(Locks.LOCKS)).entrySet()) {
                BlockPos door = BlockPos.of(e.getKey());
                if (door.distSqr(pos) > SEARCH * SEARCH || !isEntrance(level.getBlockState(door))) continue;
                if (!Locks.keepsOut(level, door, e.getValue(), p)) continue;
                if (BreakIns.partOf(interior(level, door), block)) return Optional.of(e.getValue().owner());
            }
        }
        return Optional.empty();
    }

    private static boolean isEntrance(BlockState s) {
        return s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock;
    }

    /** The open cells of the house behind {@code door}, scanned from whichever side of it is enclosed. */
    static Set<Pos> interior(ServerLevel level, BlockPos door) {
        String key = level.dimension().location() + "@" + door.asLong();
        long now = level.getGameTime();
        Scan cached = SCANS.get(key);
        if (cached != null && cached.until >= now) return cached.interior;
        SCANS.values().removeIf(s -> s.until < now);
        LevelBlockGrid grid = new LevelBlockGrid(level);
        Set<Pos> found = Set.of();
        for (Direction d : Direction.values()) {
            BlockPos seed = door.relative(d);
            if (grid.kind(seed.getX(), seed.getY(), seed.getZ()) != BlockGrid.Kind.OPEN) continue;
            HouseScan.House house = HouseScan.scan(grid, new Pos(seed.getX(), seed.getY(), seed.getZ()), RoomScan.DEFAULT_MAX_VOLUME);
            if (house.valid()) {
                found = house.interior();
                break;
            }
        }
        // A door with no enclosed house behind it is checked again soon (it may be a building still going up).
        SCANS.put(key, new Scan(found, now + (found.isEmpty() ? 200 : SCAN_TICKS)));
        return found;
    }

    static void forget(UUID player) {
        LAST.keySet().removeIf(k -> k.startsWith(player.toString()));
    }
}
