package com.cybersicilian.exile.compat.aether;

import com.cybersicilian.exile.rules.boss.RallyPass;
import com.cybersicilian.exile.rules.boss.RallyPass.Need;
import com.cybersicilian.exile.rules.boss.RallyPass.Touch;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * The rally rule on the Aether's ice crystals (#733; {@code docs/bosses/aether-side-bosses.md} § The Sun Spirit): the
 * Spirit's ice crystal is kept in the air from player to player until it is cold enough, then driven into it.
 *
 * <ul>
 *   <li><b>The throw.</b> A crystal leaves the Spirit at a fighting player, straight, at {@link #THROW_SPEED} (the
 *       great crystal of the Last Cold at {@link #GREAT_THROW_SPEED}), with one frost.</li>
 *   <li><b>A touch</b> is a player's melee strike on it ({@link RallyPass} counts them; arrows don't touch). Each
 *       touch sends it on an <b>assisted pass</b>: toward the nearest other player within 30 degrees of where the
 *       striker looks, in an arc at {@link #PASS_SPEED} blocks a tick along the ground; with nobody in that cone, a
 *       slow lob {@link #LOB} blocks where the striker looks, so a player alone can step under it and strike again.
 *       A player who swings as it reaches them receives it, as if
 *       they had struck it.</li>
 *   <li><b>Ready</b> after {@link Need} touches by enough different players: it rings and glows; the next strike
 *       <b>drives</b> it straight at the Spirit, homing, at {@link #DRIVE_SPEED}.</li>
 *   <li><b>Shatter.</b> A crystal that touches the floor, a wall or a pillar breaks. One that reaches a player who
 *       isn't swinging bursts on them: {@link #BURST} of their health and frostbite. Below half health its frost
 *       melts: a touch lost for every {@link #MELT} ticks without one.</li>
 * </ul>
 * Only a driven crystal freezes the Spirit ({@link SunSpiritFight#refuses}); any other breaks on its flank.
 */
public final class SunRally {
    static final double THROW_SPEED = 0.35, GREAT_THROW_SPEED = 0.3, PASS_SPEED = 0.6, GRAVITY = 0.04,
            DRIVE_SPEED = 1.0, LOB = 3, LOB_SPEED = 0.2;
    /** Ticks between two touches that count (one swing is one touch); the striker's own grace from their pass. */
    static final int TOUCH_GAP = 5, OWN_GRACE = 8, MELT = 60;
    static final float BURST = 0.10f;
    private static final ResourceLocation ICE_CRYSTAL = ResourceLocation.fromNamespaceAndPath("aether", "ice_crystal");

    enum Mode {
        THROWN,
        PASS,
        DRIVE
    }

    /** One rallied crystal. */
    static final class Ball {
        final Mob spirit;
        final RallyPass<UUID> rally;
        final boolean great;
        Mode mode = Mode.THROWN;
        UUID striker;
        long struckAt = Long.MIN_VALUE / 2;

        Ball(Mob spirit, RallyPass<UUID> rally, boolean great) {
            this.spirit = spirit;
            this.rally = rally;
            this.great = great;
        }
    }

    private static final Map<Entity, Ball> BALLS = new WeakHashMap<>();

    private SunRally() {}

    static boolean iceCrystal(Entity e) {
        return ICE_CRYSTAL.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
    }

    static Ball ball(Entity c) {
        return BALLS.get(c);
    }

    static boolean managed(Entity c) {
        return BALLS.containsKey(c);
    }

    /** A crystal the Spirit just threw joins the rally, aimed at {@code at} (or left on the jar's course if null). */
    static void adopt(ServerLevel level, Mob spirit, Projectile c, boolean great, Need need, int melt, ServerPlayer at) {
        BALLS.put(c, new Ball(spirit, new RallyPass<>(need, melt, level.getGameTime()), great));
        if (at == null) return;
        Vec3 to = chest(at).subtract(c.position());
        if (to.lengthSqr() > 1e-6) c.setDeltaMovement(to.normalize().scale(great ? GREAT_THROW_SPEED : THROW_SPEED));
        c.hasImpulse = true;
    }

    /**
     * The crystal was hit (its {@code hurt}): a fighter's melee strike is a touch. Null leaves the hit to the jar (a
     * crystal not in a rally); otherwise what {@code hurt} returns.
     */
    public static Boolean struck(Projectile c, DamageSource src) {
        Ball b = BALLS.get(c);
        if (b == null) return null;
        if (!(c.level() instanceof ServerLevel level)) return true;
        if (!(src.getEntity() instanceof ServerPlayer p) || src.getDirectEntity() != p || !QueenFight.fighter(p)) {
            return false;
        }
        strike(level, c, b, p);
        return true;
    }

    /** The crystal reached an entity (its {@code onHitEntity}): true when the rally handled it. */
    public static boolean contact(Projectile c, Entity hit) {
        Ball b = BALLS.get(c);
        if (b == null || !(c.level() instanceof ServerLevel level)) return false;
        // The Spirit itself: the jar's own hit runs into the Spirit's hurt, where only a driven crystal freezes it.
        if (hit == b.spirit) return false;
        if (!(hit instanceof ServerPlayer p) || !QueenFight.fighter(p) || b.mode == Mode.DRIVE) return true;
        long now = level.getGameTime();
        if (p.getUUID().equals(b.striker) && now - b.struckAt < OWN_GRACE) return true;
        if (p.swinging) {
            strike(level, c, b, p);
            return true;
        }
        p.hurt(level.damageSources().thrown(c, b.spirit), p.getMaxHealth() * BURST);
        p.setTicksFrozen(Math.max(p.getTicksFrozen(), p.getTicksRequiredToFreeze() + 60));
        SunCues.burst(level, p);
        forget(c);
        c.discard();
        return true;
    }

    /** The crystal met a block (its {@code onHitBlock}): a rallied crystal shatters. */
    public static boolean wall(Projectile c) {
        if (!BALLS.containsKey(c) || !(c.level() instanceof ServerLevel level)) return false;
        shatter(level, c);
        return true;
    }

    /** Each tick of the Spirit: passes fall, drives home, frost melts and shows. */
    static void steer(ServerLevel level, Mob spirit, long now) {
        for (Projectile c : of(spirit)) {
            Ball b = BALLS.get(c);
            if (b == null) continue;
            if (c.isRemoved()) {
                BALLS.remove(c);
                continue;
            }
            switch (b.mode) {
                case PASS -> c.setDeltaMovement(c.getDeltaMovement().subtract(0, GRAVITY, 0));
                case DRIVE -> {
                    Vec3 to = spirit.getBoundingBox().getCenter().subtract(c.position());
                    if (to.lengthSqr() > 1e-6) c.setDeltaMovement(to.normalize().scale(DRIVE_SPEED));
                }
                case THROWN -> {}
            }
            if (b.mode != Mode.THROWN && now % 2 == 0) c.hasImpulse = true;
            if (b.rally.melt(now)) SunCues.melt(level, c);
            if (now % 2 == 0) SunCues.frost(level, c, b.rally.frost(), b.rally.ready(), b.great);
        }
    }

    /** The Spirit's rallied crystals still in the world. */
    static List<Projectile> of(Mob spirit) {
        List<Projectile> out = new ArrayList<>();
        for (Map.Entry<Entity, Ball> e : BALLS.entrySet()) {
            if (e.getValue().spirit == spirit && e.getKey() instanceof Projectile p) out.add(p);
        }
        return out;
    }

    static void shatter(ServerLevel level, Projectile c) {
        SunCues.shatter(level, c.position());
        forget(c);
        c.discard();
    }

    static void forget(Entity c) {
        BALLS.remove(c);
    }

    /** The fight is over: its crystals break. */
    static void drop(Mob spirit) {
        for (Projectile c : of(spirit)) {
            if (c.level() instanceof ServerLevel level && !c.isRemoved()) shatter(level, c);
            else forget(c);
        }
    }

    private static void strike(ServerLevel level, Projectile c, Ball b, ServerPlayer p) {
        long now = level.getGameTime();
        if (now - b.struckAt < TOUCH_GAP) return;
        Touch t = b.rally.touch(p.getUUID(), now);
        c.setOwner(p);
        b.striker = p.getUUID();
        b.struckAt = now;
        if (t == Touch.DRIVE) {
            b.mode = Mode.DRIVE;
            Vec3 to = b.spirit.getBoundingBox().getCenter().subtract(c.position());
            if (to.lengthSqr() > 1e-6) c.setDeltaMovement(to.normalize().scale(DRIVE_SPEED));
            c.hasImpulse = true;
            SunCues.drive(level, c.position());
            return;
        }
        pass(level, c, b, p);
        SunCues.touch(level, c.position(), b.rally.frost());
        if (t == Touch.READY) SunCues.ready(level, c.position());
    }

    /** The assisted pass: an arc to the nearest player in the striker's cone, else a lob where they look. */
    private static void pass(ServerLevel level, Projectile c, Ball b, ServerPlayer p) {
        List<ServerPlayer> others = new ArrayList<>(SunSpiritFight.fighters(level, b.spirit));
        others.removeIf(o -> o == p);
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        double[][] offsets = new double[others.size()][];
        for (int i = 0; i < others.size(); i++) {
            Vec3 o = chest(others.get(i)).subtract(eye);
            offsets[i] = new double[] {o.x, o.y, o.z};
        }
        int i = RallyPass.pick(new double[] {look.x, look.y, look.z}, offsets, RallyPass.CONE_DEGREES);
        Vec3 target;
        double speed = PASS_SPEED;
        if (i >= 0) {
            target = chest(others.get(i));
        } else {
            speed = LOB_SPEED;
            Vec3 flat = new Vec3(look.x, 0, look.z);
            flat = flat.lengthSqr() < 1e-6 ? Vec3.ZERO : flat.normalize().scale(LOB);
            target = new Vec3(eye.x + flat.x, eye.y - 0.3, eye.z + flat.z);
        }
        Vec3 off = target.subtract(c.position());
        double[] v = RallyPass.arc(new double[] {off.x, off.y, off.z}, speed, GRAVITY);
        c.setDeltaMovement(v[0], v[1], v[2]);
        c.hasImpulse = true;
        b.mode = Mode.PASS;
    }

    static Vec3 chest(Entity e) {
        return e.position().add(0, e.getBbHeight() * 0.6, 0);
    }
}
