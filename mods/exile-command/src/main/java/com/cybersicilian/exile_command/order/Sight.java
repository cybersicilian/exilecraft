package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile_command.CommandRegistries;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What a post can see and who it can order, the same on server (authoritative) and client (drawing). Sight is a
 * block ray from the post's eye; glass, panes and bars ({@code #exile_command:see_through}) don't block it, so a
 * command post room can have windows. Fluids don't block it either.
 */
public final class Sight {
    private Sight() {
    }

    /** The eye point of a player standing at a post placed at {@code post}. */
    public static Vec3 eye(BlockPos post) {
        return new Vec3(post.getX() + 0.5, post.getY() + 1.62, post.getZ() + 0.5);
    }

    public static boolean clear(BlockGetter level, Vec3 from, Vec3 to) {
        return hit(level, from, to, false) == null;
    }

    /**
     * The first block a ray from {@code from} to {@code to} meets, skipping see-through blocks; with
     * {@code outline} it tests outline shapes (for picking ground), else collision shapes (for sight).
     */
    @Nullable
    public static BlockHitResult hit(BlockGetter level, Vec3 from, Vec3 to, boolean outline) {
        return BlockGetter.traverseBlocks(from, to, level, (lvl, pos) -> {
            BlockState s = lvl.getBlockState(pos);
            if (s.isAir() || s.is(CommandRegistries.SEE_THROUGH)) return null;
            VoxelShape shape = outline ? s.getShape(lvl, pos) : s.getCollisionShape(lvl, pos);
            return shape.isEmpty() ? null : shape.clip(from, to, pos);
        }, lvl -> null);
    }

    /** A unit the player may order: a pathfinding mob in the tag, alive, and not someone else's pet. */
    public static boolean commandable(Entity e, Player player) {
        if (!(e instanceof PathfinderMob m) || !m.isAlive() || !m.getType().is(CommandRegistries.COMMANDABLE)) return false;
        return !(e instanceof OwnableEntity o) || o.getOwnerUUID() == null || o.getOwnerUUID().equals(player.getUUID());
    }

    /** In range of the post and in its sight (to the unit's eyes), seen from a player standing at the post. */
    public static boolean sees(BlockGetter level, BlockPos post, int range, Entity e) {
        return sees(level, eye(post), range, e);
    }

    /** In range of {@code eye} and in its sight, to the unit's eyes. */
    public static boolean sees(BlockGetter level, Vec3 eye, int range, Entity e) {
        Vec3 to = e.getEyePosition();
        return eye.distanceToSqr(to) <= (double) range * range && clear(level, eye, to);
    }

    /**
     * Where a post sees from: the commander's own eyes while they stand at it (the view's fog is drawn from the same
     * point, so what is uncovered is what can be ordered), else the post's eye point (tests, a player who just
     * stepped off). The camera hanging over the town is never the viewpoint.
     */
    public static Vec3 viewpoint(Player player, BlockPos post) {
        double reach = com.cybersicilian.exile_command.post.Sessions.REACH + 1;
        return player.distanceToSqr(post.getCenter()) <= reach * reach ? player.getEyePosition() : eye(post);
    }
}
