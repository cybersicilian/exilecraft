package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile_core.house.RoomUses;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.TorchBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Dim real light sources without changing a build. Light workers only read immutable snapshots. */
public final class ColdSpot {
    private record Cold(Set<Long> flames, Set<Long> rooms) {}
    private static final ConcurrentHashMap<ServerLevel, Cold> ACTIVE = new ConcurrentHashMap<>();

    private ColdSpot() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(ColdSpot::update);
        NeoForge.EVENT_BUS.addListener(ColdSpot::avoid);
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel() instanceof ServerLevel level) ACTIVE.remove(level);
        });
    }

    public static int emission(BlockGetter world, BlockPos at, int normal) {
        if (normal <= 1 || !(world instanceof ServerLevel level) || at == null) return normal;
        var cold = ACTIVE.get(level);
        return cold != null && cold.flames.contains(at.asLong()) ? 1 : normal;
    }

    private static void update(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        Cold old = ACTIVE.get(level);
        Set<Long> flames = null, rooms = null;
        for (var p : level.players()) {
            if (!p.isAlive() || !ExileSkills.has(p, "lich.cold_spot") || !LichPerks.lich(p)) continue;
            if (flames == null) {
                flames = new HashSet<>();
                rooms = new HashSet<>();
            }
            for (var at : BlockPos.withinManhattan(p.blockPosition(), 4, 3, 4)) {
                if (!level.hasChunkAt(at) || at.distSqr(p.blockPosition()) > 16) continue;
                var state = level.getBlockState(at);
                if (!(state.is(BlockTags.CANDLES) || state.getBlock() instanceof TorchBlock)
                        || state.getLightEmission() <= 1 || !flames.add(at.asLong())) continue;
                level.sendParticles(ParticleTypes.SMOKE, at.getX()+0.5, at.getY()+0.6, at.getZ()+0.5, 2, 0.05, 0.1, 0.05, 0.01);
            }
            if (rooms.contains(p.blockPosition().asLong())) continue;
            var room = RoomUses.roomAt(level, p.blockPosition());
            if (room != null) for (Pos cell : room.interior())
                rooms.add(BlockPos.asLong(cell.x(), cell.y(), cell.z()));
        }
        if (flames == null && old == null) return;
        var next = flames == null ? new Cold(Set.of(), Set.of()) : new Cold(Set.copyOf(flames), Set.copyOf(rooms));
        if (next.equals(old)) return;
        if (next.flames.isEmpty() && next.rooms.isEmpty()) ACTIVE.remove(level);
        else ACTIVE.put(level, next);
        Set<Long> before = old == null ? Set.of() : old.flames;
        for (long pos : before) if (!next.flames.contains(pos)) relight(level, pos);
        for (long pos : next.flames) if (!before.contains(pos)) relight(level, pos);
    }

    private static void relight(ServerLevel level, long packed) {
        var at = BlockPos.of(packed);
        if (level.hasChunkAt(at)) level.getLightEngine().checkBlock(at);
    }

    /** A resident already inside may leave. Stop only a path that would cross into the room. */
    private static void avoid(EntityTickEvent.Pre event) {
        if (ACTIVE.isEmpty() || !(event.getEntity() instanceof Mob m) || !(m.level() instanceof ServerLevel level)) return;
        var cold = ACTIVE.get(level);
        if (cold == null || cold.rooms.isEmpty() || m.getNavigation().isDone()) return;
        var path = m.getNavigation().getPath();
        if (path != null && !path.isDone() && cold.rooms.contains(path.getNextNodePos().asLong())
                && !cold.rooms.contains(m.blockPosition().asLong()) && PerkAction.town(m)) {
            m.getNavigation().stop();
            m.getMoveControl().setWantedPosition(m.getX(), m.getY(), m.getZ(), 0);
        }
    }
}
