package rearth.oritech.api.laser;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import rearth.oritech.block.behavior.LaserArmBlockBehavior;
import rearth.oritech.block.entity.laser.LaserMirrorBlockEntity;
import rearth.oritech.init.OritechConfig;
import rearth.oritech.init.TagContent;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** A relay takes a paid pulse before the arm can mine its block. No dependency on the relay's mod. */
public final class BeamRelays {
    private BeamRelays() {}
    private static final Map<Block, Receiver> RECEIVERS = new ConcurrentHashMap<>();

    @FunctionalInterface
    public interface Receiver {
        void receive(ServerLevel level, BlockPos target, Direction entry, long power, BlockPos emitter, int range, int hops);
    }

    public static void register(Block block, Receiver receiver) {
        RECEIVERS.put(block, receiver);
    }

    public static boolean accepts(Block block) {
        return RECEIVERS.containsKey(block);
    }

    public static boolean receive(ServerLevel level, BlockPos target, List<Vec3> points, long power, BlockPos source, int range, int hops) {
        var receiver = RECEIVERS.get(level.getBlockState(target).getBlock());
        if (receiver == null) return false;
        Vec3 toward = points.get(points.size() - 2).subtract(target.getCenter());
        receiver.receive(level, target, Direction.getNearest(toward.x, toward.y, toward.z), power, source, range, hops);
        return true;
    }

    /** A direct shot reaches the same optical input as the last segment of a reflected shot. */
    public static boolean direct(ServerLevel level, BlockPos target, Vec3 head, long power, BlockPos source) {
        if (power <= 0 || !level.isLoaded(target) || !accepts(level.getBlockState(target).getBlock())) return false;
        var config = OritechConfig.laserArmConfig;
        return receive(level, target, List.of(head, target.getCenter()), power, source,
                config.range.get(), config.maxMirrorHops.get());
    }

    /** Append the actual path through mirrors, ending at the unloaded boundary or range in open air. */
    public static BlockPos trace(ServerLevel level, BlockPos origin, Direction face, int range, int hops, List<Vec3> points) {
        BlockPos first = LaserBeams.nextSolid(level, origin, face.getNormal(), range);
        if (first == null) {
            points.add(origin.getCenter());
            points.add(openEnd(level, origin, face, range).getCenter());
            return null;
        }
        var path = LaserBeams.trace(level, first, range, hops);
        for (var bounce : path.bounces()) {
            if (level.getBlockEntity(bounce.mirror()) instanceof LaserMirrorBlockEntity mirror)
                mirror.light(level.getGameTime(), bounce.next());
        }
        points.addAll(LaserBeams.points(level, origin.getCenter(), first, path, range));
        if (!path.bounces().isEmpty()) {
            var last = path.bounces().getLast();
            if (last.next() == null) {
                var direction = LaserBeams.face(level.getBlockState(last.mirror()));
                points.set(points.size() - 1, openEnd(level, last.mirror(), direction, range).getCenter());
            }
        }
        return path.target();
    }

    private static BlockPos openEnd(ServerLevel level, BlockPos from, Direction face, int range) {
        for (int i = 0; i < range && level.isLoaded(from.relative(face)); i++) from = from.relative(face);
        return from;
    }

    public static void power(ServerLevel level, BlockPos target, long power, BlockPos source) {
        var state = level.getBlockState(target);
        if (state.is(TagContent.LASER_POWERED))
            LaserArmBlockBehavior.power(level, target, state, level.getBlockEntity(target), power, source);
    }

    public static float damage() {
        return OritechConfig.laserArmConfig.damageTickBase.get().floatValue();
    }
}
