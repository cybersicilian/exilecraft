package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Hold;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Kaplan's off hand, his second actor (docs/bosses/23-kaplan.md § Attacks; #1942, not compiled). It joins the fight in
 * phase two and keeps one tell of its own at a time (the director's actor {@link KaplanActors#HAND}), always a black
 * shadow on the deck, so it reads apart from the Axe's ember lanes. Its tells run on {@link KaplanTells}: he strides
 * and turns while the hand works.
 * <ul>
 *   <li><b>Grab</b>: a shadow of radius {@link #GRAB_RADIUS} settles on one player within {@link #GRAB_REACH} and
 *   darkens for {@link #GRAB_TELL}. Still in it, they are seized, lifted to his mask and held {@link #GRAB_HOLD}
 *   ticks ({@link Hold}), then thrown onto a clear cell of the deck for 30% and grace. Held, they can strike the
 *   mask. {@link #GRAB_FREE} of his health to the hand frees them: they drop to the deck for 5%. Alone, the held
 *   player's own blows count.</li>
 *   <li><b>Palm</b>: the hand rises flat and its 7 by 7 shadow lies on the deck for {@link #PALM_TELL} ticks; 40%,
 *   and keys under it take a quarter (bait it onto a key you want gone).</li>
 *   <li><b>Rake</b> (phase two): fingers splayed {@link #RAKE_OUT} out, four lines one wide and three apart drawn
 *   toward him for {@link #RAKE_TELL}; 20% and dragged eight blocks his way. Stand between the fingers.</li>
 *   <li><b>Cage Throw</b> (phase three, while cages hang): he snaps the nearest fire cage off its chain; a circle of
 *   radius {@link #CAGE_RADIUS} under the farthest player for {@link #CAGE_TELL}; 35%, the coals burn 100 ticks, keys
 *   within 3 take 30%.</li>
 *   <li><b>Swat</b> (phase three): anyone more than {@link #SWAT_OVER} above the deck within {@link #SWAT_REACH} of
 *   him; the hand drawn back for {@link #SWAT_TELL}; 30% and knocked down to the deck.</li>
 *   <li><b>Ember Fan</b> (phase four): the hand plunges into the fire on his back for {@link #FAN_TELL}; a 60° cone
 *   {@link #FAN_LONG} long ahead; 30% and Burning.</li>
 * </ul>
 */
final class KaplanHand {
    static final int REST = 110, PALM_TELL = 25, RAKE_TELL = 25, SWAT_TELL = 20, FAN_TELL = 25;
    static final double PALM_HALF = 3.5, RAKE_OUT = 24.0, RAKE_APART = 3.0, RAKE_HALF = 0.5, RAKE_PULL = 8.0,
            SWAT_OVER = 8.0, SWAT_REACH = 24.0, FAN_LONG = 20.0, FAN_HALF_DEG = 30.0;
    static final float PALM = 0.40F, PALM_KEY = 0.25F, RAKE = 0.20F, SWAT = 0.30F, FAN = 0.30F;
    static final int FROM_PHASE = 2;
    static final int GRAB_TELL = 30, GRAB_HOLD = 60, CAGE_TELL = 30, CAGE_BURN = 100;
    static final double GRAB_RADIUS = 3.0, GRAB_REACH = 24.0, CAGE_RADIUS = 5.0, CAGE_KEYS = 3.0;
    static final float GRAB = 0.30F, GRAB_FREE = 0.03F, GRAB_DROP = 0.05F, CAGE = 0.35F, CAGE_KEY = 0.30F;
    /** The zone on his left hand that a held player's friends break to free them ({@link KaplanParts}). */
    static final String HOLD_ZONE = "hold";
    /** The Hand's colour: a black shadow. */
    static final DustParticleOptions SHADOW = new DustParticleOptions(new Vector3f(0.05F, 0.04F, 0.04F), 2.0F);

    private final KaplanEntity him;
    private int rest = REST;
    private boolean reaching;
    private int turn;
    private final Hold hold = new Hold(GRAB_HOLD, GRAB_FREE);

    KaplanHand(KaplanEntity him) {
        this.him = him;
    }

    boolean busy() {
        return reaching;
    }

    Hold hold() {
        return hold;
    }

    /** His feet are taken from under him, or the fight resets: the tell is lost and whoever he held is set down. */
    void reset() {
        if (hold.holding() && him.level() instanceof ServerLevel level) letGo(level, 0.0F);
        reaching = false;
        rest = REST;
        him.director().release(KaplanActors.HAND, him.level().getGameTime());
    }

    void tick(ServerLevel level, @Nullable Player target) {
        if (hold.holding()) {
            holding(level);
            return;
        }
        if (him.phase() < FROM_PHASE || reaching || --rest > 0 || !him.canAct()) return;
        Player flier = him.phase() >= 3 ? flier(level) : null;
        Player mark = flier != null ? flier : target;
        if (mark == null) return;
        // The Grab, the Palm and the Fan are for whoever is close; the cage goes to the farthest.
        Move move = flier != null ? Move.SWAT : next();
        if (move == Move.CAGE) mark = him.actors().farthest(level, 1).stream().findFirst().orElse(mark);
        Vec3 feet = him.feetAt();
        if (move == Move.GRAB && Math.hypot(mark.getX() - feet.x, mark.getZ() - feet.z) > GRAB_REACH) move = Move.PALM;
        int tell = switch (move) {
            case SWAT -> SWAT_TELL;
            case GRAB -> GRAB_TELL;
            case CAGE -> CAGE_TELL;
            case RAKE -> RAKE_TELL;
            case FAN -> FAN_TELL;
            case PALM -> PALM_TELL;
        };
        if (!him.actors().admit(KaplanActors.HAND, mark, tell)) {
            rest = 10;
            return;
        }
        reaching = true;
        turn++;
        switch (move) {
            case SWAT -> swat(level, mark);
            case GRAB -> grab(level, mark);
            case CAGE -> cageThrow(level, mark);
            case RAKE -> rake(level, mark);
            case FAN -> emberFan(level, mark);
            case PALM -> palm(level, mark);
        }
    }

    private enum Move { PALM, RAKE, GRAB, CAGE, SWAT, FAN }

    /** The Hand's rotation by phase; a Cage Throw with no cage left falls through to the Palm. */
    private Move next() {
        Move[] moves = him.lastStand() ? new Move[] {Move.PALM, Move.FAN, Move.GRAB}
                : switch (Math.min(4, him.phase())) {
                    case 2 -> new Move[] {Move.PALM, Move.RAKE, Move.GRAB};
                    case 3 -> new Move[] {Move.PALM, Move.CAGE, Move.GRAB};
                    default -> new Move[] {Move.PALM, Move.FAN, Move.CAGE, Move.GRAB};
                };
        Move move = moves[Math.floorMod(turn, moves.length)];
        return move == Move.CAGE && him.actors().cages.left() == 0 ? Move.PALM : move;
    }

    private float damage(float share) {
        return KaplanActors.share(share);
    }

    // ---- Grab ----

    private void grab(ServerLevel level, Player target) {
        Vec3 at = target.position();
        KaplanBody.cue(him, KaplanBody.Cue.GRAB_REACH);
        BossSound.play(level, at.add(0, 10, 0), "entity.kaplan.fingers", 4.0F, 0.5F);
        him.actors().tells.add(GRAB_TELL, KaplanTells.disc(at, GRAB_RADIUS, SHADOW), () -> {
            boolean caught = him.canAct() && target.isAlive() && Math.abs(target.getY() - at.y) <= 3.0
                    && Math.hypot(target.getX() - at.x, target.getZ() - at.z) <= GRAB_RADIUS && hold.seize(target);
            if (!caught) {
                done();
                return;
            }
            him.parts().mend(HOLD_ZONE); // his closed hand is a part now: break it to free them
            KaplanBody.cue(him, KaplanBody.Cue.GRAB_HOLD);
            BossSound.play(level, at, "entity.kaplan.grip", 4.0F, 0.6F);
        });
    }

    /** Where he holds them: before his mask, in reach of it. */
    Vec3 holdPoint() {
        Vec3 mask = him.parts().restAt("mask");
        Vec3 ahead = Vec3.directionFromRotation(0.0F, him.getYRot());
        if (mask == null) mask = him.position().add(0.0, KaplanEntity.HEIGHT * 0.78, 0.0).add(ahead.scale(4.0));
        return mask.add(ahead.scale(3.0)).add(0.0, -1.0, 0.0);
    }

    private void holding(ServerLevel level) {
        Hold.End end = him.canAct() ? hold.tick(level, holdPoint()) : Hold.End.CAP;
        if (end == Hold.End.NONE) return;
        if (end == Hold.End.LOST) {
            him.parts().shatter(HOLD_ZONE, true);
            done();
            return;
        }
        KaplanBody.cue(him, KaplanBody.Cue.GRAB_THROW);
        letGo(level, GRAB); // the cap ran out: thrown onto a clear cell of the deck
    }

    /** A blow landed on him: alone, a held player frees themself by striking (there is nobody else to break the hand). */
    void struck(ServerLevel level, DamageSource source, float amount) {
        if (!hold.holding() || !(source.getEntity() instanceof Player by) || !hold.holds(by)) return;
        if (him.actors().players(level).size() <= 1 && hold.struck(amount, him.getMaxHealth())) freed(level);
    }

    /** The hand was broken open ({@link KaplanParts#broken}), or a lone held player struck their way out. */
    void freed(ServerLevel level) {
        if (hold.holding()) letGo(level, GRAB_DROP);
    }

    /** Lets the held player go onto a clear cell of the deck, for {@code share} of an on-band player's health, then grace. */
    private void letGo(ServerLevel level, float share) {
        Player p = hold.release(level, him.director());
        him.parts().shatter(HOLD_ZONE, true);
        done();
        if (p == null) return;
        Vec3 to = him.actors().clearCell(level, p.position());
        p.teleportTo(to.x, to.y + 0.1, to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0.0F;
        if (share > 0.0F) p.hurt(BossDamage.blow(him, "kaplan_grab"), damage(share));
        him.director().grace(p.getUUID(), level.getGameTime());
        BossSound.play(level, to, "entity.kaplan.stride", 2.0F, 1.2F);
    }

    // ---- Cage Throw ----

    private void cageThrow(ServerLevel level, Player target) {
        KaplanCages cages = him.actors().cages;
        int cage = cages.nearest(him.position().add(0.0, KaplanArena.CAGE_Y, 0.0));
        if (cage < 0) {
            done();
            return;
        }
        Vec3 from = cages.snap(level, cage);
        Vec3 at = new Vec3(target.getX(), him.arena().walkY(), target.getZ());
        KaplanBody.cue(him, KaplanBody.Cue.CAGE_WRENCH);
        BossSound.play(level, from, "entity.kaplan.cage_chain", 6.0F, 0.7F);
        level.sendParticles(KaplanEntity.FX.get("iron_chip"), from.x, from.y + 2.0, from.z, 30, 0.4, 1.0, 0.4, 0.2);
        GroundTell mark = new GroundMark(at, CAGE_RADIUS, KaplanEntity.FX.get("ash"));
        him.actors().tells.add(CAGE_TELL / 2, mark, () -> {
            if (him.canAct()) KaplanBody.cue(him, KaplanBody.Cue.CAGE_THROW);
            him.actors().tells.add(CAGE_TELL - CAGE_TELL / 2, mark, () -> {
                done(); // the cage is off its chain and in the air: it lands whatever has become of him
                for (Player p : players(level)) {
                    if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) <= CAGE_RADIUS && Math.abs(p.getY() - at.y) <= 4.0) {
                        p.hurt(BossDamage.blow(him, "kaplan_cage"), damage(CAGE));
                    }
                }
                for (SpanKey k : him.actors().keys(level)) {
                    if (k.position().distanceTo(at) <= CAGE_KEYS) k.strike(CAGE_KEY);
                }
                him.actors().embers.coals(level, at, CAGE_RADIUS, CAGE_BURN);
                level.sendParticles(KaplanEntity.FX.get("cinder"), at.x, at.y + 0.5, at.z, 80, CAGE_RADIUS * 0.5, 0.6, CAGE_RADIUS * 0.5, 0.2);
                BossSound.play(level, at, "entity.kaplan.slab_fall", 4.0F, 0.8F);
            });
        });
    }

    private void done() {
        reaching = false;
        rest = REST - 10 * Math.min(4, him.phase());
    }

    // ---- Palm ----

    private void palm(ServerLevel level, Player target) {
        Vec3 at = new Vec3(target.getX(), him.arena().walkY(), target.getZ());
        double half = players(level).size() >= 8 ? PALM_HALF + 0.5 : PALM_HALF; // for eight, its shadow is 8 by 8
        KaplanBody.cue(him, KaplanBody.Cue.PALM);
        BossSound.play(level, at.add(0, 12, 0), "entity.kaplan.fingers", 4.0F, 0.6F);
        GroundTell shadow = (lvl, progress) -> {
            if (him.tickCount % 2 != 0) return;
            for (double dx = -half; dx <= half; dx += 1.0) {
                for (double dz = -half; dz <= half; dz += 1.0) {
                    boolean edge = Math.abs(dx) == half || Math.abs(dz) == half;
                    if (!edge && him.getRandom().nextFloat() > 0.15F + progress * 0.5F) continue; // it darkens as it comes
                    lvl.sendParticles(SHADOW, at.x + dx, at.y + 0.15, at.z + dz, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        };
        him.actors().tells.add(PALM_TELL, shadow, () -> {
            done();
            if (!him.canAct()) return;
            for (Player p : players(level)) {
                if (Math.abs(p.getX() - at.x) <= half && Math.abs(p.getZ() - at.z) <= half
                        && p.getY() >= at.y - 1.0 && p.getY() <= at.y + 5.0) {
                    p.hurt(BossDamage.blow(him, "kaplan_palm"), damage(PALM));
                }
            }
            for (SpanKey k : him.actors().keys(level)) {
                if (Math.abs(k.getX() - at.x) <= half && Math.abs(k.getZ() - at.z) <= half) k.strike(PALM_KEY);
            }
            level.sendParticles(KaplanEntity.FX.get("sawdust"), at.x, at.y + 0.3, at.z, 40, half * 0.6, 0.2, half * 0.6, 0.1);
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
        him.actors().tells.add(RAKE_TELL, lines, () -> {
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
        him.actors().tells.add(SWAT_TELL, shadow, () -> {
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
        him.actors().tells.add(FAN_TELL, cone, () -> {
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
        return him.actors().players(level);
    }
}
