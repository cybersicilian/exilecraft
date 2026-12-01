package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_legends.raids.RaidManager;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * A {@code "target": "block"} invasion's machine (#1172; the Backlash defends the Harmonizer): found among the block
 * entities of the loaded chunks round a town (no block scan), struck by invaders that reach it, and lost with it.
 */
final class TargetBlocks {
    private TargetBlocks() {
    }

    /** The nearest block entity of {@code block} (an id or {@code #tag}) within {@link RaidManager#AIR_RADIUS} loaded chunks. */
    static Optional<BlockPos> find(ServerLevel level, BlockPos center, String block) {
        BlockPos best = null;
        int cx = center.getX() >> 4, cz = center.getZ() >> 4, r = RaidManager.AIR_RADIUS;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockPos p : chunk.getBlockEntities().keySet()) {
                    if (!matches(chunk.getBlockState(p), block)) continue;
                    if (best == null || p.distSqr(center) < best.distSqr(center)) best = p.immutable();
                }
            }
        }
        return Optional.ofNullable(best);
    }

    static boolean matches(BlockState state, String block) {
        if (block.startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(block.substring(1));
            return tag != null && state.is(TagKey.create(Registries.BLOCK, tag));
        }
        ResourceLocation id = ResourceLocation.tryParse(block);
        return id != null && BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);
    }

    /**
     * One check's blows on the machine the waves marched on: one from each invader within
     * {@link InvasionPlan#STRIKE_REACH} of it, shown as cracks. Returns whether it is gone, broken now by them or
     * before by anyone; the caller then ends the invasion lost.
     */
    static boolean gone(ServerLevel level, InvasionData.Active a, InvasionDefinition.TargetBlock t) {
        BlockPos at = new BlockPos(a.targetX, a.targetY, a.targetZ);
        if (!level.isLoaded(at)) return false;
        if (!matches(level.getBlockState(at), t.block())) return true;
        Vec3 middle = Vec3.atCenterOf(at);
        double reach = InvasionPlan.STRIKE_REACH * InvasionPlan.STRIKE_REACH;
        for (UUID u : a.alive.keySet()) {
            Entity e = level.getEntity(u);
            if (e != null && e.isAlive() && e.distanceToSqr(middle) <= reach) a.targetHits++;
        }
        if (a.targetHits >= t.health()) {
            level.destroyBlock(at, false);
            return true;
        }
        if (a.targetHits > 0) level.destroyBlockProgress(crackId(a), at, InvasionPlan.crack(a.targetHits, t.health()));
        return false;
    }

    /** A breaker id for the cracks that no entity has (entity ids are positive). */
    private static int crackId(InvasionData.Active a) {
        return -1 - (a.runId.hashCode() & 0x7fffffff);
    }
}
