package rearth.oritech.api.laser;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import rearth.oritech.block.blocks.laser.LaserMirrorBlock;
import rearth.oritech.init.TagContent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A beam's path (pack change 13, #1104). The Enderic Laser aims at its first block; while that block is a laser
 * mirror ({@code #oritech:laser_mirrors}), the beam leaves through the mirror's FACING side and goes on to the first
 * block in that line it can't pass (air, fluids and {@code #oritech:laser_passthrough} let it by: buds, and Exile Core's
 * sapphire glass, the one window a beam crosses; ordinary glass it cuts, pack change 16).
 * A powered Laser Mirror sends it out of its switched face instead ({@link #face}, #1346).
 */
public final class LaserBeams {
    private LaserBeams() {}

    /** One bend of a beam: a mirror and the block its beam reaches next (null when it reaches nothing in range). */
    public record Bounce(BlockPos mirror, @Nullable BlockPos next) {}

    /**
     * Where a beam aimed at {@code first} ends. {@code target} is the block it acts on, or null when the last mirror
     * points at nothing in range or the beam runs out of hops.
     */
    public record Path(@Nullable BlockPos target, List<Bounce> bounces) {}

    public static boolean isMirror(BlockState state) {
        return state.is(TagContent.LASER_MIRRORS) && state.hasProperty(BlockStateProperties.FACING);
    }

    /**
     * The side a mirror sends its beam out of: the Laser Mirror's switched face while a signal holds it (#1346), else
     * FACING. Other blocks in {@code #oritech:laser_mirrors} have only FACING.
     */
    public static Direction face(BlockState state) {
        if (state.hasProperty(LaserMirrorBlock.SWITCHED) && state.getValue(LaserMirrorBlock.POWERED))
            return state.getValue(LaserMirrorBlock.SWITCHED);
        return state.getValue(BlockStateProperties.FACING);
    }
    
    public static Path trace(Level level, BlockPos first, int range, int maxHops) {
        var bounces = new ArrayList<Bounce>();
        var at = first;
        while (at != null) {
            var state = level.getBlockState(at);
            if (!isMirror(state)) return new Path(at, bounces);
            if (bounces.size() >= maxHops) return new Path(null, bounces);
            var next = nextSolid(level, at, face(state).getNormal(), range);
            bounces.add(new Bounce(at, next));
            at = next;
        }
        return new Path(null, bounces);
    }

    private static @Nullable BlockPos nextSolid(Level level, BlockPos from, Vec3i step, int range) {
        var at = from.mutable();
        for (int i = 0; i < range; i++) {
            at.move(step);
            if (!level.isLoaded(at)) return null;
            var state = level.getBlockState(at);
            if (!passes(state)) return at.immutable();
        }
        return null;
    }

    /**
     * The points a beam from {@code head} aimed at {@code first} runs through: the head, the first block, then each
     * bounce's next block, or {@code range} blocks out of a last mirror that points at nothing (pack change 15).
     */
    public static List<Vec3> points(Level level, Vec3 head, BlockPos first, Path path, int range) {
        var points = new ArrayList<Vec3>(path.bounces().size() + 2);
        points.add(head);
        points.add(Vec3.atCenterOf(first));
        for (var bounce : path.bounces()) {
            if (bounce.next() != null) {
                points.add(Vec3.atCenterOf(bounce.next()));
                continue;
            }
            var state = level.getBlockState(bounce.mirror());
            if (isMirror(state))
                points.add(Vec3.atCenterOf(bounce.mirror()).add(Vec3.atLowerCornerOf(face(state).getNormal()).scale(range)));
        }
        return points;
    }

    public static boolean passes(BlockState state) {
        return state.isAir() || !state.getFluidState().isEmpty() || state.is(TagContent.LASER_PASSTHROUGH);
    }

    /** Every living thing whose box the segment {@code from}..{@code to} crosses. */
    public static void crossing(Level level, Vec3 from, Vec3 to, Consumer<LivingEntity> hit) {
        var box = new AABB(from, to).inflate(0.5);
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            if (entity.getBoundingBox().inflate(0.1).clip(from, to).isPresent()) hit.accept(entity);
        }
    }
}
