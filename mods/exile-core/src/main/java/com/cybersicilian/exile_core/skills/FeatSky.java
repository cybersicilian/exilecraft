package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.sky.CelestialEvents;
import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

final class FeatSky {
    private FeatSky() {}
    static Sky.View view(ServerPlayer p, int ahead) {
        var level = p.serverLevel();
        if (!LocalSky.drawsOverworldSky(level))
            return null;
        var frame = LocalSky.frame(level);
        long time = level.getDayTime() + ahead;
        if (frame == null)
            return Sky.vanillaView(time);
        var pos = Geo.at(frame, p.getBlockX(), 0, p.getBlockZ());
        return Sky.view(LocalSky.CALIBRATION, time, LocalSky.dayOfYear(level) + ahead / 24000., pos.latitude(),
                pos.longitude());
    }
    static void birth(ServerPlayer p) {
        var d = state(p);
        if (d.contains("starY"))
            return;
        var sky = view(p, 0);
        if (sky == null)
            return;
        if (pin(p, "birth") == null)
            pin(p, "birth", p.blockPosition());
        // The zenith expressed in the rotating star frame is row two of its orthonormal matrix.
        d.putDouble("starX", sky.sky().m10());
        d.putDouble("starY", sky.sky().m11());
        d.putDouble("starZ", sky.sky().m12());
    }
    static boolean star(PerkAction c) {
        var p = c.p;
        birth(p);
        if (!state(p).contains("starY")) return false;
        var sky = view(p, 0);
        if (sky == null || pin(p, "birth") == null
                || com.cybersicilian.exile_core.world.weather.Sky.rainingNear(c.l, c.b))
            return false;
        var d = state(p);
        var dir = sky.sky().apply(d.getDouble("starX"), d.getDouble("starY"), d.getDouble("starZ"));
        if (dir.y() <= 0)
            return c.say("Below the horizon");
        var at = p.getEyePosition().add(dir.x() * 24, dir.y() * 24, dir.z() * 24);
        c.l.sendParticles(
                p, net.minecraft.core.particles.ParticleTypes.END_ROD, true, at.x, at.y, at.z, 8, .06, .06, .06, .002);
        return guide(p, pin(p, "birth"));
    }
    static boolean eclipse(ServerPlayer p, int ahead) {
        var sky = view(p, ahead);
        return sky != null && CelestialEvents.obscured(sky.sun(), sky.moon()) > 0;
    }
    static void glare(ServerPlayer p) {
        if (p.tickCount % 10 != 0 || p.getXRot() >= 0 || p.isCreative() || p.isSpectator() || feat(p, "eclipse_eye") || feat(p, "undazzled")
                || !p.level().canSeeSky(p.blockPosition()))
            return;
        var sky = view(p, 0);
        if (sky == null || CelestialEvents.obscured(sky.sun(), sky.moon()) == 0)
            return;
        var sun = sky.sun();
        if (p.getLookAngle().dot(new Vec3(sun.x(), sun.y(), sun.z())) > Math.cos(CelestialEvents.SUN_RADIUS))
            fx(p, MobEffects.BLINDNESS, 40);
    }

    // A primary rainbow is a cone around the antisolar direction. Find both limbs
    // against loaded terrain and project the bands only for the observer.
    static void rainbow(ServerPlayer p) {
        var sky = view(p, 0);
        if (sky == null || sky.sun().y() <= 0 || sky.sun().y() >= Math.sin(Math.toRadians(42)))
            return;
        var sun = sky.sun();
        Vec3 axis = new Vec3(-sun.x(), -sun.y(), -sun.z());
        Vec3 right = axis.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(axis);
        var level = p.serverLevel();
        BlockPos best = null;
        int[] colours = {0xdd4141, 0xff9633, 0xffe26c, 0x4abe6f, 0x428cdb, 0x905fde};
        for (int side : new int[] {-1, 1}) {
        arc:
            for (int i = 0; i <= 24; ++i) {
                double turn = side * i * Math.PI / 48;
                Vec3 radial = right.scale(Math.sin(turn)).add(up.scale(Math.cos(turn)));
                for (int k = 0; k < colours.length; ++k) {
                    double radius = Math.toRadians(42 - k * .4);
                    Vec3 at = p.getEyePosition()
                                      .add(axis.scale(32 * Math.cos(radius)))
                                      .add(radial.scale(32 * Math.sin(radius)));
                    BlockPos b = BlockPos.containing(at);
                    if (!level.hasChunkAt(b))
                        break;
                    if (at.y <= surface(level, b)) {
                        if (i > 0 && k == 0
                                && (best == null || b.distSqr(p.blockPosition()) < best.distSqr(p.blockPosition())))
                            best = b.atY(surface(level, b));
                        if (k == 0)
                            break arc;
                        break;
                    }
                    int rgb = colours[k];
                    var colour = new Vector3f((rgb >> 16) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
                    level.sendParticles(
                            p, new DustParticleOptions(colour, 1.6f), true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                }
            }
        }
        if (best != null) {
            pin(p, "rainbowEnd", best);
            start(p, "rainbowTrail", 2400);
            guide(p, best);
        }
    }
}
