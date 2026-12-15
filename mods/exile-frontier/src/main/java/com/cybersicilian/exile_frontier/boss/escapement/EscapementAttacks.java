package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity.Blow;
import com.cybersicilian.exile_frontier.boss.escapement.EscapementRig.Act;
import com.cybersicilian.exile_frontier.boss.parts.Kneel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Escapement's blows, slice 1: the Going Train (docs/bosses/16-escapement.md § Attacks, phase 1; #3103). Each is a
 * fair blow through {@code FrontierBoss.windup}, asked of the {@code AttackDirector} first, its tell drawn on the floor
 * in brass. Damage is its attack damage (the Pallet Strike, 30% of an on-band player's health) times the blow's weight.
 * <ul>
 *   <li><b>Pallet Strike</b>: the right anchor raised over the hood (24 ticks, a ratchet), slammed down along a strip 3
 *   wide and 8 long from a block before it. The anchor stays in the floor 12 ticks: a free hit on its forearm. With its
 *   right forearm broken it strikes with the left.</li>
 *   <li><b>Tooth Fan</b>: the wheel whirs back (30); five of its own {@link EscapementTooth}s roll out in a 60° fan at
 *   0.6 blocks a tick, aimed in 3D. Fewer than five teeth on its back, no fan.</li>
 *   <li><b>Winding Step</b>: it crouches and coils (30, a brass line 3 wide and 10 long on the floor), then lunges ten
 *   blocks along it at a block a tick, knocking down whoever it meets, and ends facing away for 10 ticks.</li>
 *   <li><b>The Lock</b>, every {@link #LOCK_EVERY} ticks: 40 ticks of tell (the tick quickening, arms rising, the face's
 *   hands spinning to 12), then the clunk and {@link #LOCK_TICKS} ticks frozen, banking the hits it takes.</li>
 * </ul>
 */
final class EscapementAttacks {
    static final float PALLET = 1.0F, TOOTH = 0.5F, STEP = 0.83F;
    static final int MINOR = 70, LOCK_EVERY = 400, LOCK_TICKS = 80, LOCK_TICKS_SOLO = 100;
    /** Locks by phase (§ Phase 2, § Phase 3): every 360 for 100 ticks, then every 280 for 60. */
    static final int LOCK_EVERY_2 = 360, LOCK_TICKS_2 = 100, LOCK_EVERY_3 = 280, LOCK_TICKS_3 = 60;
    static final double STRIP_HALF = 1.5, STRIP_FROM = 1.0, STRIP_LONG = 8.0, STEP_LONG = 10.0, STEP_HALF = 1.5,
            STEP_KNOCK = 4.0, FAN_HALF = 30.0;
    static final int FAN_TEETH = 5;

    private final EscapementEntity clock;
    private int minor = 60, lockIn = 300, which;
    private final List<Lunge> lunges = new ArrayList<>();

    /** A Winding Step under way: where it runs, how far along, who it has struck. */
    private static final class Lunge {
        final Vec3 from, along;
        int tick;
        final Set<UUID> hit = new HashSet<>();

        Lunge(Vec3 from, Vec3 along) {
            this.from = from;
            this.along = along;
        }
    }

    EscapementAttacks(EscapementEntity clock) {
        this.clock = clock;
    }

    private long now() {
        return clock.level().getGameTime();
    }

    /** Server: the next lock, or the next blow, when it is free. */
    void tick(ServerLevel level) {
        if (clock.busy() || !lunges.isEmpty()) return;
        LivingEntity target = clock.getTarget();
        if (target == null || !target.isAlive()) return;
        if (clock.split().shelters(target)) return; // the Split Second: no blow at a mark in the stopped half
        // Its own locks do not come while the second is split (Dissonant): one half of the dial is always stopped.
        if (!clock.split().active() && --lockIn <= 0 && windLock(level)) {
            lockIn = switch (clock.phase()) { case 1 -> LOCK_EVERY; case 2 -> LOCK_EVERY_2; default -> LOCK_EVERY_3; };
            return;
        }
        if (--minor > 0) return;
        // On a knee (a shin lost), every other turn it brings both anchors down before it if the target is in reach.
        if (which % 2 == 0 && !clock.mounted() && Kneel.kneeling(clock) && KNEEL_STRIKE.reaches(clock, target) && kneelStrike(target)) {
            which++;
            minor = Kneel.TELL + MINOR / 2;
            return;
        }
        // Mounted on the arbor (phase three) it neither fans nor steps: the anchor strikes out from the hub.
        boolean fired = clock.mounted() ? pallet(level, target) : switch (which++ % 3) {
            case 0 -> pallet(level, target);
            case 1 -> clock.teeth() >= FAN_TEETH ? fan(level, target) : pallet(level, target);
            default -> step(level, target);
        };
        minor = fired ? MINOR : 10;
    }

    /** Server, every tick: the lunges under way. */
    void tickHazards(ServerLevel level) {
        lunges.removeIf(l -> !tickLunge(level, l));
    }

    /** Mid-lunge: the step carries it. */
    boolean lunging() {
        return !lunges.isEmpty();
    }

    void cancel() {
        lunges.clear();
        minor = Math.max(minor, 40);
    }

    void clear(ServerLevel level) {
        lunges.clear();
    }

    // ---- from its knees ----

    /** Down on a knee: both anchors over the hood and down into the floor 4 blocks before it, 2.5 across. */
    static final Kneel.Strike KNEEL_STRIKE = new Kneel.Strike(4.0, 2.5, 1.0F);

    /** Both anchors up and brought down into the ring marked before it, {@link Kneel#TELL} ticks later. */
    private boolean kneelStrike(LivingEntity target) {
        if (!clock.director().admit(target.getUUID(), now(), Kneel.TELL)) return false;
        Kneel.face(clock, target);
        Vec3 at = KNEEL_STRIKE.at(clock);
        clock.act(Act.KNEEL_STRIKE);
        clock.windUp(Kneel.TELL, new GroundMark(at, KNEEL_STRIKE.radius(), EscapementRig.BRASS),
                () -> Kneel.lands(clock, KNEEL_STRIKE, at, EscapementRig.fx(EscapementRig.P_DUST)));
        return true;
    }

    // ---- the Pallet Strike ----

    private boolean pallet(ServerLevel level, LivingEntity target) {
        if (!clock.limbs().can(clock.parts(), EscapementRig.PALLET_STRIKE)) return false; // its right anchor is gone
        if (!clock.director().admit(target.getUUID(), now(), EscapementRig.PALLET_TELL)) return false;
        clock.face(target.position());
        Vec3 fwd = Vec3.directionFromRotation(0.0F, clock.getYRot()).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 from = clock.position().add(fwd.scale(clock.getBbWidth() / 2.0 + STRIP_FROM));
        Vec3 to = from.add(fwd.scale(STRIP_LONG));
        clock.act(Act.PALLET_STRIKE);
        EscapementRig.sound(level, clock.position(), EscapementRig.S_PALLET_RAISE, 2.5F, 1.0F);
        clock.windUp(EscapementRig.PALLET_TELL + EscapementRig.PALLET_SLAM,
                new GroundLane(from, to, STRIP_HALF, EscapementRig.BRASS), () -> {
                    EscapementRig.sound(level, from, EscapementRig.S_PALLET_SLAM, 4.0F, 1.0F);
                    BossImpact.shake(level, from, 20.0, 0.6F, 12);
                    for (Player p : clock.players(STRIP_LONG + 4.0)) {
                        if (inStrip(p.position(), from, fwd, STRIP_LONG, STRIP_HALF)) clock.strike(p, Blow.PALLET, PALLET, 0.0);
                    }
                    Vec3 mid = from.add(fwd.scale(STRIP_LONG / 2.0));
                    level.sendParticles(EscapementRig.fx(EscapementRig.P_DUST), mid.x, mid.y + 0.2, mid.z, 40,
                            STRIP_LONG / 3.0, 0.1, 0.6, 0.1);
                    clock.windUp(EscapementRig.PALLET_STUCK, null, () -> {}); // the anchor stuck in the floor
                });
        return true;
    }

    /** Whether {@code at} stands in the strip from {@code from} along {@code fwd}. */
    static boolean inStrip(Vec3 at, Vec3 from, Vec3 fwd, double length, double half) {
        Vec3 off = at.subtract(from);
        double d = off.x * fwd.x + off.z * fwd.z, side = Math.abs(off.x * fwd.z - off.z * fwd.x);
        return d >= -0.5 && d <= length + 0.5 && side <= half + 0.3 && Math.abs(off.y) < 3.0;
    }

    // ---- the Tooth Fan ----

    private boolean fan(ServerLevel level, LivingEntity target) {
        if (!clock.limbs().can(clock.parts(), EscapementRig.TOOTH_FAN)) return false; // the left that sweeps it is gone
        if (!clock.director().admit(target.getUUID(), now(), EscapementRig.FAN_TELL)) return false;
        clock.face(target.position());
        Vec3[] aim = {target.getEyePosition()};
        clock.act(Act.TOOTH_FAN);
        EscapementRig.sound(level, clock.position(), EscapementRig.S_TOOTH_WHIR, 2.5F, 1.0F);
        GroundTell track = (lvl, progress) -> {
            if (progress < 0.8) aim[0] = target.getEyePosition(); // the last six ticks are locked
        };
        clock.windUp(EscapementRig.FAN_TELL, track, () -> {
            clock.throwTeeth(FAN_TEETH);
            Vec3 from = clock.position().add(0.0, clock.getBbHeight() * 0.62, 0.0)
                    .add(Vec3.directionFromRotation(0.0F, clock.getYRot()).scale(1.6));
            Vec3 dir = aim[0].subtract(from);
            UUID volley = UUID.randomUUID();
            for (int i = 0; i < FAN_TEETH; i++) {
                double turn = -FAN_HALF + 2.0 * FAN_HALF * i / (FAN_TEETH - 1);
                EscapementTooth.roll(level, clock, from, dir.yRot((float) Math.toRadians(turn)), volley, TOOTH);
            }
        });
        return true;
    }

    // ---- the Winding Step ----

    private boolean step(ServerLevel level, LivingEntity target) {
        if (!clock.limbs().can(clock.parts(), EscapementRig.WINDING_STEP)) return false; // no lunge off a knee
        int whole = EscapementRig.STEP_TELL + EscapementRig.STEP_RUN;
        if (!clock.director().admit(target.getUUID(), now(), whole)) return false;
        clock.face(target.position());
        Vec3 fwd = Vec3.directionFromRotation(0.0F, clock.getYRot()).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 from = clock.position(), to = from.add(fwd.scale(STEP_LONG));
        clock.act(Act.WINDING_STEP);
        EscapementRig.sound(level, from, EscapementRig.S_WINDING, 2.5F, 1.0F);
        clock.windUp(EscapementRig.STEP_TELL, new GroundLane(from, to, STEP_HALF, EscapementRig.BRASS),
                () -> lunges.add(new Lunge(from, fwd)));
        return true;
    }

    /** One tick of a lunge: a block along its line, striking whoever it meets once. False when done. */
    private boolean tickLunge(ServerLevel level, Lunge l) {
        l.tick++;
        Vec3 at = l.from.add(l.along.scale(Math.min(STEP_LONG, l.tick * STEP_LONG / EscapementRig.STEP_RUN)));
        double y = GroundTell.surface(level, at.x, at.y, at.z);
        clock.setPos(at.x, y, at.z);
        clock.setDeltaMovement(Vec3.ZERO);
        clock.hasImpulse = true;
        for (Player p : clock.players(2.0)) {
            if (l.hit.add(p.getUUID())) {
                if (clock.strike(p, Blow.STEP, STEP, STEP_KNOCK)) clock.director().grace(p.getUUID(), now());
            }
        }
        if (l.tick < EscapementRig.STEP_RUN) return true;
        clock.windUp(10, null, () -> {}); // it ends facing away, 10 ticks
        return false;
    }

    // ---- the Lock ----

    private boolean windLock(ServerLevel level) {
        if (!clock.director().admit(null, now(), EscapementRig.LOCK_TELL)) return false;
        clock.act(Act.LOCK_WINDUP);
        int phase = clock.phase();
        int length = phase == 2 ? LOCK_TICKS_2 : phase >= 3 ? LOCK_TICKS_3
                : clock.players(EscapementEntity.LEASH).size() <= 1 ? LOCK_TICKS_SOLO : LOCK_TICKS;
        GroundTell quicken = (lvl, progress) -> {
            if (clock.tickCount % 5 == 0) EscapementRig.sound(lvl, clock.position(), EscapementRig.S_TICK, 2.0F, 1.0F + (float) progress);
        };
        clock.windUp(EscapementRig.LOCK_TELL, quicken, () -> {
            clock.act(Act.LOCK_CLUNK);
            EscapementRig.sound(level, clock.position(), EscapementRig.S_LOCK, 4.0F, 1.0F);
            Vec3 hood = clock.position().add(0.0, clock.getBbHeight() * 0.85, 0.0);
            level.sendParticles(EscapementRig.fx(EscapementRig.P_RING), hood.x, hood.y, hood.z, 1, 0.0, 0.0, 0.0, 0.0);
            clock.lock(length, phase >= 2, phase >= 2 ? Math.min(phase, 3) : 0);
        });
        return true;
    }
}
