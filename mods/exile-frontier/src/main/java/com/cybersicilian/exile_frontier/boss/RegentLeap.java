package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Slag Regent's jump smash (Ian, 2026-12-03: "The Slag Regent should have a jump smash too"): its answer to anyone
 * keeping past the accordion fist's reach ({@link RegentPummel}). It turns on them, crouches with the maul hauled
 * overhead, leaps, and comes down with the maul driven into the floor where they stood when it crouched.
 *
 * <p>The ring is the tell: it is marked on the floor from the cue, round where the maul will land, filling out to its
 * edge as the blow nears ({@link #LANDS}, 1.8 s), so whoever walks out of it in that time is never hit, and the Regent's
 * body comes down inside it. It flies a scripted arc ({@link Leap}), so it lands where the ring said. It leaps only when
 * the arc and the landing are clear and inside its forge, a Regent that gutters in its crouch never leaves the floor, and
 * one that gutters in the air comes down without swinging. Once down it stays bent over the maul until the clip ends,
 * the window to hit it. With the maul broken it comes down from the forearm's stump, as the slam does: its body lands
 * nearer the ring, which is smaller ({@link SlagRegentEntity#STUMP_RING}), and the blow weaker (#2097).
 */
final class RegentLeap {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    static final String CLIP = "jump_smash";
    /**
     * Ticks from the cue (the clip's frames at 20 a second, boss_drafts/slag_regent_leap.py): its feet leave the floor,
     * the maul lands, the clip ends and it may move again.
     */
    static final int TAKEOFF = 20;
    static final int LANDS = 36;
    static final int LENGTH = 60;
    /** Ticks between leaps. */
    private static final int PERIOD = 200;
    /** It leaps at a target this far off, seen from above: past the fist's bonk, within the court. */
    static final double MIN_RANGE = 9.0;
    static final double MAX_RANGE = 18.0;
    /** Everyone this near where the maul comes down is hit. */
    static final double RADIUS = 3.5;
    /** How far the arc climbs over its higher end, blocks. */
    private static final double RISE = 3.5;
    /** How far ahead of its feet the maul lands, until its hitboxes are built. */
    private static final double REACH = 3.0;
    /** It never lands nearer its leash than this. */
    private static final double LEASH_MARGIN = 3.0;
    private static final double SHOVE = 1.2;
    private static final double LIFT = 0.5;

    private final SlagRegentEntity regent;
    private final BossArena arena;
    private int timer;
    private long startedAt = Long.MIN_VALUE / 2;
    /** Where the maul comes down, from the cue until it lands; null with no leap on, or once it has stayed down. */
    private @Nullable Vec3 strike;
    /**
     * The ring's radius for the leap on: {@link #RADIUS}, or, with the maul broken when it crouched, the stump's smaller
     * ring, as the slam's ({@link SlagRegentEntity#STUMP_RING}).
     */
    private double ring = RADIUS;
    /** The arc it is flying, and how far along it is. */
    private @Nullable Leap arc;
    private int flown;
    /** Why the last {@link #start} refused, for its GameTest's message; empty once one goes ahead. */
    private String refused = "";

    RegentLeap(SlagRegentEntity regent, BossArena arena) {
        this.regent = regent;
        this.arena = arena;
    }

    /** Whether a jump smash is playing (its other moves hold off, so no other clip cuts it short). */
    boolean busy(long now) {
        return now - startedAt < LENGTH;
    }

    /** Why the last {@link #start} refused (empty if it leapt), for its GameTest. */
    String refused() {
        return refused;
    }

    /** Whether it is in the air. */
    boolean flying() {
        return arc != null;
    }

    /** Server, each tick of the fight: once it is due, it leaps as soon as the target stands far enough off. */
    void tick(ServerLevel level, LivingEntity target) {
        if (busy(level.getGameTime()) || ++timer < PERIOD) return;
        timer = PERIOD;
        if (inRange(target) && start(level, target)) timer = 0;
    }

    /** Makes the next leap due now, for its GameTest: the Regent's own tick leaps once the target is far enough off. */
    void due() {
        timer = PERIOD;
    }

    private boolean inRange(LivingEntity target) {
        double d = Math.hypot(target.getX() - regent.getX(), target.getZ() - regent.getZ());
        return d >= MIN_RANGE && d <= MAX_RANGE && target.onGround() && Math.abs(target.getY() - regent.getY()) < 3.0
                && regent.hasLineOfSight(target);
    }

    /**
     * Turns on {@code target} and crouches to leap at where it stands, unless the Regent is busy, guttering or off the
     * floor, the arc or the landing is blocked or outside its forge, or the attack director has no room for the tell.
     * Package-private for its GameTest.
     */
    boolean start(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        refused = busy(now) ? "busy" : regent.windingUp() ? "winding up" : regent.revealing() ? "revealing"
                : regent.stands() ? "guttering" : !regent.onGround() ? "off the floor"
                : !SlagRegentEntity.LIMBS.can(regent.parts(), CLIP) ? (regent.gait().prone() ? "fallen" : "on its knees") : "";
        if (!refused.isEmpty()) return false;
        Vec3 home = regent.position();
        Vec3 mark = target.position();
        float was = regent.yBodyRot;
        float yaw = (float) (Mth.atan2(mark.z - home.z, mark.x - home.x) * Mth.RAD_TO_DEG) - 90.0F;
        regent.setYBodyRot(yaw); // the maul's landing below is read off this facing
        Vec3 maul = regent.parts().boneAt(CLIP, LANDS, "maul");
        Vec3 ahead = maul != null ? new Vec3(maul.x - home.x, 0.0, maul.z - home.z)
                : Vec3.directionFromRotation(0.0F, yaw).scale(REACH);
        boolean stump = regent.parts().broken("maul"); // no maul: the forearm's stump comes down, nearer its body
        if (stump) ahead = ahead.scale(SlagRegentEntity.STUMP_REACH);
        ring = stump ? RADIUS * SlagRegentEntity.STUMP_RING : RADIUS;
        Leap leap = new Leap(home, new Vec3(mark.x - ahead.x, mark.y, mark.z - ahead.z), LANDS - TAKEOFF, RISE);
        refused = !arena.within(leap.to(), LEASH_MARGIN) ? "landing outside the forge at " + leap.to()
                : blocked(level, leap);
        if (refused.isEmpty() && !regent.director.admit(target.getUUID(), now, LANDS)) refused = "the director said no";
        if (!refused.isEmpty()) {
            regent.setYBodyRot(was);
            return false;
        }
        regent.setYRot(yaw);
        regent.setYHeadRot(yaw);
        startedAt = now;
        strike = mark;
        regent.cue(SlagRegentEntity.LEAP_CUE);
        regent.windup(TAKEOFF, () -> takeOff(leap));
        regent.windup(LANDS, new GroundMark(mark, ring, FX.get("slagfire")), () -> land(level));
        regent.windup(LENGTH, () -> {}); // it stays bent over the maul until the clip ends
        return true;
    }

    /**
     * Empty if its body passes the whole arc without meeting a block and has floor to land on at the end; otherwise
     * what stops it.
     */
    private String blocked(ServerLevel level, Leap leap) {
        AABB body = regent.getBoundingBox();
        Vec3 home = regent.position();
        for (int t = 1; t <= leap.ticks(); t++) {
            AABB at = body.move(leap.at(t).subtract(home));
            if (!level.noCollision(regent, at)) return "the arc meets something at tick " + t + " (" + at + ")";
        }
        AABB down = body.move(leap.to().subtract(home)).move(0.0, -0.5, 0.0);
        return level.noCollision(regent, down) ? "no floor to land on at " + leap.to() : "";
    }

    /** Its feet leave the floor, from wherever the crouch left it; guttered in the crouch, it stays down. */
    private void takeOff(Leap planned) {
        if (regent.stands()) {
            strike = null;
            return;
        }
        arc = new Leap(regent.position(), planned.to(), planned.ticks(), planned.rise());
        flown = 0;
    }

    /** Server, first thing each tick: carries it along its arc while it is in the air, whatever else it is doing. */
    void fly() {
        if (arc == null) return;
        arc.carry(regent, ++flown);
        if (flown >= arc.ticks()) touchDown();
    }

    /** Back on the world's physics: landed, killed in the air, or loaded mid-leap (the arc is not saved). */
    void touchDown() {
        arc = null;
        Leap.release(regent);
    }

    /**
     * The maul comes down: the floor bursts round the ring, and, unless it guttered in the air, everyone in the ring is
     * hit and thrown out of it.
     */
    private void land(ServerLevel level) {
        Vec3 at = strike;
        strike = null;
        if (at == null) return; // it never took off
        touchDown();
        double radius = ring; // the stump's ring if the maul was gone when it crouched
        boolean stump = radius < RADIUS;
        int points = 28;
        for (int i = 0; i < points; i++) { // the ring's edge flares where the blow reached
            double a = i * Mth.TWO_PI / points;
            level.sendParticles(FX.get("slagfire"), at.x + Math.cos(a) * radius, at.y + 0.15, at.z + Math.sin(a) * radius,
                    2, 0.1, 0.05, 0.1, 0.02);
        }
        level.sendParticles(FX.get("spatter"), at.x, at.y + 0.2, at.z, stump ? 8 : 14, 1.2, 0.1, 1.2, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.5F, 0.4F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 0.6F);
        BossImpact.shake(level, at, 24.0, stump ? 0.5F : 0.85F, 20); // the heaviest landing it has, maul and all
        regent.wrecker().crater(level, at, radius); // guttered or not, its weight digs the floor out
        if (regent.stands()) return; // guttered in the air: it comes down, but swings at nobody
        BossImpact.hitStop(regent, null, 3); // its weight hits the floor, struck or not
        float damage = (float) regent.getAttributeValue(Attributes.ATTACK_DAMAGE)
                * (stump ? SlagRegentEntity.STUMP_DAMAGE : 1.0F);
        AABB blow = new AABB(at, at).inflate(radius, 2.5, radius);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, blow, e -> e != regent && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                && Mth.square(e.getX() - at.x) + Mth.square(e.getZ() - at.z) <= radius * radius)) {
            if (e.hurt(BossDamage.blow(regent, "slag_regent_leap"), damage)) {
                Vec3 out = new Vec3(e.getX() - at.x, 0.0, e.getZ() - at.z);
                Vec3 push = (out.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, regent.getYRot()) : out.normalize())
                        .scale(SHOVE);
                e.push(push.x, LIFT, push.z);
                e.hurtMarked = true;
                BossImpact.hitStop(regent, e, stump ? 3 : 5);
            }
        }
    }
}
