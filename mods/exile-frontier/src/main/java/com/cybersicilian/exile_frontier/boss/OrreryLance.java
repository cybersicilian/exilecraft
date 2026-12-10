package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Gale Orrery's vane lance (Ian, 2026-12-03: "the compass pointer at the top should also freely move and have an
 * attack", #2043). Between gusts the weathervane stops swinging and locks on one player: its arrowhead lights, a
 * whistle rises, and a dotted line of wind runs from the head to them, with a ring where they stand. After
 * {@link #TELL} ticks a narrow bolt of wind shoots down that line: whoever it passes through is hit and thrown along it.
 * The line is fixed when the tell starts, so a sidestep out of the ring is the dodge, and it stops at the first block.
 *
 * <p>It only ever aims in the quiet of the gust cycle, so the vane never shows a lance and a gust's bearing at once,
 * and its tell goes through the attack director like every other. Once the vane is broken off there is no lance.
 */
final class OrreryLance {
    /** The Orrery's own particles (boss_particles/gale_orrery.json). */
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    /** Ticks from the vane locking on to the bolt. */
    static final int TELL = 25;
    /** Ticks between lances, phase one and after. */
    private static final int EVERY = 200;
    private static final int EVERY_LATER = 150;
    /** How far the bolt flies before it is spent. */
    static final double RANGE = 40.0;
    /** How far either side of its line it hits. */
    private static final double HALF_WIDTH = 0.5;
    private static final float SHARE = 0.75F;
    private static final double PUSH = 1.6;
    /** The arrowhead stands this far out from the vane's hub, in blocks (23.5 px). */
    private static final double HEAD = 1.47;

    private final GaleOrreryEntity orrery;
    private int timer;
    private long aimedAt = Long.MIN_VALUE / 2;

    OrreryLance(GaleOrreryEntity orrery) {
        this.orrery = orrery;
    }

    /** Whether a lance is being aimed. */
    boolean aiming(long now) {
        return now - aimedAt < TELL;
    }

    /**
     * Server, each tick of the fight. Once it is due, it aims in the quiet after a gust lands: {@code gustTimer} ticks
     * into a cycle whose next tell starts at {@code tellAt}, there must be room for the whole lance first.
     */
    void tick(ServerLevel level, int gustTimer, int tellAt) {
        if (++timer < (orrery.phase() >= 2 ? EVERY_LATER : EVERY)) return;
        if (gustTimer < 5 || gustTimer + TELL + 5 > tellAt || orrery.engaged(level.getGameTime())) return; // not mid-string
        List<Player> players = orrery.playersInReach();
        if (players.isEmpty()) return;
        Player p = players.get(orrery.getRandom().nextInt(players.size()));
        if (start(level, p)) timer = 0;
    }

    /** The vane's hub, where the lance's line is drawn from; null before the Orrery's first tick. */
    @Nullable
    Vec3 hub() {
        return OrreryRings.at(orrery, GaleOrreryEntity.VANE_PART, 0);
    }

    /**
     * Locks the vane on {@code target} and winds up the bolt, unless the vane is broken, the Orrery is busy or
     * revealing, the target is out of sight, or the attack director has no room. Package-private for its GameTest.
     */
    boolean start(ServerLevel level, LivingEntity target) {
        if (orrery.parts().broken(GaleOrreryEntity.VANE_PART) || orrery.windingUp() || orrery.revealing()) return false;
        Vec3 hub = hub();
        if (hub == null) return false;
        Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        Vec3 dir = aim.subtract(hub).normalize();
        Vec3 from = hub.add(dir.scale(HEAD));
        if (level.clip(new ClipContext(from, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, orrery)).getType()
                != HitResult.Type.MISS) return false;
        if (!orrery.director.admit(target.getUUID(), level.getGameTime(), TELL)) return false;
        Vec3 to = stop(level, from, from.add(dir.scale(RANGE)));
        aimedAt = level.getGameTime();
        orrery.lockVane(dir);
        level.playSound(null, hub.x, hub.y, hub.z, SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 3.0F, 0.8F);
        orrery.windup(8, () -> whistle(level, 1.1F));
        orrery.windup(16, () -> whistle(level, 1.4F));
        orrery.windup(TELL, new Line(from, aim, target.position()), () -> strike(level, from, to, dir));
        return true;
    }

    private void whistle(ServerLevel level, float pitch) {
        if (orrery.parts().broken(GaleOrreryEntity.VANE_PART)) return;
        Vec3 hub = hub();
        if (hub != null) level.playSound(null, hub.x, hub.y, hub.z, SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 3.0F, pitch);
    }

    /** The bolt: everyone its line passes through, up to the first block, is hit and thrown along it. */
    private void strike(ServerLevel level, Vec3 from, Vec3 to, Vec3 dir) {
        orrery.unlockVane();
        if (orrery.parts().broken(GaleOrreryEntity.VANE_PART)) return; // knocked off while it aimed
        float damage = (float) orrery.getAttributeValue(Attributes.ATTACK_DAMAGE) * SHARE;
        Vec3 shove = new Vec3(dir.x, 0.0, dir.z).normalize().scale(PUSH * orrery.gustShare());
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(HALF_WIDTH + 1.0),
                e -> e != orrery && e.isAlive() && !(e instanceof BossPartEntity) && !(e instanceof OrreryPlanetEntity)
                        && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            if (e.getBoundingBox().inflate(HALF_WIDTH).clip(from, to).isEmpty()) continue;
            if (e.hurt(BossDamage.blow(orrery, "gale_orrery_lance"), damage)) {
                e.push(shove.x, 0.4, shove.z);
                e.hurtMarked = true;
            }
        }
        double length = to.distanceTo(from);
        for (double d = 0.0; d < length; d += 0.75) {
            Vec3 at = from.add(dir.scale(d));
            // Count 0 makes the offsets a velocity: the wind streams down the line.
            level.sendParticles(FX.get("gale"), at.x, at.y, at.z, 0, dir.x, dir.y, dir.z, 0.9);
        }
        level.sendParticles(FX.get("gale"), to.x, to.y, to.z, 8, 0.4, 0.4, 0.4, 0.1);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.BREEZE_SHOOT, SoundSource.HOSTILE, 3.0F, 0.8F);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 2.5F, 0.9F);
    }

    /** Where the bolt stops between {@code from} and {@code to}: at the first block in its way. */
    private Vec3 stop(ServerLevel level, Vec3 from, Vec3 to) {
        HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, orrery));
        return wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
    }

    /**
     * The lance's tell: a dotted line of wind from the arrowhead to the target, a mote running down it that reaches them
     * as the bolt flies, and a ring on the ground where they stood when the vane locked on.
     */
    private record Line(Vec3 from, Vec3 aim, Vec3 feet) implements GroundTell {
        @Override
        public void draw(ServerLevel level, double progress) {
            Vec3 run = aim.subtract(from);
            double length = run.length();
            for (double d = 0.0; d <= length; d += 1.2) {
                Vec3 at = from.add(run.scale(d / length));
                level.sendParticles(FX.get("mote"), at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
            Vec3 mote = from.add(run.scale(Math.min(1.0, progress)));
            level.sendParticles(FX.get("gale"), mote.x, mote.y, mote.z, 1, 0.0, 0.0, 0.0, 0.0);
            for (int i = 0; i < 10; i++) {
                double a = i * Math.PI / 5.0;
                level.sendParticles(FX.get("mark"), feet.x + Math.cos(a) * 1.0, feet.y + 0.1,
                        feet.z + Math.sin(a) * 1.0, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    /** The vane's yaw for a line along {@code dir}: the world yaw it points, as {@code GaleOrreryEntity}'s VANE. */
    static float yaw(Vec3 dir) {
        return (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
    }

    /** How far below level a line along {@code dir} dips, in degrees. */
    static float dip(Vec3 dir) {
        return (float) (Mth.atan2(-dir.y, Math.hypot(dir.x, dir.z)) * Mth.RAD_TO_DEG);
    }
}
