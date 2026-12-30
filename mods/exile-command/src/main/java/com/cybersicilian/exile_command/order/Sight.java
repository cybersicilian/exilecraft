package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.logic.Footprint;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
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
 * The block ray a post sees by, and who it can order. Glass, panes and bars ({@code #exile_command:see_through}) don't
 * block the ray, so a command post room can have windows; fluids don't either, nor the commander's own floor
 * ({@link Footprint}), nor the first {@link #LEAVES} leaf blocks on the way. What a post reaches (eye, floor, range,
 * territory) is a {@link Lookout}.
 */
public final class Sight {
    /**
     * Leaf blocks a ray passes before the next one stops it (#523): a look down through one tree's crown reaches the
     * ground and the townspeople under it, a long look across a forest does not. The same for sight and for picking
     * ground, so what the view shows under a canopy can be ordered there.
     */
    public static final int LEAVES = 3;

    private Sight() {
    }

    /** The eye point of a player standing at a post placed at {@code post}. */
    public static Vec3 eye(BlockPos post) {
        return new Vec3(post.getX() + 0.5, post.getY() + 1.62, post.getZ() + 0.5);
    }

    /** A ray with no floor to look over. */
    public static boolean clear(BlockGetter level, Vec3 from, Vec3 to) {
        return hit(level, from, to, false, Footprint.NONE) == null;
    }

    /**
     * The first block a ray from {@code from} to {@code to} meets, skipping see-through blocks and those {@code floor}
     * covers; with {@code outline} it tests outline shapes (for picking ground), else collision shapes (for sight).
     */
    @Nullable
    public static BlockHitResult hit(BlockGetter level, Vec3 from, Vec3 to, boolean outline, Footprint floor) {
        int[] leaves = {0};
        return BlockGetter.traverseBlocks(from, to, level, (lvl, pos) -> {
            BlockState s = lvl.getBlockState(pos);
            if (s.isAir() || s.is(CommandRegistries.SEE_THROUGH) || floor.covers(pos.getX(), pos.getY(), pos.getZ())) return null;
            if (s.is(BlockTags.LEAVES) && ++leaves[0] <= LEAVES) return null;
            VoxelShape shape = outline ? s.getShape(lvl, pos) : s.getCollisionShape(lvl, pos);
            return shape.isEmpty() ? null : shape.clip(from, to, pos);
        }, lvl -> null);
    }

    /** A unit the player may order: a pathfinding mob in the tag or enlisted ({@link Roles#unit}), alive, and not someone else's pet. */
    public static boolean commandable(Entity e, Player player) {
        if (!(e instanceof PathfinderMob m) || !m.isAlive() || !Roles.unit(m)
                || !Roles.permitsOrder(m, player.getUUID())) return false;
        return !(e instanceof OwnableEntity o) || o.getOwnerUUID() == null || o.getOwnerUUID().equals(player.getUUID());
    }
}
