package com.cybersicilian.exile.compat.aether;

import com.cybersicilian.exile.rules.boss.RallyPass.Need;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Sun Spirit reworked (#733; {@code docs/bosses/aether-side-bosses.md} § The Sun Spirit): no blade touches it;
 * only the cold it throws away, kept alive between hands long enough, can reach it. Its signature verb is the rally
 * ({@link SunRally}).
 *
 * <ul>
 *   <li><b>Frozen only by a driven crystal.</b> The jar freezes it (175 ticks, the only time it can be hurt) when any
 *       batted-back ice crystal touches it; here only a crystal driven home after a full rally does. Any other breaks
 *       on its flank with a hiss.</li>
 *   <li><b>Fire Minions</b> (the jar's, one each freeze): at most {@link #MINION_CAP} alive; none in the Last Cold.</li>
 *   <li><b>The Last Cold</b> (at {@link #LAST_COLD_AT} health, every mode; it can't be taken lower before): it climbs
 *       to the apex and becomes noon. A ring of white light closes in from the walls over {@link #NOON} ticks; floor
 *       outside it is sunlit and burns ({@link #SUNLIGHT} a second). It throws one great ice crystal, which wants a
 *       touch more than an ice crystal, by up to three players ({@link Need#forGroup}). Driven home before the light
 *       reaches the centre, frost runs out across the floor and it sinks frozen for {@link #LAST_COLD_FROZEN} ticks,
 *       taking x{@link #LAST_COLD_TAKEN}. If the great crystal breaks or the light closes, noon flares
 *       ({@link #NOON_FLARE} to everyone in sunlight) and it throws another, the ring already halfway in. Its own ice
 *       crystals stop while noon lasts; its fire crystals keep coming.</li>
 * </ul>
 */
public final class SunSpiritFight {
    static final float LAST_COLD_AT = 0.15f, MELT_BELOW = 0.5f, SUNLIGHT = 0.05f, NOON_FLARE = 0.35f,
            LAST_COLD_TAKEN = 1.5f;
    static final int NOON = 300, LAST_COLD_FROZEN = 300, MINION_CAP = 3;
    static final double APEX_BELOW_CEILING = 4, CLIMB_SPEED = 0.35, SINK_SPEED = 0.5;
    private static final ResourceLocation ICE_CRYSTAL = ResourceLocation.fromNamespaceAndPath("aether", "ice_crystal");
    private static final ResourceLocation FIRE_MINION = ResourceLocation.fromNamespaceAndPath("aether", "fire_minion");

    /** One Spirit's fight. */
    static final class Fight {
        AABB hall;
        double homeY;
        /** When noon's ring started closing (moved back to halfway on a retry); -1 outside the Last Cold. */
        long noonFrom = -1;
        boolean lastColdDone, sinking;
        Projectile great;
        long boostUntil;
        Vec3 centre;
        double floorY, reach;
    }

    private static final Map<Mob, Fight> FIGHTS = new WeakHashMap<>();

    private SunSpiritFight() {}

    /** Each server tick of the Spirit, after the jar's own tick. */
    public static void tick(Mob s) {
        if (!(s.level() instanceof ServerLevel level)) return;
        SunSpiritBody body = (SunSpiritBody) s;
        Fight f = FIGHTS.get(s);
        if (!body.exile_compat$fighting() || !s.isAlive()) {
            if (f != null) end(s);
            return;
        }
        long now = level.getGameTime();
        if (f == null) {
            f = new Fight();
            f.hall = SliderFight.room(s);
            f.homeY = s.getY();
            FIGHTS.put(s, f);
        }
        List<ServerPlayer> here = fighters(level, s);
        adopt(level, s, f, here);
        SunRally.steer(level, s, now);
        if (f.sinking) sink(s, f);
        lastCold(level, s, body, f, here, now);
    }

    /**
     * Whether its {@code hurt} turns this hit away: an ice crystal batted back by a player freezes it only when driven
     * home after a full rally. Any other breaks on its flank.
     */
    public static boolean refuses(Mob s, DamageSource src) {
        if (!(s.level() instanceof ServerLevel level) || !FIGHTS.containsKey(s)) return false;
        Entity direct = src.getDirectEntity();
        if (!(direct instanceof Projectile c) || !SunRally.iceCrystal(c)) return false;
        if (!(src.getEntity() instanceof LivingEntity by) || by == s) return false;
        SunRally.Ball b = SunRally.ball(c);
        if (b != null && b.spirit == s && b.mode == SunRally.Mode.DRIVE) return false;
        SunCues.glance(level, c.position());
        SunRally.forget(c);
        c.discard();
        return true;
    }

    /**
     * Damage it takes: x{@link #LAST_COLD_TAKEN} while frozen by the Last Cold, and never below {@link #LAST_COLD_AT}
     * of its health before the Last Cold has run.
     */
    public static float taken(Mob s, float amount) {
        Fight f = FIGHTS.get(s);
        if (f == null) return amount;
        if (s.level().getGameTime() < f.boostUntil) amount *= LAST_COLD_TAKEN;
        // Noon itself is not held back: only the driven great crystal reaches it then.
        if (!f.lastColdDone && f.noonFrom < 0) {
            float floor = s.getMaxHealth() * LAST_COLD_AT;
            if (s.getHealth() - amount < floor) amount = Math.max(0, s.getHealth() - floor);
        }
        return amount;
    }

    /** After its {@code hurt}: a driven crystal froze it. The crystal is spent; the Last Cold's lands. */
    public static void hurtDone(Mob s, DamageSource src, boolean hurt) {
        Fight f = FIGHTS.get(s);
        if (!hurt || f == null || !(s.level() instanceof ServerLevel level)) return;
        if (!(src.getDirectEntity() instanceof Projectile c) || !SunRally.iceCrystal(c)) return;
        SunRally.Ball b = SunRally.ball(c);
        boolean great = b != null && b.great;
        SunRally.forget(c);
        c.discard();
        capMinions(level, s, f.noonFrom >= 0 || great);
        if (!great) {
            SunCues.freeze(level, s);
            return;
        }
        f.lastColdDone = true;
        f.noonFrom = -1;
        f.great = null;
        f.sinking = true;
        f.boostUntil = level.getGameTime() + LAST_COLD_FROZEN;
        ((SunSpiritBody) s).exile_compat$freezeFor(LAST_COLD_FROZEN);
        SunCues.freeze(level, s);
        SunCues.crust(level, f.centre, f.floorY, f.reach);
    }

    /** The fight is over (won, lost or reset): its crystals break. */
    public static void end(Mob s) {
        FIGHTS.remove(s);
        SunRally.drop(s);
    }

    /** The players fighting it, in its hall. */
    static List<ServerPlayer> fighters(ServerLevel level, Mob s) {
        Fight f = FIGHTS.get(s);
        AABB hall = f != null && f.hall != null ? f.hall.inflate(1) : s.getBoundingBox().inflate(24, 12, 24);
        return level.getEntitiesOfClass(ServerPlayer.class, hall, QueenFight::fighter);
    }

    /** Ice crystals it just threw join the rally; in the Last Cold they don't come at all. */
    private static void adopt(ServerLevel level, Mob s, Fight f, List<ServerPlayer> here) {
        AABB near = s.getBoundingBox().inflate(4);
        List<Projectile> fresh = level.getEntitiesOfClass(Projectile.class, near,
                c -> SunRally.iceCrystal(c) && c.getOwner() == s && !SunRally.managed(c));
        for (Projectile c : fresh) {
            if (f.noonFrom >= 0) {
                c.discard();
                continue;
            }
            int melt = s.getHealth() <= s.getMaxHealth() * MELT_BELOW ? SunRally.MELT : 0;
            SunRally.adopt(level, s, c, false, Need.forGroup(here.size(), false), melt, random(s, here));
        }
    }

    private static void lastCold(ServerLevel level, Mob s, SunSpiritBody body, Fight f, List<ServerPlayer> here,
            long now) {
        if (f.noonFrom < 0) {
            if (!f.lastColdDone && !here.isEmpty() && !body.exile_compat$frozen()
                    && s.getHealth() <= s.getMaxHealth() * LAST_COLD_AT) {
                begin(level, s, f, here, now);
            }
            return;
        }
        hold(s, f);
        double r = radius(f, now);
        if (now % 2 == 0) SunCues.noonRing(level, f.centre, f.floorY, r);
        if ((now - f.noonFrom) % 20 == 0) {
            for (ServerPlayer p : here) {
                if (sunlit(p, f, r)) {
                    p.hurt(level.damageSources().inFire(), p.getMaxHealth() * SUNLIGHT);
                    p.igniteForTicks(40);
                    SunCues.sunlit(level, p);
                }
            }
        }
        if (f.great == null || f.great.isRemoved()) {
            fail(level, s, f, here, now, r);
        } else if (r <= 0) {
            SunRally.shatter(level, f.great);
            fail(level, s, f, here, now, 0);
        }
    }

    /** Noon begins: the room's crystals break, it climbs, the ring starts closing and the great crystal comes. */
    private static void begin(ServerLevel level, Mob s, Fight f, List<ServerPlayer> here, long now) {
        f.noonFrom = now;
        if (f.hall != null) {
            Vec3 c = f.hall.getCenter();
            f.centre = new Vec3(c.x, f.homeY, c.z);
            f.reach = Math.hypot(f.hall.getXsize() / 2, f.hall.getZsize() / 2);
        } else {
            f.centre = new Vec3(s.getX(), f.homeY, s.getZ());
            f.reach = 18;
        }
        f.floorY = floor(level, f.centre);
        SunRally.drop(s);
        SunCues.noon(level, s);
        f.great = throwGreat(level, s, here);
        if (f.great == null) abandon(f);
    }

    /** The great crystal broke or the light closed: noon flares and it throws another, the ring halfway in. */
    private static void fail(ServerLevel level, Mob s, Fight f, List<ServerPlayer> here, long now, double r) {
        for (ServerPlayer p : here) {
            if (sunlit(p, f, r)) {
                p.hurt(level.damageSources().inFire(), p.getMaxHealth() * NOON_FLARE);
                p.igniteForTicks(60);
            }
        }
        SunCues.flare(level, s);
        f.noonFrom = now - NOON / 2;
        f.great = throwGreat(level, s, here);
        if (f.great == null) abandon(f);
    }

    /** No great crystal could be made (the Aether's crystal is missing): noon ends rather than flaring every tick. */
    private static void abandon(Fight f) {
        f.noonFrom = -1;
        f.lastColdDone = true;
    }

    private static Projectile throwGreat(ServerLevel level, Mob s, List<ServerPlayer> here) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ICE_CRYSTAL);
        if (!(type.create(level) instanceof Projectile c)) return null;
        c.setPos(s.getX(), s.getY() + s.getBbHeight() / 2, s.getZ());
        c.setOwner(s);
        level.addFreshEntity(c);
        SunRally.adopt(level, s, c, true, Need.forGroup(here.size(), true), 0, random(s, here));
        SunCues.greatThrow(level, s);
        return c;
    }

    private static double radius(Fight f, long now) {
        return f.reach * Math.max(0, 1 - (now - f.noonFrom) / (double) NOON);
    }

    private static boolean sunlit(ServerPlayer p, Fight f, double r) {
        return Math.hypot(p.getX() - f.centre.x, p.getZ() - f.centre.z) > r;
    }

    /** It climbs to the apex and holds there while noon lasts (its own flight would move it on). */
    private static void hold(Mob s, Fight f) {
        double apex = f.hall != null ? f.hall.maxY - APEX_BELOW_CEILING : f.homeY + 8;
        Vec3 to = new Vec3(f.centre.x, Math.max(f.homeY, apex), f.centre.z).subtract(s.position());
        Vec3 step = to.length() <= CLIMB_SPEED ? to : to.normalize().scale(CLIMB_SPEED);
        s.setPos(s.getX() + step.x, s.getY() + step.y, s.getZ() + step.z);
        s.setDeltaMovement(Vec3.ZERO);
    }

    /** Frozen by the Last Cold, it sinks back to the floor's height, where blades reach it. */
    private static void sink(Mob s, Fight f) {
        if (s.getY() <= f.homeY + 0.05) {
            f.sinking = false;
            return;
        }
        s.setPos(s.getX(), Math.max(f.homeY, s.getY() - SINK_SPEED), s.getZ());
        s.setDeltaMovement(Vec3.ZERO);
    }

    /** At most {@link #MINION_CAP} Fire Minions; the one a freeze just made goes if there are more, or {@code none}. */
    private static void capMinions(ServerLevel level, Mob s, boolean none) {
        List<Mob> minions = level.getEntitiesOfClass(Mob.class, s.getBoundingBox().inflate(48),
                m -> FIRE_MINION.equals(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType())));
        long old = minions.stream().filter(m -> m.tickCount > 0).count();
        if (!none && old < MINION_CAP) return;
        for (Mob m : minions) {
            if (m.tickCount == 0) m.discard();
        }
    }

    /** The floor under {@code at}: the first solid block within twelve below, else its own height. */
    private static double floor(ServerLevel level, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable();
        for (int i = 0; i < 12; i++, p.move(0, -1, 0)) {
            if (!level.getBlockState(p).isAir()) return p.getY() + 1;
        }
        return at.y;
    }

    private static ServerPlayer random(Mob s, List<ServerPlayer> here) {
        return here.isEmpty() ? null : here.get(s.getRandom().nextInt(here.size()));
    }
}
