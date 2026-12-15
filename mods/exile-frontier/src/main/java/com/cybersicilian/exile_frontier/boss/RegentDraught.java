package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.Draught;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Slag Regent's draught in the world (#1130): it counts the {@link RegentFlues} that draw each tick, feeds the
 * count to the {@link Draught} rule and acts on what comes back. Gutter: it slumps, smoking, and takes double. Stoke:
 * a line of flame shows which choked flue it means, then the Regent sets off to wrench it open ({@link RegentStoke},
 * which takes the flue with {@link #takeStoke}). Backdraft: it draws breath from every stack (a ring of flame marks its
 * reach), then blasts round itself and bangs every flue open.
 */
final class RegentDraught {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    private static final double BACKDRAFT_RADIUS = 8.0;
    private static final double STACK_BURST_RADIUS = 3.0;

    private final Draught draught = new Draught();
    private final RegentFlues flues = new RegentFlues();
    private BlockPos stokeTarget;
    /** The flue the stoke just called, until the Regent takes it. */
    private BlockPos stokeCalled;
    private int openMask = RegentFlues.ALL_OPEN;

    Draught rule() {
        return draught;
    }

    RegentFlues flues() {
        return flues;
    }

    double damageTaken() {
        return draught.damageTaken();
    }

    boolean stands() {
        return draught.stands();
    }

    /** Which flues drew at the last tick (bit per vent), for the crown the Regent wears. */
    int openMask() {
        return openMask;
    }

    /** One tick of the draught; returns what happened, so the Regent can show it. */
    Draught.Event tick(SlagRegentEntity regent, ServerLevel level) {
        long now = level.getGameTime();
        openMask = flues.openMask(level);
        Draught.Event event = draught.tick(flues.vents().isEmpty() ? 0 : Integer.bitCount(openMask), flues.vents().size());
        if (now % 5 == 0) {
            flues.show(level, now);
        }
        switch (event) {
            case GUTTER -> {
                regent.playSound(SoundEvents.FIRE_EXTINGUISH, 4.0F, 0.4F);
                regent.playSound(SoundEvents.BLAZE_HURT, 3.0F, 0.4F);
            }
            case BACKDRAFT_TELL -> regent.playSound(SoundEvents.BLAZE_AMBIENT, 4.0F, 0.3F);
            case BACKDRAFT -> backdraft(regent, level);
            case STOKE_TELL -> {
                stokeTarget = flues.firstChoked(level);
                regent.playSound(SoundEvents.BLAZE_AMBIENT, 4.0F, 0.6F); // the bellow
            }
            case STOKE -> {
                BlockPos vent = stokeTarget != null && !RegentFlues.draws(level, stokeTarget) ? stokeTarget
                        : flues.firstChoked(level);
                stokeCalled = vent; // the Regent walks there and wrenches it open (RegentStoke)
                stokeTarget = null;
            }
            default -> {
            }
        }
        showState(regent, level, now);
        return event;
    }

    private void showState(SlagRegentEntity regent, ServerLevel level, long now) {
        if (now % 4 != 0) {
            return;
        }
        if (draught.state() == Draught.State.GUTTERING) {
            level.sendParticles(FX.get("soot"), regent.getX(), regent.getY() + 2.0, regent.getZ(), 4, 0.6, 0.6, 0.6, 0.01);
        } else if (draught.state() == Draught.State.BACKDRAFT) {
            // The draw: flame streams in from every stack, and a ring shows how far the blast will reach.
            for (BlockPos vent : flues.vents()) {
                Vec3 in = regent.position().subtract(Vec3.atCenterOf(vent)).scale(0.08);
                level.sendParticles(FX.get("slagfire"), vent.getX() + 0.5, vent.getY() + 0.5, vent.getZ() + 0.5, 0, in.x, in.y, in.z, 1.0);
            }
            for (int i = 0; i < 32; i++) {
                double a = i * Math.PI / 16.0;
                level.sendParticles(FX.get("slagfire"), regent.getX() + Math.cos(a) * BACKDRAFT_RADIUS, regent.getY() + 0.1,
                        regent.getZ() + Math.sin(a) * BACKDRAFT_RADIUS, 1, 0, 0, 0, 0);
            }
        } else if (stokeTarget != null) {
            // The stoke's tell: a line of flame from the Regent to the flue it means to open.
            Vec3 from = regent.position().add(0, 2.0, 0);
            Vec3 to = Vec3.atCenterOf(stokeTarget);
            for (int i = 0; i <= 10; i++) {
                Vec3 p = from.add(to.subtract(from).scale(i / 10.0));
                level.sendParticles(FX.get("slagfire"), p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
            }
        }
    }

    /** The backdraft: a blast round the Regent, a burst at the foot of every stack, and every flue banged open. */
    private void backdraft(SlagRegentEntity regent, ServerLevel level) {
        regent.playSound(SoundEvents.GENERIC_EXPLODE.value(), 4.0F, 0.5F);
        level.sendParticles(FX.get("blast"), regent.getX(), regent.getY() + 1, regent.getZ(), 8, 3, 0.5, 3, 0.0);
        burst(regent, level, regent.position(), BACKDRAFT_RADIUS, 18.0F);
        for (BlockPos vent : flues.vents()) {
            RegentFlues.blowOpen(level, vent);
            burst(regent, level, Vec3.atBottomCenterOf(vent.below(RegentFlues.HEIGHT)), STACK_BURST_RADIUS, 8.0F);
        }
    }

    private static void burst(SlagRegentEntity regent, ServerLevel level, Vec3 at, double radius, float damage) {
        AABB box = new AABB(at, at).inflate(radius, 3.0, radius);
        for (Player p : level.getEntitiesOfClass(Player.class, box,
                pl -> !pl.isCreative() && !pl.isSpectator() && pl.position().distanceToSqr(at) <= radius * radius)) {
            p.hurt(BossDamage.blow(regent, "slag_regent_flue"), damage);
            p.igniteForSeconds(3.0F);
            Vec3 away = p.position().subtract(at);
            Vec3 push = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : new Vec3(away.x, 0, away.z).normalize().scale(0.9);
            p.setDeltaMovement(p.getDeltaMovement().add(push.x, 0.4, push.z));
            p.hurtMarked = true;
        }
    }

    /** The choked flue the stoke that just fired means to open, once; null if none is choked any more. */
    BlockPos takeStoke() {
        BlockPos vent = stokeCalled;
        stokeCalled = null;
        return vent;
    }

    /** Walking home, it throws every damper open again. */
    void openAll(ServerLevel level) {
        for (BlockPos vent : flues.vents()) {
            if (!RegentFlues.draws(level, vent)) {
                RegentFlues.blowOpen(level, vent);
            }
        }
    }

    void save(CompoundTag tag) {
        flues.save(tag);
    }

    void load(CompoundTag tag) {
        flues.load(tag);
    }
}
