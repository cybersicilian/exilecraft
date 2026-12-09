package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.boss.BossWreck;
import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * It wades through: what stands in its body's way as it walks (leaves, glass, fences, logs, a wall of planks; whatever
 * its {@link BossWreck.Grade} allows) breaks, so a big boss does not stop at a hedge or step round a hut. Its floor is
 * never touched: the box starts a little above its feet. Checked every few ticks, and only while it means to move.
 */
public final class Trample implements Passive {
    private static final int EVERY = 4;
    private final BossWreck.Grade grade;
    private final SoundEvent sound;

    public Trample(BossWreck.Grade grade, SoundEvent sound) {
        this.grade = grade;
        this.sound = sound;
    }

    @Override
    public void tick(FrontierBoss boss, ServerLevel level, Stance stance) {
        if (boss.tickCount % EVERY != 0 || (boss.getNavigation().isDone() && !boss.horizontalCollision)) return;
        Vec3 ahead = Vec3.directionFromRotation(0.0F, boss.yBodyRot).scale(0.75);
        AABB body = boss.getBoundingBox();
        AABB box = new AABB(body.minX, body.minY + 0.6, body.minZ, body.maxX, body.maxY, body.maxZ)
                .move(ahead).inflate(0.1, 0.0, 0.1);
        if (boss.wreck().clear(level, box, grade) > 0) boss.playSound(sound, 1.5F, 0.6F);
    }
}
