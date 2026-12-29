package com.cybersicilian.exile_core.defense;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/** One short-lived defender per paid soul. Bound to one hostile, it expires on
 * impact, loss of the target, an obstructed path or unloading the bell. */
final class GraveWarden {
    private final UUID target;
    private Vec3 position;
    private int age;

    GraveWarden(Vec3 start, Mob enemy) {
        position=start;
        target=enemy.getUUID();
    }

    boolean finished(ServerLevel level) {
        if (++age>90 || !(level.getEntity(target) instanceof Mob m) || !m.isAlive() || !(m instanceof Enemy)) return true;
        var delta=m.getBoundingBox().getCenter().subtract(position);
        var next=position.add(delta.normalize().scale(Math.min(.6,delta.length())));
        if (!TurretBlockEntity.inSight(level,position,next)) return true;
        position=next;
        if (age%2==0) {
            level.sendParticles(ParticleTypes.SOUL,position.x,position.y,position.z,2,.12,.3,.12,0);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,position.x,position.y+.2,position.z,4,.3,.1,.3,0);
        }
        if (delta.length()>.85) return false;
        m.hurt(level.damageSources().magic(),10);
        return true;
    }
}
