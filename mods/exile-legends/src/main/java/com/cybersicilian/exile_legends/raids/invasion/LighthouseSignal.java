package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_wilderness.world.landmark.LandmarkPiece;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.ClipContext;

/** A visible, still-burning lighthouse points out the landings while a herald stands (#3503). */
final class LighthouseSignal {
    private static final int RANGE = 128;

    private LighthouseSignal() {}

    static Optional<BlockPos> find(ServerLevel level, BlockPos town) {
        BlockPos best = null;
        double distance = RANGE * RANGE;
        ChunkPos center = new ChunkPos(town);
        for (int x = center.x - 8; x <= center.x + 8; x++) {
            for (int z = center.z - 8; z <= center.z + 8; z++) {
                ChunkAccess chunk = level.getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                for (var start : chunk.getAllStarts().values()) {
                    if (!start.isValid()) continue;
                    for (var piece : start.getPieces()) {
                        if (!(piece instanceof LandmarkPiece landmark) || !landmark.kind().id().equals("lighthouse")) continue;
                        BlockPos lamp = landmark.origin().above(14);
                        double d = lamp.distSqr(town);
                        if (d >= distance || !level.isLoaded(lamp)) continue;
                        var state = level.getBlockState(lamp);
                        if (!state.is(Blocks.CAMPFIRE) || !state.getValue(CampfireBlock.LIT)) continue;
                        if (!visible(level, town, lamp)) continue;
                        best = lamp;
                        distance = d;
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean visible(ServerLevel level, BlockPos town, BlockPos lamp) {
        Vec3 from = Vec3.atCenterOf(town).add(0, 2, 0);
        Vec3 to = Vec3.atCenterOf(lamp).add(0, 1, 0);
        // Never load terrain merely to check a herald's view.
        int steps = (int) Math.ceil(from.distanceTo(to));
        for (int i = 0; i <= steps; i++) {
            if (!level.isLoaded(BlockPos.containing(from.lerp(to, (double) i / steps)))) return false;
        }
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                .getType() == HitResult.Type.MISS;
    }

    static void shine(ServerLevel level, BlockPos lamp, List<BlockPos> landings, List<ServerPlayer> watchers) {
        Vec3 from = Vec3.atCenterOf(lamp).add(0, 1, 0);
        for (BlockPos landing : landings) {
            Vec3 target = Vec3.atCenterOf(landing).add(0, 3, 0);
            int steps = Math.max(1, (int) Math.ceil(from.distanceTo(target) / 2));
            for (int i = 1; i <= steps; i++) {
                Vec3 point = from.lerp(target, (double) i / steps);
                for (ServerPlayer watcher : watchers) {
                    level.sendParticles(watcher, ParticleTypes.END_ROD, true, point.x, point.y, point.z, 1, 0, 0, 0, 0);
                }
            }
        }
    }
}
