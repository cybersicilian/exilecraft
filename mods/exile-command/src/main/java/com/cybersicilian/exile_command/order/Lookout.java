package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile_command.logic.Footprint;
import com.cybersicilian.exile_command.logic.Territory;
import com.cybersicilian.exile_command.post.Sessions;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * Everything that decides what a post reaches, the same on server and client: the commander's eye, the floor under
 * them ({@link Footprint}, which doesn't block their sight), the post's range and its town's {@link Territory}. A
 * point is reached when it is in range, inside the territory and a ray gets to it.
 */
public record Lookout(Vec3 eye, Footprint floor, int range, Territory land) {
    /**
     * Seen from the commander's own eyes while they stand at the post (the view's fog is drawn from the same point),
     * else from the post's eye point (tests, a player who just stepped off). The camera is never the viewpoint.
     */
    public static Lookout of(BlockGetter level, Player player, BlockPos post, int range, Territory land) {
        double reach = Sessions.REACH + 1;
        boolean there = player.distanceToSqr(post.getCenter()) <= reach * reach;
        Vec3 eye = there ? player.getEyePosition() : Sight.eye(post);
        double feet = there ? player.getY() : post.getY();
        return at(level, eye, feet, post, range, land);
    }

    /** A lookout at {@code eye} for someone whose feet are at height {@code feet}, at the post {@code post}. */
    public static Lookout at(BlockGetter level, Vec3 eye, double feet, BlockPos post, int range, Territory land) {
        int floorY = Mth.floor(feet - 0.001);
        Footprint floor = Footprint.flood(Mth.floor(eye.x), Mth.floor(eye.z), floorY, post.getX(), post.getZ(),
                (x, z) -> !level.getBlockState(new BlockPos(x, floorY, z)).getCollisionShape(level, new BlockPos(x, floorY, z)).isEmpty());
        return new Lookout(eye, floor, range, land);
    }

    /** A ray over the floor; never down through it to what lies beneath (the hall under the room). */
    public boolean clear(BlockGetter level, Vec3 to) {
        if (floor.covers(Mth.floor(to.x), Mth.floor(to.y), Mth.floor(to.z))) return false;
        return Sight.hit(level, eye, to, false, floor) == null;
    }

    /** In range, inside the territory and in sight. */
    public boolean reaches(BlockGetter level, Vec3 to) {
        return eye.distanceToSqr(to) <= (double) range * range && land.contains(to.x, to.z) && clear(level, to);
    }

    /** {@link #reaches} to a block: to just outside one of its faces, since a ray to its middle ends in itself. */
    public boolean reachesBlock(BlockGetter level, net.minecraft.core.BlockPos pos) {
        Vec3 c = Vec3.atCenterOf(pos);
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            if (reaches(level, c.add(d.getStepX() * 0.6, d.getStepY() * 0.6, d.getStepZ() * 0.6))) return true;
        }
        return false;
    }

    /** {@link #reaches} to the entity's eyes. */
    public boolean sees(BlockGetter level, Entity e) {
        return reaches(level, e.getEyePosition());
    }
}
