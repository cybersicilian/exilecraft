package rearth.oritech.api.laser;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import rearth.oritech.block.behavior.LaserArmBlockBehavior;
import rearth.oritech.block.entity.laser.LaserMirrorBlockEntity;
import rearth.oritech.init.OritechConfig;
import rearth.oritech.init.TagContent;

/** A paid pulse from an optical outlet. The outlet has no wire input, miner, or emitter inventory. */
public final class BeamOutlet {
    private BeamOutlet() {}

    public static void emit(ServerLevel level, BlockPos origin, Direction face, long power) {
        if (power <= 0) return;
        var config = OritechConfig.laserArmConfig;
        int range = config.range.get();
        BlockPos first = LaserBeams.nextSolid(level, origin, face.getNormal(), range);
        Vec3 head = origin.getCenter();
        if (first == null) {
            BlockPos last = origin;
            for (int i = 0; i < range && level.isLoaded(last.relative(face)); i++) last = last.relative(face);
            if (last.equals(origin)) return;
            shine(level, head, last.getCenter());
            BeamWork.work(level, java.util.List.of(head, last.getCenter()), power);
            return;
        }
        var path = LaserBeams.trace(level, first, range, config.maxMirrorHops.get());
        for (var bounce : path.bounces()) {
            if (level.getBlockEntity(bounce.mirror()) instanceof LaserMirrorBlockEntity mirror)
                mirror.light(level.getGameTime(), bounce.next());
        }
        var points = LaserBeams.points(level, head, first, path, range);
        for (int i = 1; i < points.size(); i++) shine(level, points.get(i - 1), points.get(i));
        if (BeamWork.work(level, points, power) > 0 || path.target() == null) return;
        BlockPos target = path.target();
        var state = level.getBlockState(target);
        if (state.is(TagContent.LASER_POWERED))
            LaserArmBlockBehavior.power(level, target, state, level.getBlockEntity(target), power, null);
    }

    private static void shine(ServerLevel level, Vec3 from, Vec3 to) {
        if (level.getGameTime() % 10 == 0) {
            float damage = OritechConfig.laserArmConfig.damageTickBase.get().floatValue();
            LaserBeams.crossing(level, from, to, entity -> entity.hurt(level.damageSources().lightningBolt(), damage));
        }
        if (level.getGameTime() % 4 != 0) return;
        int steps = Math.min(64, (int) Math.ceil(from.distanceTo(to) * 2));
        for (int i = 1; i <= steps; i++) {
            Vec3 point = from.lerp(to, (double) i / steps);
            level.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
    }
}
