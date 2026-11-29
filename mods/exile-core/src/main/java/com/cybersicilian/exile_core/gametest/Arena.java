package com.cybersicilian.exile_core.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * For a GameTest whose action reaches past its template (#530). The GameTest server lays every test out in one grid
 * at a random origin, 6 blocks apart, and never clears between batches; it force-loads only the chunks the template
 * touches, so only those tick entities. Past them an arrow, a mob or an item freezes mid-air, and whether a few
 * blocks off the template is still in its chunk changes with each run's origin. Clearing covers only a few blocks
 * round each template, so earlier tests' mobs can stand within a turret's reach.
 *
 * <p>Positions are relative to the test, as everywhere in {@link GameTestHelper}. The runner unforces every forced
 * chunk when the batch ends, so nothing here needs undoing.
 */
public final class Arena {
    private Arena() {}

    /** Force-loads every chunk the box from {@code a} to {@code b} (inclusive, relative) touches, so all of it ticks. */
    public static void forceLoad(GameTestHelper helper, BlockPos a, BlockPos b) {
        ServerLevel level = helper.getLevel();
        BlockPos p = helper.absolutePos(a), q = helper.absolutePos(b);
        int x0 = Math.min(p.getX(), q.getX()) >> 4, x1 = Math.max(p.getX(), q.getX()) >> 4;
        int z0 = Math.min(p.getZ(), q.getZ()) >> 4, z1 = Math.max(p.getZ(), q.getZ()) >> 4;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) level.setChunkForced(x, z, true);
    }

    /**
     * Force-loads the cube of {@code radius} round {@code center} and discards every entity in it but players: what
     * earlier tests left there. Only for a test alone in its batch, which no other running test shares ground with.
     */
    public static void claim(GameTestHelper helper, BlockPos center, int radius) {
        BlockPos r = new BlockPos(radius, radius, radius);
        forceLoad(helper, center.subtract(r), center.offset(r));
        AABB box = new AABB(helper.absolutePos(center)).inflate(radius);
        helper.getLevel().getEntitiesOfClass(Entity.class, box, e -> !(e instanceof Player)).forEach(Entity::discard);
    }
}
