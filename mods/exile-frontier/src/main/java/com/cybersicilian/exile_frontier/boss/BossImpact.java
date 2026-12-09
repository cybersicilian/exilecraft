package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.ParticleLook;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The weight of a boss's blows (Ian, 2026-12-03: fights that don't feel flat): a camera shake for everyone near where a
 * blow lands, and a hit-stop when a heavy one connects. Both are told to the clients ({@link ImpactNet}) and drawn by
 * {@code client/ImpactClient}, which scales them by the player's Screen Effect Scale and Damage Tilt settings and by
 * Exile Core's Bravery, as the pack's other shakes are. Server side only.
 */
public final class BossImpact {
    /** How long a hit-stop may hold a boss, ticks. */
    private static final int MOST_STOP = 8;
    /** Players this near a boss see its hit-stops. */
    private static final double SEEN = 128.0;
    /** Inside this share of a shake's radius it is felt at full strength; it fades smoothly to nothing at the edge. */
    private static final double CORE = 0.25;

    private BossImpact() {
    }

    /**
     * A blow lands at {@code at}: players within {@code radius} feel a camera shake of {@code strength} (0..1; 1 = the
     * biggest slam in the game) fading over {@code ticks}, weaker with distance. Server side; sent to the clients.
     */
    public static void shake(ServerLevel level, Vec3 at, double radius, float strength, int ticks) {
        if (radius <= 0.0 || strength <= 0.0F || ticks <= 0) return;
        float most = Math.min(strength, 1.0F);
        for (ServerPlayer p : level.players()) {
            double d = p.getEyePosition().distanceTo(at);
            if (d >= radius) continue;
            double k = Mth.clamp((radius - d) / (radius * (1.0 - CORE)), 0.0, 1.0);
            float felt = (float) (most * k * k * (3.0 - 2.0 * k)); // smoothstep: no edge where it cuts out
            if (felt > 0.01F) ToClient.send(p, new ImpactNet.Shake(felt, ticks));
        }
    }

    /**
     * A heavy blow connects: the boss's body and clip freeze for {@code ticks} (2..6) and the struck player's view
     * punches. The world and other players never freeze. {@code struck} may be null (a slam that hit ground). Server
     * side. Called again in the same moment (a blow that struck several), the freeze is the longest asked for, not
     * the sum, and each struck player's view punches.
     */
    public static void hitStop(FrontierBoss boss, @Nullable Entity struck, int ticks) {
        if (!(boss.level() instanceof ServerLevel level) || !boss.isAlive() || boss.revealing() || ticks <= 0) return;
        int held = Math.min(ticks, MOST_STOP);
        boss.stopFor(held);
        for (ServerPlayer p : level.players()) {
            if (p == struck || p.distanceToSqr(boss) < SEEN * SEEN) {
                ToClient.send(p, new ImpactNet.Stop(boss.getId(), held, p == struck));
            }
        }
    }

    /**
     * A burst of every particle in {@code set}'s own particles ({@code boss_particles/<set>.json}) through {@code box}:
     * {@code each} of a small one, one of a big one (a blast, a ring). Nothing for a set with none.
     */
    public static void burst(ServerLevel level, String set, AABB box, int each) {
        Vec3 c = box.getCenter();
        double sx = box.getXsize() / 3.0;
        double sy = box.getYsize() / 3.0;
        double sz = box.getZsize() / 3.0;
        BossParticles.Set own = BossParticles.of(set);
        String prefix = set + "/";
        for (Map.Entry<ResourceLocation, ParticleLook> e : BossParticles.looks().entrySet()) {
            String path = e.getKey().getPath();
            if (!path.startsWith(prefix)) continue;
            ParticleLook look = e.getValue();
            int n = look.far() || look.flat() ? 1 : each;
            level.sendParticles(own.get(path.substring(prefix.length())), c.x, c.y, c.z, n, sx, sy, sz, 0.08);
        }
    }
}
