package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.GroundTell;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The tells of Kaplan's Hand, his Clamp and the Pit's gaps (#1942). His Axe winds up through {@code FrontierBoss.windup},
 * which holds his ground and his facing until the blow lands; the other actors work while he strides and turns, so
 * their tells are kept here instead: each is drawn on the deck every third tick, as a wind-up's mark is, and lands
 * when its ticks run out. A landing may start another tell (a coal's flight after the vent's cough).
 */
final class KaplanTells {
    private static final class Tell {
        int ticks;
        final int total;
        final @Nullable GroundTell mark;
        final Runnable land;

        Tell(int ticks, @Nullable GroundTell mark, Runnable land) {
            this.ticks = this.total = Math.max(1, ticks);
            this.mark = mark;
            this.land = land;
        }
    }

    private final List<Tell> tells = new ArrayList<>();

    /** Shows {@code mark} for {@code ticks}, then runs {@code land}. */
    void add(int ticks, @Nullable GroundTell mark, Runnable land) {
        tells.add(new Tell(ticks, mark, land));
    }

    int size() {
        return tells.size();
    }

    void clear() {
        tells.clear();
    }

    void tick(ServerLevel level) {
        if (tells.isEmpty()) return;
        List<Tell> ready = new ArrayList<>();
        for (Tell t : List.copyOf(tells)) {
            if (t.mark != null && t.ticks % 3 == 0) t.mark.draw(level, 1.0 - (double) t.ticks / t.total);
            if (--t.ticks <= 0) ready.add(t);
        }
        tells.removeAll(ready);
        for (Tell t : ready) t.land.run();
    }

    // ---- shapes the shared marks don't draw ----

    /** Several marks as one tell. */
    static GroundTell all(GroundTell... marks) {
        return (level, progress) -> {
            for (GroundTell m : marks) m.draw(level, progress);
        };
    }

    /**
     * A rectangle on the deck ({@code halfX} by {@code halfZ} about {@code at}): its edge, and a fill that thickens as
     * it lands. A foot's print, the Palm's shadow, a gap's edge strip.
     */
    static GroundTell rect(Vec3 at, double halfX, double halfZ, ParticleOptions particle) {
        return (level, progress) -> {
            for (double dx = -halfX; dx <= halfX + 1.0E-6; dx += 1.0) {
                for (double dz = -halfZ; dz <= halfZ + 1.0E-6; dz += 1.0) {
                    boolean edge = Math.abs(dx) > halfX - 1.0 || Math.abs(dz) > halfZ - 1.0;
                    if (!edge && level.getRandom().nextDouble() > 0.1 + progress * 0.5) continue;
                    level.sendParticles(particle, at.x + dx, at.y + 0.15, at.z + dz, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        };
    }

    /** A disc of shadow of {@code radius} about {@code at}, darkening as it lands (the Grab). */
    static GroundTell disc(Vec3 at, double radius, ParticleOptions particle) {
        return (level, progress) -> {
            int points = (int) (radius * radius * (2.0 + progress * 6.0));
            for (int i = 0; i < points; i++) {
                double a = level.getRandom().nextDouble() * Math.PI * 2.0, r = radius * Math.sqrt(level.getRandom().nextDouble());
                level.sendParticles(particle, at.x + Math.cos(a) * r, at.y + 0.15, at.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
            }
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12.0;
                level.sendParticles(particle, at.x + Math.cos(a) * radius, at.y + 0.15, at.z + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0);
            }
        };
    }
}
