package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.GroundLane;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Kaplan's Axe, the first of his three actors (docs/bosses/23-kaplan.md, Attacks), with its first move, the Felling
 * Stroke: he plants ({@link KaplanStride#PLANT}), raises the axe over his hood while an ember lane {@code 2 * HALF}
 * wide runs from his feet {@link #REACH} blocks toward his target ({@link #TELL} ticks), and brings it down: {@link
 * #STROKE} of an on-band player's health to anyone in the lane, and {@link #KEY_CUT} of a key's health to every key in
 * it. The axe sticks in the deck for {@link #STUCK} ticks and takes {@link #WRENCH} to wrench free, and he can't step
 * while it is in: the window to take a bay's last key, planted over a bay that is nearly cut. Each stroke asks the
 * AttackDirector first.
 */
final class KaplanAxe {
    static final int TELL = 35;
    static final int STUCK = 60;
    static final int WRENCH = 20;
    /** Ticks between strokes, before the director has its say. */
    static final int REST = 50;
    static final double REACH = 34.0;
    static final double HALF = 3.5;
    static final float STROKE = 0.45F;
    static final float KEY_CUT = 0.4F;

    private final KaplanEntity him;
    private int stuck;
    private int rest = REST;
    private boolean swinging;

    KaplanAxe(KaplanEntity him) {
        this.him = him;
    }

    /** Swinging, or stuck in the deck: he can't step. */
    boolean busy() {
        return swinging || stuck > 0;
    }

    void reset() {
        if (stuck > 0) him.parts().stop(KaplanBody.Cue.STUCK.clip); // his hitboxes let the axe out of the deck
        swinging = false;
        stuck = 0;
        rest = REST;
    }

    void tick(ServerLevel level, @Nullable Player target) {
        if (stuck > 0) {
            if (--stuck == WRENCH) {
                KaplanBody.cue(him, KaplanBody.Cue.WRENCH);
                Vec3 at = him.feetAt();
                level.playSound(null, at.x, at.y, at.z, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE,
                        4.0F, 0.5F);
            }
            return;
        }
        if (swinging || target == null || --rest > 0) return;
        Vec3 feet = him.feetAt();
        if (Math.hypot(target.getX() - feet.x, target.getZ() - feet.z) > REACH + 4.0) return; // he strides nearer first
        if (!him.director().admit(target.getUUID(), level.getGameTime(), KaplanStride.PLANT + TELL)) {
            rest = 10;
            return;
        }
        swinging = true;
        him.stride().plant(target.getZ() > feet.z);
        KaplanBody.cue(him, KaplanBody.Cue.PLANT);
        him.windupFor(KaplanStride.PLANT, null, () -> tell(level, target));
    }

    /** Planted: the axe goes up and the lane is drawn toward the target where they stand now. */
    private void tell(ServerLevel level, Player target) {
        if (!him.canAct()) {
            swinging = false;
            return;
        }
        Vec3 from = him.feetAt();
        Vec3 dir = new Vec3(target.getX() - from.x, 0.0, target.getZ() - from.z);
        dir = dir.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : dir.normalize();
        Vec3 aim = dir;
        GroundLane lane = new GroundLane(from, from.add(dir.scale(REACH)), HALF, KaplanEntity.FX.get("ember"));
        KaplanBody.cue(him, KaplanBody.Cue.FELL);
        level.playSound(null, from.x, from.y + KaplanEntity.HEIGHT, from.z, SoundEvents.RAVAGER_ROAR,
                SoundSource.HOSTILE, 4.0F, 0.4F);
        him.windupFor(TELL, lane, () -> land(level, from, aim));
    }

    private void land(ServerLevel level, Vec3 from, Vec3 dir) {
        swinging = false;
        if (!him.canAct()) return; // brought low or fallen while it was up: the blow is lost
        stuck = STUCK + WRENCH;
        rest = REST;
        KaplanBody.cue(him, KaplanBody.Cue.STUCK);
        float damage = (float) (KaplanEntity.BAND * STROKE);
        for (Player p : level.getEntitiesOfClass(Player.class, him.arena().floor(), p -> p.isAlive() && !p.isSpectator())) {
            if (inLane(p.position(), from, dir)) p.hurt(him.damageSources().mobAttack(him), damage);
        }
        for (SpanKey k : level.getEntitiesOfClass(SpanKey.class, him.arena().overSpan().inflate(2.0), k -> k.heldBy(him))) {
            if (inLane(k.position(), from, dir)) k.strike(KEY_CUT);
        }
        for (double d = 2.0; d <= REACH; d += 3.0) {
            Vec3 at = from.add(dir.scale(d));
            level.sendParticles(KaplanEntity.FX.get("char_flake"), at.x, at.y + 0.2, at.z, 4, HALF / 2, 0.1, 0.6, 0.08);
        }
        Vec3 bite = from.add(dir.scale(REACH / 2));
        level.playSound(null, bite.x, bite.y, bite.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 5.0F, 0.5F);
        level.playSound(null, bite.x, bite.y, bite.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0F, 0.7F);
    }

    /** Whether {@code at} is in the lane from {@code from} along {@code dir}, on or a little over the deck. */
    static boolean inLane(Vec3 at, Vec3 from, Vec3 dir) {
        double dx = at.x - from.x, dz = at.z - from.z;
        double along = dx * dir.x + dz * dir.z;
        double across = Math.abs(dx * dir.z - dz * dir.x);
        return along >= -1.0 && along <= REACH && across <= HALF && at.y >= from.y - 1.0 && at.y <= from.y + 4.0;
    }
}
