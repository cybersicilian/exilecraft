package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Gale Orrery's loose planets as actors (Ian, 2026-12-03: fights that don't feel flat), from its second phase on.
 * The Orrery directs them; each move is marked on the ground before it lands:
 * <ul>
 *   <li><b>Transit</b> ({@link #transit}): the free planet nearest its partner stops and aims, a lane marked from under
 *   it through them and on past ({@link OrreryPlanetEntity#transit}), and is thrown down it. Its answer to whoever
 *   keeps their distance, and a link in its strings.</li>
 *   <li><b>Perihelion</b> ({@link #perihelion}): a band is marked round the Orrery through where its partner stands
 *   ({@link GroundArc}, all the way round); the orbit widens into it and the planets sweep a lap of it at waist height,
 *   the band drawn while they do. The Orrery holds still through it. Step out of the band, in or out.</li>
 * </ul>
 * Its great strike lines them up ({@link OrrerySyzygy}); its death drops them ({@link OrreryDeath}). Server side.
 */
final class OrreryPlanets {
    /** The Orrery's own particles (boss_particles/gale_orrery.json). */
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    /** A transit: ticks from its aim to the run reaching its partner, the lane past them and its longest. */
    static final int TRANSIT_BEAT = OrreryPlanetEntity.AIM_TICKS + 8;
    private static final double PAST = 5.0;
    private static final double LONGEST = 22.0;
    /** Perihelion: its tell, the lap the planets sweep, and the band's half width and radius bounds. */
    static final int PERI_TELL = 30;
    static final int PERI_LAP = 60;
    private static final double PERI_HALF = OrreryPlanetEntity.SWEEP_REACH;
    private static final double PERI_NEAREST = 5.0;
    private static final double PERI_FARTHEST = 9.5;
    /** How far it looks for its planets. */
    private static final double REACH = 64.0;

    private final GaleOrreryEntity orrery;
    /** The perihelion under way: ticks left of it (tell and lap), and its band's radius. */
    private int peri;
    private double periRadius;

    OrreryPlanets(GaleOrreryEntity orrery) {
        this.orrery = orrery;
    }

    /** Its loose planets, alive and in the sky. */
    List<OrreryPlanetEntity> all() {
        List<OrreryPlanetEntity> sky = orrery.level().getEntitiesOfClass(OrreryPlanetEntity.class,
                orrery.getBoundingBox().inflate(REACH), p -> p.isAlive() && p.circles(orrery));
        sky.sort(Comparator.comparingInt(Entity::getId)); // a steady order, so each keeps its place in a line-up
        return sky;
    }

    /** Whether any planet still circles it: while one does, it takes a fifth of the damage. */
    boolean any() {
        return !all().isEmpty();
    }

    /** The free planet nearest {@code at}, or null with none free. */
    @Nullable OrreryPlanetEntity free(Vec3 at) {
        OrreryPlanetEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (OrreryPlanetEntity p : all()) {
            double d = p.distanceToSqr(at);
            if (p.free() && d < nearest) {
                nearest = d;
                best = p;
            }
        }
        return best;
    }

    /** Whether a perihelion is under way: the Orrery holds still for it. */
    boolean busy() {
        return peri > 0;
    }

    void stop() {
        peri = 0;
    }

    /** Throws the free planet nearest {@code target} down a lane through them, unless none is free or no room. */
    boolean transit(ServerLevel level, LivingEntity target) {
        OrreryPlanetEntity planet = free(target.position());
        if (planet == null || orrery.revealing()) return false;
        if (!orrery.director().admit(target.getUUID(), level.getGameTime(), OrreryPlanetEntity.AIM_TICKS)) return false;
        planet.transit(target, orrery.course().groundY(), PAST, LONGEST);
        level.playSound(null, planet.getX(), planet.getY(), planet.getZ(), SoundEvents.BEACON_POWER_SELECT,
                SoundSource.HOSTILE, 2.0F, 0.7F);
        return true;
    }

    /** Marks a band round it through {@code target} and widens the planets' orbit into it, unless none is free. */
    boolean perihelion(ServerLevel level, LivingEntity target) {
        if (orrery.revealing() || free(orrery.position()) == null) return false;
        if (!orrery.director().admit(target.getUUID(), level.getGameTime(), PERI_TELL)) return false;
        Vec3 ground = orrery.course().ground();
        periRadius = Mth.clamp(Math.hypot(target.getX() - ground.x, target.getZ() - ground.z), PERI_NEAREST,
                PERI_FARTHEST);
        peri = PERI_TELL + PERI_LAP;
        orrery.turnTo(target.position());
        orrery.cue(GaleOrreryEntity.GUST_WINDUP_CUE); // the ring opens to fling them wide
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 3.0F, 1.4F);
        double radius = periRadius;
        double groundY = ground.y;
        orrery.windup(PERI_TELL, band(ground, 0.0F), () -> {
            for (OrreryPlanetEntity p : all()) {
                if (p.free()) p.widen(radius, groundY, PERI_LAP);
            }
            orrery.playSound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 3.0F, 0.6F);
        });
        return true;
    }

    /** Server, each tick of the fight: the band stays drawn while the planets sweep it. */
    void tick(ServerLevel level) {
        if (peri <= 0) return;
        if (--peri < PERI_LAP && peri % 4 == 0) band(orrery.course().ground(), 0.0F).draw(level, 1.0);
    }

    private GroundArc band(Vec3 ground, float yaw) {
        return new GroundArc(ground, yaw, periRadius - PERI_HALF, periRadius + PERI_HALF, 180.0, FX.get("tell"));
    }

    /** Lines its free planets up along {@code dir} from {@code from}, the tell of its great strike; their count. */
    int align(Vec3 from, Vec3 dir) {
        int n = 0;
        for (OrreryPlanetEntity p : all()) {
            if (!p.free() && !p.aligned()) continue;
            p.align(from.add(dir.scale(3.0 + 2.5 * n)));
            n++;
        }
        return n;
    }

    /** Back into orbit after the strike. */
    void release() {
        for (OrreryPlanetEntity p : all()) p.release();
    }

    /** Its death: the next planet still in the sky drops out of it; false with none left. */
    boolean fallOne() {
        for (OrreryPlanetEntity p : all()) {
            if (!p.falling()) {
                p.fall();
                return true;
            }
        }
        return false;
    }
}
