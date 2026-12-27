package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Validate a real crossing, never a tick or a preview. Use the standing body, even on a crouched return. */
public final class ReturnFooting {
    private static final double CONTACT = 1.0e-5;

    private ReturnFooting() {}

    /** Keep fractional coordinates. Only a deliberate recovery (or a lost home) may pick an adjacent pad. */
    static Vec3 choose(ServerLevel level, Vec3 target, EntityDimensions body, boolean recover) {
        if (safe(level, target, body)) return target;
        if (!recover) return null;
        BlockPos origin = BlockPos.containing(target);
        double fraction = target.y - origin.getY();
        // Bounded, nearest ring first. No heightmap, placement or search through a player's base.
        for (int ring = 0; ring <= 2; ring++) {
            for (int dy : new int[]{0, 1, -1}) {
                for (int dx = -ring; dx <= ring; dx++) {
                    for (int dz = -ring; dz <= ring; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                        Vec3 feet = Vec3.atBottomCenterOf(origin.offset(dx, dy, dz));
                        if (fraction != 0) {
                            Vec3 partial = feet.add(0, fraction, 0);
                            if (!partial.equals(target) && safe(level, partial, body)) return partial;
                        }
                        if (!feet.equals(target) && safe(level, feet, body)) return feet;
                    }
                }
            }
        }
        return null;
    }

    static boolean safe(ServerLevel level, Vec3 feet, EntityDimensions size) {
        return safe(level, feet, size, null);
    }

    /** The traveller may occupy the departure pad. Check it before touching the far end. */
    public static boolean safe(ServerLevel level, Vec3 feet, EntityDimensions size, @javax.annotation.Nullable Entity traveller) {
        return safe(level, feet, size, traveller, true);
    }

    static boolean safe(ServerLevel level, Vec3 feet, EntityDimensions size, @javax.annotation.Nullable Entity traveller,
            boolean load) {
        double w = size.width() / 2.0, h = size.height();
        if (!(w > 0 && w <= 8 && h > 0 && h <= 64)) return false;
        AABB body = new AABB(feet.x - w, feet.y, feet.z - w, feet.x + w, feet.y + h, feet.z + w);
        var border = level.getWorldBorder();
        if (!(body.minY >= level.getMinBuildHeight() + CONTACT && body.maxY <= level.getMaxBuildHeight()
                && body.minX >= border.getMinX() && body.maxX <= border.getMaxX()
                && body.minZ >= border.getMinZ() && body.maxZ <= border.getMaxZ())) return false;

        int left = Mth.floor(body.minX), right = Mth.floor(Math.nextDown(body.maxX));
        int near = Mth.floor(body.minZ), far = Mth.floor(Math.nextDown(body.maxZ));
        // Travellers may have been away for days. A real return can reload just its destination chunks.
        for (int x = left >> 4; x <= right >> 4; x++) {
            for (int z = near >> 4; z <= far >> 4; z++) {
                if (!LoadedBlockGrid.ready(level, x << 4, z << 4)) {
                    if (!load) return false;
                    level.getChunk(x, z);
                }
            }
        }
        BlockPos low = new BlockPos(left, Mth.floor(body.minY - CONTACT), near);
        BlockPos high = new BlockPos(right, Mth.floor(Math.nextDown(body.maxY)), far);
        for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
            if (!LoadedBlockGrid.ready(level, pos) || hazardous(level.getBlockState(pos))) return false;
        }
        if (!level.noCollision(traveller, body)) return false;
        // A wall beside the player, another entity or the top of an open trapdoor is not a floor.
        // Test actual collision shapes directly below the centre, including slabs and other partial floors.
        double foot = Math.min(w, 0.05);
        AABB contact = new AABB(feet.x - foot, feet.y - CONTACT, feet.z - foot, feet.x + foot, feet.y, feet.z + foot);
        return level.getBlockCollisions(null, contact).iterator().hasNext();
    }

    static boolean hazardous(BlockState state) {
        // Recovery can start with Shift still down. Scaffolding would let a descending traveller fall.
        return state.is(Blocks.SCAFFOLDING) || !state.getFluidState().isEmpty()
                || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS)
                || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE)
                || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.POINTED_DRIPSTONE)
                || state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY);
    }
}
