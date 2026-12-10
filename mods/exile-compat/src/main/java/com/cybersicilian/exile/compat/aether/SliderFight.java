package com.cybersicilian.exile.compat.aether;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * The Slider reworked (#732; {@code docs/bosses/aether-side-bosses.md} § The Slider): a living block you mine on the
 * move. Its signature verb is the seam: only a pick bites, and only on the face trailing its slide.
 *
 * <ul>
 *   <li><b>Arrival</b> ({@link #ARRIVAL} ticks after the waking hit): it can't be hurt and doesn't move.</li>
 *   <li><b>Slide.</b> Every slide has a {@link #WINDUP}-tick tell: a grind rising in pitch and a 3-wide dust lane from
 *       its front face to the wall, brighter in the last {@link #LOCK} ticks. It only ever slides along the lane it
 *       drew, to the wall. The jar's random pauses (2-15 ticks) become 30-50 between slides (20-30 below a quarter).
 *       The jar's back-off and up-or-down goals come off: phase 1 slides the floor's grid only.</li>
 *   <li><b>The seam rule</b> owns the damage check, which in the jar takes anything that digs like a pickaxe on any
 *       face: during the tell and the slide, and for {@link #SEAM_HOLD} ticks after it stops, the seam is lit on the
 *       trailing face. A pick ({@code pickaxe_dig} or {@code #aether:slider_damaging_items}, or a thrown
 *       {@code #aether:slider_damaging_projectiles}) on the seam bites and cracks that face; anything else clangs off
 *       with a spark and a ring (no chat line), as do picks from above or from outside the room.</li>
 *   <li><b>Flinch.</b> {@link #CRACKS} cracks on a face and it judders still for {@link #FLINCH} ticks, in which a pick
 *       on any side face bites at x{@link #FLINCH_TAKEN}; then that face's cracks reset.</li>
 *   <li><b>The Compactor</b> (at a quarter health, the jar's critical): {@link SliderWalls}.</li>
 * </ul>
 */
public final class SliderFight {
    static final int ARRIVAL = 60, WINDUP = 20, LOCK = 8, SEAM_HOLD = 20, FLINCH = 30, CRACKS = 4, STALL = 40;
    static final int REST = 30, REST_SPREAD = 20, REST_CRITICAL = 20, REST_CRITICAL_SPREAD = 10;
    static final float FLINCH_TAKEN = 1.5f;
    static final double LANE_WIDTH = 3, LANE_FAR = 64;
    private static final TagKey<Item> PICKS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("aether", "slider_damaging_items"));
    private static final TagKey<EntityType<?>> THROWN_PICKS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("aether", "slider_damaging_projectiles"));

    /** One Slider's fight. */
    static final class Fight {
        AABB room;
        SliderWalls walls;
        /** The lane drawn or slid, or null at rest. */
        Direction lane;
        Vec3 lanePoint;
        long windupEnd, seamUntil, flinchUntil, arrivalUntil, landedAt = Long.MIN_VALUE / 2;
        boolean sliding, compacting;
        Direction seam;
        final int[] cracks = new int[4];
    }

    private static final Map<Mob, Fight> FIGHTS = new WeakHashMap<>();

    private SliderFight() {}

    /** The waking hit started the fight: the arrival, in which it neither moves nor can be hurt. */
    public static void arrive(Mob s) {
        if (!(s.level() instanceof ServerLevel level)) return;
        Fight f = fight(level, s);
        f.arrivalUntil = level.getGameTime() + ARRIVAL;
        body(s).exile_compat$setMoveDelay(ARRIVAL);
        SliderCues.arrive(level, s);
    }

    /** Whether the seam rule turns this hit away (the jar's {@code hurt} is then not run). */
    public static boolean refuses(Mob s, DamageSource src) {
        if (!(s.level() instanceof ServerLevel level) || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        boolean fighting = body(s).exile_compat$fighting();
        Entity direct = src.getDirectEntity();
        if (direct instanceof Projectile p) {
            if (!p.getType().is(THROWN_PICKS)) {
                p.setDeltaMovement(p.getDeltaMovement().scale(-0.3));
                SliderCues.clang(level, s, p.position());
                return true;
            }
            return fighting && !bites(level, s, p.position(), p.getOwner());
        }
        if (!(direct instanceof LivingEntity attacker)) return false;
        if (!pick(attacker.getMainHandItem())) {
            SliderCues.clang(level, s, attacker.position());
            return true;
        }
        // Asleep, a pick wakes it (the jar's own start).
        return fighting && !bites(level, s, attacker.position(), attacker);
    }

    /** Damage it takes from a hit that bit: more while it flinches. */
    public static float taken(Mob s, float amount) {
        Fight f = FIGHTS.get(s);
        return f != null && s.level().getGameTime() < f.flinchUntil ? amount * FLINCH_TAKEN : amount;
    }

    /**
     * Where the jar's move goal heads: the drawn lane's far end once the tell is done, or nowhere (null) while it rests,
     * winds up or flinches. Outside a fight, the jar's own point.
     */
    public static Vec3 targetPoint(Mob s, Vec3 jar) {
        if (!body(s).exile_compat$fighting()) return jar;
        Fight f = FIGHTS.get(s);
        if (f == null || f.lane == null || s.level().getGameTime() < f.flinchUntil) return null;
        return f.lanePoint;
    }

    /** The fight is over (won or reset): the walls go back. */
    public static void end(Mob s) {
        FIGHTS.remove(s);
        if (s.level() instanceof ServerLevel level) SliderWalls.restoreSaved(level, s);
    }

    /** Each server AI step, after the jar's own (which counts down its move delay). */
    public static void tick(Mob s) {
        if (!(s.level() instanceof ServerLevel level)) return;
        SliderBody body = body(s);
        if (!body.exile_compat$fighting() || !s.isAlive()) {
            if (FIGHTS.containsKey(s)) end(s);
            else SliderWalls.restoreSaved(level, s);
            return;
        }
        Fight f = fight(level, s);
        long now = level.getGameTime();
        boolean moving = s.getDeltaMovement().lengthSqr() > 1.0E-6;
        if (f.lane != null && moving) f.sliding = true;
        if (f.sliding && !moving) landed(s, f, body, now);
        if (now >= f.arrivalUntil && now >= f.flinchUntil) {
            if (f.lane == null && !moving) windup(level, s, f, body, now);
            else if (f.lane != null && !f.sliding) {
                if (now % 2 == 0) SliderCues.lane(level, s, f.lane, reach(f, s, f.lane), now >= f.windupEnd - LOCK);
                if (now == f.windupEnd - WINDUP / 2) SliderCues.grind(level, s, 1.33f);
                // It drew a lane and never went (nothing to slide at): drop it; the next slide gets its own tell.
                if (now > f.windupEnd + STALL) f.lane = null;
            }
        }
        Direction seam = seam(f, now);
        if (seam != null && now % 3 == 0) SliderCues.seam(level, s, seam);
        if (!f.compacting && f.walls != null && s.getHealth() <= s.getMaxHealth() / 4) {
            f.compacting = true;
            f.walls.begin(now);
            SliderCues.compactor(level, s);
        }
        if (f.compacting && f.walls != null) f.walls.tick(level, s, now, f.sliding, f.landedAt);
    }

    /** At rest with a target: draw the next lane, {@link #WINDUP} ticks before it goes. */
    private static void windup(ServerLevel level, Mob s, Fight f, SliderBody body, long now) {
        LivingEntity t = s.getTarget();
        int delay = body.exile_compat$moveDelay();
        if (t == null || !t.isAlive() || delay > WINDUP) return;
        Direction lane = pickLane(f, s, t, now);
        if (lane == null) return;
        if (delay < WINDUP) {
            delay = WINDUP;
            body.exile_compat$setMoveDelay(WINDUP);
        }
        f.lane = lane;
        f.lanePoint = s.position().add(lane.getStepX() * LANE_FAR, 0, lane.getStepZ() * LANE_FAR);
        f.windupEnd = now + delay;
        SliderCues.grind(level, s, 1f);
    }

    /** Along the axis its target lies most along; the other axis if the Compactor's next wall bans that lane. */
    private static Direction pickLane(Fight f, Mob s, LivingEntity t, long now) {
        double dx = t.getX() - s.getX(), dz = t.getZ() - s.getZ();
        boolean alongX = Math.abs(dx) >= Math.abs(dz);
        Direction x = dx >= 0 ? Direction.EAST : Direction.WEST, z = dz >= 0 ? Direction.SOUTH : Direction.NORTH;
        Direction first = alongX ? x : z, second = alongX ? z : x;
        if (f.walls == null || !f.walls.bans(first, now)) return first;
        return f.walls.bans(second, now) ? null : second;
    }

    /** The slide is over: the seam holds on the face it trailed, and the rest before the next tell starts. */
    private static void landed(Mob s, Fight f, SliderBody body, long now) {
        f.sliding = false;
        if (f.lane != null) f.seam = f.lane.getOpposite();
        f.seamUntil = now + SEAM_HOLD;
        f.lane = null;
        f.landedAt = now;
        boolean critical = s.getHealth() <= s.getMaxHealth() / 4;
        int rest = critical
                ? REST_CRITICAL + s.getRandom().nextInt(REST_CRITICAL_SPREAD + 1)
                : REST + s.getRandom().nextInt(REST_SPREAD + 1);
        body.exile_compat$setMoveDelay(rest);
    }

    /** Whether a pick at {@code at} bites; counts the crack and the flinch, and shows the bite or the clang. */
    private static boolean bites(ServerLevel level, Mob s, Vec3 at, Entity who) {
        Fight f = fight(level, s);
        long now = level.getGameTime();
        Direction face = face(s.getBoundingBox(), at);
        boolean outside = who != null && f.room != null && !f.room.deflate(1).contains(who.position());
        if (outside || face == null || now < f.arrivalUntil) {
            SliderCues.clang(level, s, at);
            return false;
        }
        if (now < f.flinchUntil) {
            SliderCues.bite(level, s, face);
            return true;
        }
        if (face != seam(f, now)) {
            SliderCues.clang(level, s, at);
            return false;
        }
        SliderCues.bite(level, s, face);
        // A swing inside its hurt cooldown still bites (the jar decides the damage) but cracks nothing.
        if (s.invulnerableTime > 10) return true;
        int i = face.get2DDataValue();
        if (++f.cracks[i] >= CRACKS) {
            f.cracks[i] = 0;
            flinch(level, s, f, now);
        } else {
            SliderCues.crack(level, s, face, f.cracks[i]);
        }
        return true;
    }

    private static void flinch(ServerLevel level, Mob s, Fight f, long now) {
        f.flinchUntil = now + FLINCH;
        if (f.lane != null && !f.sliding) f.lane = null;
        SliderBody body = body(s);
        body.exile_compat$setMoveDelay(Math.max(body.exile_compat$moveDelay(), FLINCH));
        SliderCues.flinch(level, s);
    }

    /** The lit face: trailing the lane drawn or slid, else held a while after a landing, else none. */
    static Direction seam(Fight f, long now) {
        if (f.lane != null) return f.lane.getOpposite();
        return now < f.seamUntil ? f.seam : null;
    }

    /** The side face {@code at} is on, or null from above (the top has no seam). */
    static Direction face(AABB box, Vec3 at) {
        if (at.y >= box.maxY - 0.05) return null;
        Vec3 c = box.getCenter();
        double dx = at.x - c.x, dz = at.z - c.z;
        if (Math.abs(dx) >= Math.abs(dz)) return dx >= 0 ? Direction.EAST : Direction.WEST;
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    static boolean pick(ItemStack stack) {
        return !stack.isEmpty() && (stack.canPerformAction(ItemAbilities.PICKAXE_DIG) || stack.is(PICKS));
    }

    private static double reach(Fight f, Mob s, Direction lane) {
        return f.walls != null ? f.walls.reach(s, lane) : 16;
    }

    private static Fight fight(ServerLevel level, Mob s) {
        Fight f = FIGHTS.get(s);
        if (f == null) {
            f = new Fight();
            f.room = room(s);
            f.walls = SliderWalls.open(level, s, f.room);
            FIGHTS.put(s, f);
        }
        return f;
    }

    private static SliderBody body(Mob s) {
        return (SliderBody) s;
    }

    /**
     * The bronze room's bounds from the jar's {@code BossRoomTracker} (Nitrogen's record, which we don't compile
     * against), or null for a Slider with no dungeon.
     */
    static AABB room(Mob s) {
        try {
            Object tracker = s.getClass().getMethod("getDungeon").invoke(s);
            return tracker == null ? null : (AABB) tracker.getClass().getMethod("roomBounds").invoke(tracker);
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            return null;
        }
    }
}
