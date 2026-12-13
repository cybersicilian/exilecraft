package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Kaplan's off hand, his second actor (docs/bosses/23-kaplan.md § Attacks; #1942 slice 2, not compiled). It joins
 * the fight in phase two and keeps one tell of its own at a time, always a black shadow on the deck, so it reads
 * apart from the Axe's ember lanes:
 * <ul>
 *   <li><b>Palm</b>: the hand rises flat and its 7 by 7 shadow lies on the deck for {@link #PALM_TELL} ticks; 40%,
 *   and keys under it take a quarter (bait it onto a key you want gone).</li>
 *   <li><b>Rake</b>: fingers splayed {@link #RAKE_OUT} out, four lines one wide and three apart drawn toward him for
 *   {@link #RAKE_TELL}; 20% and dragged eight blocks his way. Stand between the fingers.</li>
 *   <li><b>Swat</b> (phase three): anyone more than {@link #SWAT_OVER} above the deck within {@link #SWAT_REACH} of
 *   him; the hand drawn back for {@link #SWAT_TELL}; 30% and knocked down to the deck.</li>
 *   <li><b>Ember Fan</b> (phase four): the hand plunges into the fire on his back for {@link #FAN_TELL}; a 60° cone
 *   {@link #FAN_LONG} long ahead; 30% and Burning.</li>
 * </ul>
 * The Grab (it needs the shared Hold) and the Cage Throw (the six fire cages) are not built yet.
 */
final class KaplanHand {
    static final int REST = 110, PALM_TELL = 25, RAKE_TELL = 25, SWAT_TELL = 20, FAN_TELL = 25;
    static final double PALM_HALF = 3.5, RAKE_OUT = 24.0, RAKE_APART = 3.0, RAKE_HALF = 0.5, RAKE_PULL = 8.0,
            SWAT_OVER = 8.0, SWAT_REACH = 24.0, FAN_LONG = 20.0, FAN_HALF_DEG = 30.0;
    static final float PALM = 0.40F, PALM_KEY = 0.25F, RAKE = 0.20F, SWAT = 0.30F, FAN = 0.30F;
    static final int FROM_PHASE = 2;
    /** The Hand's colour: a black shadow. */
    static final DustParticleOptions SHADOW = new DustParticleOptions(new Vector3f(0.05F, 0.04F, 0.04F), 2.0F);

    private final KaplanEntity him;
    private int rest = REST;
    private boolean reaching;
    private int turn;

    KaplanHand(KaplanEntity him) {
        this.him = him;
    }

    boolean busy() {
        return reaching;
    }

    void reset() {
        reaching = false;
        rest = REST;
    }

    void tick(ServerLevel level, @Nullable Player target) {
        if (him.phase() < FROM_PHASE || reaching || --rest > 0 || !him.canAct()) return;
        Player flier = him.phase() >= 3 ? flier(level) : null;
        Player mark = flier != null ? flier : target;
        if (mark == null) return;
        int tell = flier != null ? SWAT_TELL : PALM_TELL;
        if (!him.director().admit(mark.getUUID(), level.getGameTime(), tell)) {
            rest = 10;
            return;
        }
        reaching = true;
        if (flier != null) {
            swat(level, flier);
            return;
        }
        int moves = him.phase() >= 4 ? 3 : 2;
        switch (turn++ % moves) {
            case 0 -> palm(level, mark);
            case 1 -> rake(level, mark);
            default -> emberFan(level, mark);
        }
    }

    private float damage(float share) {
        return (float) (KaplanEntity.BAND * share);
    }

    private void done() {
        reaching = false;
        rest = REST - 10 * Math.min(4, him.phase());
    }

    // ---- Palm ----

    private void palm(ServerLevel level, Player target) {
        Vec3 at = new Vec3(target.getX(), him.arena().walkY(), target.getZ());
        KaplanBody.cue(him, KaplanBody.Cue.PALM);
        BossSound.play(level, at.add(0, 12, 0), "entity.kaplan.fingers", 4.0F, 0.6F);
        GroundTell shadow = (lvl, progress) -> {
            if (him.tickCount % 2 != 0) return;
            for (double dx = -PALM_HALF; dx <= PALM_HALF; dx += 1.0) {
                for (double dz = -PALM_HALF; dz <= PALM_HALF; dz += 1.0) {
                    boolean edge = Math.abs(dx) == PALM_HALF || Math.abs(dz) == PALM_HALF;
                    if (!edge && him.getRandom().nextFloat() > 0.15F + progress * 0.5F) continue; // it darkens as it comes
                    lvl.sendParticles(SHADOW, at.x + dx, at.y + 0.15, at.z + dz, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        };
        him.windupFor(PALM_TELL, shadow, () -> {
            done();
            if (!him.canAct()) return;
            for (Player p : players(level)) {
                if (Math.abs(p.getX() - at.x) <= PALM_HALF && Math.abs(p.getZ() - at.z) <= PALM_HALF
                        && p.getY() >= at.y - 1.0 && p.getY() <= at.y + 5.0) {
                    p.hurt(BossDamage.blow(him, "kaplan_palm"), damage(PALM));
                }
            }
            for (SpanKey k : level.getEntitiesOfClass(SpanKey.class, him.arena().overSpan().inflate(2.0), k -> k.heldBy(him))) {
                if (Math.abs(k.getX() - at.x) <= PALM_HALF && Math.abs(k.getZ() - at.z) <= PALM_HALF) k.strike(PALM_KEY);
            }
            level.sendParticles(KaplanEntity.FX.get("sawdust"), at.x, at.y + 0.3, at.z, 40, PALM_HALF * 0.6, 0.2, PALM_HALF * 0.6, 0.1);
            BossSound.play(level, at, "entity.kaplan.stamp", 4.0F, 0.8F);
        });
    }

    // ---- Rake ----

    private void rake(ServerLevel level, Player target) {
        Vec3 feet = him.feetAt();
        Vec3 flat = new Vec3(target.getX() - feet.x, 0.0, target.getZ() - feet.z);
        Vec3 out = flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        Vec3 side = new Vec3(-out.z, 0.0, out.x);
        KaplanBody.cue(him, KaplanBody.Cue.RAKE);
        BossSound.play(level, feet.add(out.scale(RAKE_OUT / 2)), "entity.kaplan.fingers", 4.0F, 0.9F);
        GroundTell lines = (lvl, progress) -> {
            if (him.tickCount % 2 != 0) return;
            for (int finger = 0; finger < 4; finger++) {
                Vec3 off = side.scale((finger - 1.5) * RAKE_APART);
                for (double d = 4.0; d <= RAKE_OUT; d += 1.0) {
                    Vec3 p = feet.add(out.scale(d)).add(off);
                    lvl.sendParticles(SHADOW, p.x, p.y + 0.15, p.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        };
        him.windupFor(RAKE_TELL, lines, () -> {
            done();
            if (!him.canAct()) return;
            for (Player p : players(level)) {
                if (!raked(p.position(), feet, out, side)) continue;
                if (p.hurt(BossDamage.blow(him, "kaplan_rake"), damage(RAKE))) {
                    Vec3 pull = out.scale(-RAKE_PULL / 5.0); // about eight blocks along the deck
                    p.setDeltaMovement(pull.x, 0.3, pull.z);
                    p.hurtMarked = true;
                }
            }
            BossSound.play(level, feet.add(out.scale(RAKE_OUT / 2)), "entity.kaplan.grip", 4.0F, 0.8F);
        });
    }

    /** Whether {@code at} lies on one of the four finger lines from {@code feet} along {@code out}. */
    static boolean raked(Vec3 at, Vec3 feet, Vec3 out, Vec3 side) {
        double dx = at.x - feet.x, dz = at.z - feet.z;
        double along = dx * out.x + dz * out.z, across = dx * side.x + dz * side.z;
        if (along < 4.0 || along > RAKE_OUT || at.y < feet.y - 1.0 || at.y > feet.y + 3.0) return false;
        for (int finger = 0; finger < 4; finger++) {
            if (Math.abs(across - (finger - 1.5) * RAKE_APART) <= RAKE_HALF + 0.3) return true; // a player is 0.6 wide
        }
        return false;
    }

    // ---- Swat ----

    /** Anyone more than {@link #SWAT_OVER} above the deck within {@link #SWAT_REACH} of him. */
    private @Nullable Player flier(ServerLevel level) {
        Vec3 feet = him.feetAt();
        for (Player p : players(level)) {
            if (p.getY() > feet.y + SWAT_OVER && Math.hypot(p.getX() - feet.x, p.getZ() - feet.z) <= SWAT_REACH) return p;
        }
        return null;
    }

    private void swat(ServerLevel level, Player flier) {
        KaplanBody.cue(him, KaplanBody.Cue.SWAT);
        BossSound.play(level, flier.position(), "entity.kaplan.fingers", 4.0F, 1.2F);
        GroundTell shadow = (lvl, progress) -> { // the shadow rides on the flier: come down and it misses
            if (him.tickCount % 2 == 0) lvl.sendParticles(SHADOW, flier.getX(), flier.getY() + 1.0, flier.getZ(), 6, 1.2, 1.2, 1.2, 0.0);
        };
        him.windupFor(SWAT_TELL, shadow, () -> {
            done();
            if (!him.canAct() || !flier.isAlive() || flier.getY() <= him.feetAt().y + SWAT_OVER) return;
            if (flier.hurt(BossDamage.blow(him, "kaplan_swat"), damage(SWAT))) {
                flier.setDeltaMovement(0.0, -2.0, 0.0);
                flier.hurtMarked = true;
            }
        });
    }

    // ---- Ember Fan ----

    private void emberFan(ServerLevel level, Player target) {
        Vec3 feet = him.feetAt();
        Vec3 flat = new Vec3(target.getX() - feet.x, 0.0, target.getZ() - feet.z);
        Vec3 out = flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        KaplanBody.cue(him, KaplanBody.Cue.EMBER_FAN);
        BossSound.play(level, feet.add(0, KaplanEntity.HEIGHT * 0.7, 0), "entity.kaplan.vent", 4.0F, 0.7F);
        GroundTell cone = (lvl, progress) -> {
            if (him.tickCount % 2 != 0) return;
            for (int edge = -1; edge <= 1; edge += 2) {
                Vec3 dir = out.yRot((float) Math.toRadians(FAN_HALF_DEG * edge));
                for (double d = 6.0; d <= FAN_LONG; d += 1.0) {
                    Vec3 p = feet.add(dir.scale(d));
                    lvl.sendParticles(SHADOW, p.x, p.y + 0.15, p.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        };
        him.windupFor(FAN_TELL, cone, () -> {
            done();
            if (!him.canAct()) return;
            for (Player p : players(level)) {
                if (!fanned(p.position(), feet, out)) continue;
                if (p.hurt(BossDamage.blow(him, "kaplan_ember_fan"), damage(FAN))) p.setRemainingFireTicks(100);
            }
            for (double d = 6.0; d <= FAN_LONG; d += 2.0) {
                Vec3 p = feet.add(out.scale(d));
                level.sendParticles(KaplanEntity.FX.get("ember"), p.x, p.y + 0.5, p.z, 12, d * 0.25, 0.4, d * 0.25, 0.05);
            }
        });
    }

    /** In the cone ahead: under him (nearer than six) is safe, and so is anywhere outside its 60°. */
    static boolean fanned(Vec3 at, Vec3 feet, Vec3 out) {
        Vec3 to = new Vec3(at.x - feet.x, 0.0, at.z - feet.z);
        double d = to.length();
        if (d < 6.0 || d > FAN_LONG || at.y < feet.y - 1.0 || at.y > feet.y + 6.0) return false;
        return to.normalize().dot(out) >= Math.cos(Math.toRadians(FAN_HALF_DEG));
    }

    private java.util.List<Player> players(ServerLevel level) {
        return level.getEntitiesOfClass(Player.class, him.arena().floor(), p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }
}
