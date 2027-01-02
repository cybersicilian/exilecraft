package rearth.oritech.api.laser;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import rearth.oritech.init.OritechConfig;
import java.util.ArrayList;

/** A paid pulse from an optical outlet. The outlet has no wire input, miner, or emitter inventory. */
public final class BeamOutlet {
    private BeamOutlet() {}

    public static void emit(ServerLevel level, BlockPos origin, Direction face, long power) {
        if (power <= 0) return;
        var config = OritechConfig.laserArmConfig;
        int range = config.range.get();
        int hops = config.maxMirrorHops.get();
        var points = new ArrayList<Vec3>();
        BlockPos target = BeamRelays.trace(level, origin, face, range, hops, points);
        for (int i = 1; i < points.size(); i++) shine(level, points.get(i - 1), points.get(i));
        if (BeamWork.work(level, points, power) > 0 || target == null) return;
        if (!BeamRelays.receive(level, target, points, power, null, range, hops))
            BeamRelays.power(level, target, power, null);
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
