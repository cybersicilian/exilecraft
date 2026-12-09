package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Tolling Ring's death (#2084: it faded into a puff of dust): the bells fall silent one by one round the hoop, each
 * ringing a last note a little lower than the one before; the hoop cracks at its joints; the Ring drops out of the sky
 * and crashes to the floor, shaking the ground, and the tenor rings one last toll that runs out across the ground in
 * widening rings. Then the wreck breaks apart into bronze shards and old tower dust. Its clip ({@code death}, the rig's
 * {@code DEATH_*}) keeps the same clock: a bell every {@link #SILENT_EVERY} ticks, the crack at {@link #CRACK}, the fall
 * from {@link #DROP} and the crash at {@link #CRASH}. Server side, from {@link FrontierBoss#deathBeat}.
 */
final class TollingRingDeath {
    /** The Ring's own particles (boss_particles/tolling_ring.json). */
    private static final BossParticles.Set FX = BossParticles.of("tolling_ring");
    static final int SILENT_EVERY = TollingRingBells.DEATH_SILENT_EVERY;
    static final int CRACK = TollingRingBells.DEATH_CRACK;
    static final int DROP = 50;
    static final int CRASH = 64;
    /** The whole death: the last toll rings out over the wreck before it breaks apart. */
    static final int TICKS = 110;
    /** How far below it looks for the floor, and how far it falls with none. */
    private static final double FLOOR_SEARCH = 48.0;
    private static final double NO_FLOOR_FALL = 12.0;
    /** The idle clip's length in ticks (tolling_ring_rig.py's 16 s): its turn of the ring stops where death found it. */
    private static final int IDLE_TICKS = 320;

    private final TollingRingEntity ring;
    private double fromY;
    private double floorY;
    /** The game time it died: the model holds the idle's turn of the ring from here ({@code deathTurn}). */
    private long diedAt;

    TollingRingDeath(TollingRingEntity ring) {
        this.ring = ring;
    }

    /** Each tick of the death ({@code time} from 1). */
    void beat(ServerLevel level, int time) {
        ring.setDeltaMovement(Vec3.ZERO);
        if (time == 1) diedAt = level.getGameTime();
        int bell = time / SILENT_EVERY - 1;
        if (time % SILENT_EVERY == 0 && bell >= 0 && bell < TollingRingBells.COUNT) lastNote(level, bell);
        if (time == CRACK) {
            ring.playSound(BossSound.event("boss.tolling_ring.hoop_crack"), 1.6F, 0.7F);
            BossImpact.shake(level, ring.position(), 20.0, 0.2F, 12);
        }
        if (time == DROP) {
            fromY = ring.getY();
            floorY = floor(level);
        }
        if (time > DROP && time <= CRASH) {
            double u = (time - DROP) / (double) (CRASH - DROP);
            ring.carryTo(new Vec3(ring.getX(), Mth.lerp(u * u, fromY, floorY), ring.getZ()));
        }
        if (time == CRASH) crash(level);
        if (time > CRASH && (time - CRASH) % 4 == 0 && time - CRASH <= 28) lastToll(level, (time - CRASH) / 4);
    }

    /** At the end: the wreck breaks apart into shards and dust, with a thin last chime. */
    void end(ServerLevel level) {
        AABB wreck = new AABB(ring.position(), ring.position()).inflate(3.0, 0.0, 3.0).expandTowards(0.0, 1.5, 0.0);
        BossImpact.burst(level, "tolling_ring", wreck, 8);
        level.sendParticles(FX.get("shard"), ring.getX(), ring.getY() + 0.6, ring.getZ(), 40, 2.0, 0.4, 2.0, 0.15);
        level.sendParticles(FX.get("dust"), ring.getX(), ring.getY() + 0.4, ring.getZ(), 30, 2.4, 0.3, 2.4, 0.02);
        ring.playSound(SoundEvents.CHAIN_BREAK, 2.0F, 0.6F);
        ring.playSound(SoundEvents.BELL_BLOCK, 1.2F, 1.8F);
        BossImpact.shake(level, ring.position(), 14.0, 0.15F, 10);
    }

    /** Bell {@code i} rings once more, a step lower than the last, and hangs still (the model puts out its light). */
    private void lastNote(ServerLevel level, int i) {
        if (ring.parts().broken(TollingRingEntity.bell(i))) return; // gone already: only silence where it hung
        Vec3 at = ring.parts().boneAt("idle", (float) (diedAt % IDLE_TICKS), TollingRingEntity.bell(i));
        if (at == null) at = ring.position().add(0.0, 1.5, 0.0);
        level.sendParticles(FX.get("spark"), at.x, at.y, at.z, 8, 0.25, 0.3, 0.25, 0.1);
        level.sendParticles(FX.get("peal"), at.x, at.y - 0.4, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        ring.playSound(SoundEvents.BELL_BLOCK, 2.0F, 1.3F - i * 0.08F);
    }

    /** It hits the floor. */
    private void crash(ServerLevel level) {
        Vec3 at = ring.position();
        BossImpact.shake(level, at, 30.0, 0.85F, 28);
        level.sendParticles(FX.get("dust"), at.x, at.y + 0.3, at.z, 40, 2.5, 0.2, 2.5, 0.05);
        level.sendParticles(FX.get("shard"), at.x, at.y + 0.8, at.z, 30, 2.0, 0.5, 2.0, 0.2);
        level.sendParticles(FX.get("flake"), at.x, at.y + 1.0, at.z, 30, 2.5, 0.6, 2.5, 0.08);
        ring.playSound(BossSound.event("boss.tolling_ring.crash_iron"), 3.0F, 0.45F);
        ring.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.6F);
        ring.playSound(SoundEvents.BELL_BLOCK, 6.0F, 0.5F); // the last toll
        ring.playSound(SoundEvents.BELL_RESONATE, 4.0F, 0.45F);
    }

    /** The last toll runs out across the ground: ring {@code n} of seven, each wider and fainter. */
    private void lastToll(ServerLevel level, int n) {
        Vec3 at = ring.position();
        double radius = 3.5 + n * 2.5;
        int points = (int) (radius * 5.0);
        for (int i = 0; i < points; i++) {
            double a = i * Mth.TWO_PI / points;
            level.sendParticles(FX.get(n % 2 == 0 ? "peal" : "mark"), at.x + Math.cos(a) * radius, at.y + 0.15,
                    at.z + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** The floor under it: the first solid ground below, or a fall of {@link #NO_FLOOR_FALL} with none in reach. */
    private double floor(ServerLevel level) {
        Vec3 from = ring.position().add(0.0, 0.5, 0.0);
        HitResult hit = level.clip(new ClipContext(from, from.subtract(0.0, FLOOR_SEARCH, 0.0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY, ring));
        return hit.getType() == HitResult.Type.MISS ? ring.getY() - NO_FLOOR_FALL : hit.getLocation().y;
    }
}
