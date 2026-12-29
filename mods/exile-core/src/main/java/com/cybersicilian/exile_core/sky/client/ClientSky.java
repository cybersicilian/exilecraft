package com.cybersicilian.exile_core.sky.client;

import com.cybersicilian.exile.rules.sky.Dir;
import com.cybersicilian.exile.rules.sky.Rotation;
import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.geo.GeoFrames;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * The sky the camera sees (docs/sky.md): the sun, moon and stars over where it stands on the globe, worked out once
 * per tick and place. Every sky colour, light level and star the client draws reads its time of day through
 * {@code Level.getTimeOfDay}, and the renderer turns the sky by its frame ({@code mixin.sky.LevelRendererSkyMixin}).
 *
 * <p>A {@link Hold} (a biome's eternal dusk) turns the whole sky up or down the sun's vertical circle for the camera
 * only ({@link Sky#held}); the server's day goes on. In a world off the globe the sky is vanilla's, held the same way.
 */
public final class ClientSky {
    /** Optional client-side occultation. Defaults to the ordinary sky without a story provider. */
    public static java.util.function.BooleanSupplier moonHidden = () -> false;
    /** A place that holds the sun at one height while the camera is in it. */
    public interface Hold {
        /** How far (0 to 1, already eased) the sky is held this frame; 0 leaves it. */
        double blend(float partialTick);

        /** The sun's altitude to hold, in degrees. */
        double altitude();
    }

    private static final List<Hold> HOLDS = new CopyOnWriteArrayList<>();
    private static @Nullable Level level;
    private static long dayTime;
    private static double dayOfYear, blend;
    private static int cx, cz, frames;
    private static Sky.@Nullable View view;

    private ClientSky() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            level = null;
            view = null;
        });
        LocalSky.installClient(l -> {
            Sky.View v = view(l);
            return v == null ? Double.NaN : v.timeOfDay();
        }, () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? null : view(mc.level);
        });
    }

    public static void hold(Hold hold) {
        HOLDS.add(hold);
    }

    /**
     * The camera's sky in a level, or null where the client keeps vanilla's: off the render thread, in a dimension
     * that doesn't draw the overworld's sky, or off the globe with nothing held.
     */
    public static Sky.@Nullable View view(Level in) {
        Minecraft mc = Minecraft.getInstance();
        if (in != mc.level || !RenderSystem.isOnRenderThread() || !LocalSky.drawsOverworldSky(in)) return null;
        Vec3 at = camera(mc);
        if (at == null) return null;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        double held = 0;
        Hold holding = null;
        for (Hold h : HOLDS) {
            double b = h.blend(partial);
            if (b > held) {
                held = b;
                holding = h;
            }
        }
        long time = in.getDayTime();
        double doy = LocalSky.dayOfYear(in);
        int x = (int) Math.floor(at.x) >> 4, z = (int) Math.floor(at.z) >> 4, f = GeoFrames.version();
        if (in == level && time == dayTime && doy == dayOfYear && x == cx && z == cz && f == frames && held == blend) {
            return view;
        }
        level = in;
        dayTime = time;
        dayOfYear = doy;
        cx = x;
        cz = z;
        frames = f;
        blend = held;
        Geo.Frame frame = LocalSky.frame(in);
        Sky.View v;
        if (frame != null) {
            Geo.Position p = Geo.at(frame, (x << 4) + 8, at.y, (z << 4) + 8);
            v = Sky.view(LocalSky.moment(in, time), p.latitude(), p.longitude());
        } else {
            v = holding == null ? null : Sky.vanillaView(time);
        }
        if (v != null && holding != null) v = Sky.held(v, holding.altitude(), held);
        view = v;
        return v;
    }

    private static @Nullable Vec3 camera(Minecraft mc) {
        Camera camera = mc.gameRenderer.getMainCamera();
        if (camera.isInitialized()) return camera.getPosition();
        Entity e = mc.getCameraEntity();
        return e == null ? null : e.position();
    }

    // ---- for the renderer ----

    public static Quaternionf quaternion(Rotation r) {
        return LocalSky.quaternion(r);
    }

    /**
     * The moon's quad, in sky-frame axes: vanilla draws it at the sky's -y; this turns it to the moon's real place and
     * spins it so its lit limb (on the texture's left while waning, its right while waxing) faces the sun.
     */
    public static Matrix4f moonInSky(Sky.View v, int phase) {
        Dir m = v.moon().unit(), s = v.sun();
        Dir toward = s.plus(m.scale(-s.dot(m)));
        if (toward.length() < 1e-6) toward = v.sky().apply(1, 0, 0).plus(m.scale(-v.sky().apply(1, 0, 0).dot(m)));
        Dir x = toward.unit();
        if (phase > 4) x = x.scale(-1);
        Dir y = m.scale(-1);
        Rotation world = Rotation.columns(x, y, x.cross(y));
        return new Matrix4f().rotation(quaternion(v.sky().transposed().times(world)));
    }

    /** Radians to turn the sunrise fan about +y so it opens under the sun (vanilla draws it at -x). */
    public static float fanTurn(Sky.View v) {
        Dir h = v.sun().horizontal();
        return (float) Math.atan2(h.z(), -h.x());
    }
}
