package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossFinisher;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Regent's verb, go inside (docs/bosses/02-ooze-regent.md § Interior rules). Its body is a square drop
 * {@link #HALF} blocks to a side from its middle, turned only in quarter turns, so its four faces are front, back, left
 * and right of its own yaw. A face is open while its rind is down ({@link #open}).
 * <ul>
 *   <li>Walk into an open face and you are <b>inside</b>: {@link #SLOW} of your speed, {@link #PRESSURE} of your health
 *   a second, and your blows reach the nucleus. At most {@link #ROOM} at once: the next is pushed back.</li>
 *   <li>A closed face pushes you back out, and so does an open one a gel cork sits on ({@link OozeCorks}). You may
 *   always walk out through any face.</li>
 *   <li>A Clench expels everyone inside {@link #EXPEL} blocks out through the nearest open face (the front when none),
 *   and those still inside take its damage ({@link #clench}). A Half-Clench does it to the half behind the septum.</li>
 *   <li>Its finisher, Subsume ({@link OozeFinisher}), holds a spent player at its middle: they are <b>held</b>, inside
 *   whatever faces are open, so their blows reach the nucleus. Nothing pushes them, the pressure and the Clench pass
 *   them by (the finisher is their death), and when it lets go of them alive it spits them out of its front.</li>
 * </ul>
 */
final class OozeInside {
    /** Half the drop's width; how high it stands; how many fit inside. */
    static final double HALF = 1.95, HIGH = 3.0, EXPEL = 4.0;
    static final int ROOM = 4;
    /** Inside: speed taken off, and health lost a second (2%). */
    static final double SLOW = -0.65;
    static final float PRESSURE = 0.02F;
    private static final ResourceLocation SLOW_ID = ExileFrontier.id("ooze_inside");

    /** A face of the drop, by its outward normal in the Regent's own frame (front is -z, the way it faces). */
    enum Face { FRONT, BACK, LEFT, RIGHT }

    private final OozeRegentEntity regent;
    private final Set<Face> open = new HashSet<>();
    private final Set<UUID> inside = new HashSet<>();
    private final Map<UUID, Integer> since = new HashMap<>();
    /** Players its Subsume holds at its middle ({@link BossFinisher#pinned}), spat out when it lets go. */
    private final Set<UUID> held = new HashSet<>();

    OozeInside(OozeRegentEntity regent) {
        this.regent = regent;
    }

    void open(Face... faces) {
        open.addAll(List.of(faces));
    }

    void close(Face face) {
        open.remove(face);
    }

    void closeAll() {
        open.clear();
    }

    boolean anyOpen() {
        return !open.isEmpty();
    }

    boolean isOpen(Face face) {
        return open.contains(face);
    }

    /** Whether {@code entity} (or, for a projectile, its shooter) is inside the Regent now. */
    boolean holds(@Nullable Entity entity) {
        return entity != null && inside.contains(entity.getUUID());
    }

    int count() {
        return inside.size();
    }

    /** {@code at} in the Regent's own frame: x to its left, z to its back. */
    private Vec3 local(Vec3 at) {
        Vec3 off = at.subtract(regent.position());
        double yaw = Math.toRadians(regent.getYRot());
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        // Minecraft's facing for yaw 0 is +z; the drop's front is the way it faces.
        double fwd = off.x * -sin + off.z * cos, left = off.x * cos + off.z * sin;
        return new Vec3(left, off.y, -fwd);
    }

    private Vec3 world(Vec3 local) {
        double yaw = Math.toRadians(regent.getYRot());
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        double fwd = -local.z, left = local.x;
        return regent.position().add(fwd * -sin + left * cos, local.y, fwd * cos + left * sin);
    }

    private static boolean within(Vec3 l) {
        return Math.abs(l.x) < HALF && Math.abs(l.z) < HALF && l.y > -0.5 && l.y < HIGH;
    }

    /** The face nearest {@code l} (its shallowest side). */
    private static Face nearest(Vec3 l) {
        double front = HALF + l.z, back = HALF - l.z, left = HALF - l.x, right = HALF + l.x;
        double best = Math.min(Math.min(front, back), Math.min(left, right));
        return best == front ? Face.FRONT : best == back ? Face.BACK : best == left ? Face.LEFT : Face.RIGHT;
    }

    private static Vec3 normal(Face face) {
        return switch (face) {
            case FRONT -> new Vec3(0, 0, -1);
            case BACK -> new Vec3(0, 0, 1);
            case LEFT -> new Vec3(1, 0, 0);
            case RIGHT -> new Vec3(-1, 0, 0);
        };
    }

    void tick(ServerLevel level) {
        long now = level.getGameTime();
        for (Player p : regent.players(HALF + 2.0)) {
            Vec3 l = local(p.position());
            boolean in = within(l);
            UUID id = p.getUUID();
            if (regent.finisher().busy() && p instanceof ServerPlayer sp && BossFinisher.pinned(sp)) { // gulped: inside, however full or shut
                if (!inside.contains(id)) enter(p);
                held.add(id);
                continue;
            }
            if (held.remove(id)) { // let go alive: it spits them out
                spit(p);
                continue;
            }
            if (inside.contains(id)) {
                if (!in) leave(p);
                else if (since.merge(id, 1, Integer::sum) % 20 == 0) {
                    p.hurt(BossDamage.blow(regent, "ooze_regent_press"), p.getMaxHealth() * PRESSURE);
                }
                continue;
            }
            if (!in) continue;
            Face face = nearest(l);
            if (open.contains(face) && inside.size() < ROOM && regent.alive() && !regent.corks().corked(face)) enter(p);
            else push(p, l, face);
        }
        inside.removeIf(id -> {
            Player p = level.getPlayerByUUID(id);
            if (p == null || !p.isAlive()) return true;
            return false;
        });
        held.retainAll(inside);
    }

    private void enter(Player p) {
        inside.add(p.getUUID());
        since.put(p.getUUID(), 0);
        slow(p, true);
        OozeRig.sound(p.level(), p.position(), "gape", 0.8F, 1.4F);
    }

    private void leave(Player p) {
        inside.remove(p.getUUID());
        since.remove(p.getUUID());
        slow(p, false);
    }

    /** A closed face is firm: it pushes you back out along its normal. */
    private void push(Player p, Vec3 l, Face face) {
        Vec3 out = world(normal(face)).subtract(regent.position()).normalize();
        double depth = switch (face) {
            case FRONT -> HALF + l.z;
            case BACK -> HALF - l.z;
            case LEFT -> HALF - l.x;
            case RIGHT -> HALF + l.x;
        };
        p.push(out.x * Math.min(0.4, 0.1 + depth * 0.2), 0.0, out.z * Math.min(0.4, 0.1 + depth * 0.2));
        p.hurtMarked = true;
    }

    /**
     * The Clench: everyone inside (only those in the clenched {@code half}, when it is a Half-Clench: front or back of
     * the septum) is thrown {@link #EXPEL} blocks out through the nearest open face, and takes {@code weight}. True if any.
     */
    boolean clench(ServerLevel level, float weight, @Nullable Face half) {
        boolean any = false;
        for (UUID id : List.copyOf(inside)) {
            Player p = level.getPlayerByUUID(id);
            if (p == null || held.contains(id)) continue;
            Vec3 l = local(p.position());
            if (half == Face.FRONT && l.z > 0.0 || half == Face.BACK && l.z < 0.0) continue;
            Face out = open.isEmpty() ? Face.FRONT : open.stream().min((a, b) -> Double.compare(
                    l.distanceTo(normal(a).scale(HALF)), l.distanceTo(normal(b).scale(HALF)))).orElse(Face.FRONT);
            if (half != null && open.contains(half)) out = half;
            leave(p);
            Vec3 to = world(normal(out).scale(HALF + EXPEL));
            p.teleportTo(to.x, regent.getY() + 0.2, to.z);
            regent.strike(p, weight, to.subtract(regent.position()), 0.4);
            p.resetFallDistance();
            any = true;
        }
        return any;
    }

    /** Everyone out at once, unhurt (the Drink, a reset, its death). */
    void release(ServerLevel level) {
        for (UUID id : List.copyOf(inside)) {
            Player p = level.getPlayerByUUID(id);
            if (p != null) out(p);
        }
        inside.clear();
        held.clear();
        open.clear();
    }

    /** Out of its front, unhurt. */
    private void out(Player p) {
        leave(p);
        Vec3 to = world(normal(Face.FRONT).scale(HALF + EXPEL));
        p.teleportTo(to.x, regent.getY() + 0.2, to.z);
        p.resetFallDistance();
    }

    /** Subsume let go of {@code p} alive (its verb, a way out): spat out of its front. */
    private void spit(Player p) {
        out(p);
        OozeRig.sound(p.level(), p.position(), "slap", 1.2F, 0.8F);
        if (p.level() instanceof ServerLevel level) {
            level.sendParticles(OozeRig.fx(OozeRig.P_GLOB), p.getX(), p.getY() + 1.0, p.getZ(), 12, 0.3, 0.4, 0.3, 0.1);
        }
    }

    /** Where the open face is, on the ground, for its glow and the corks (the front when none is open). */
    Vec3 faceAt(Face face) {
        return world(normal(face).scale(HALF + 0.3));
    }

    private static void slow(Player p, boolean on) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SLOW_ID);
        if (on) speed.addTransientModifier(new AttributeModifier(SLOW_ID, SLOW, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
