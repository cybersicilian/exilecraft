package com.cybersicilian.exile.compat;

import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Position;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * Sable keeps an entity that lives on a sub-level (a ship or contraption) at the sub-level's plot coordinates, far from
 * where players see it. Sable's own tracking fix tracks such an entity from its world position; this is the same rule,
 * expressed as the chunk Immersive Portals' tracker reads.
 */
public final class SubLevelTracking {
    private SubLevelTracking() {
    }

    public static ChunkPos trackingChunk(Entity entity, ChunkPos stored) {
        Vec3 position = entity.position();
        Vec3 world = SableCompanion.INSTANCE.projectOutOfSubLevel(entity.level(), (Position) position);
        return world.equals(position) ? stored : new ChunkPos(BlockPos.containing(world));
    }
}
