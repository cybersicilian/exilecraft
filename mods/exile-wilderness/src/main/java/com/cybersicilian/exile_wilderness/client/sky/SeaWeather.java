package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.SeaPatch;
import com.cybersicilian.exile_wilderness.world.sky.SeaStorms;
import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The cloud sea's weather on the client (docs/welkin.md, "Storms over the cloud sea"): the patches the server sends
 * ({@link SeaStorms}), dark and swollen over a storm, and the lightning inside the storms below, a glow in the cloud
 * with its thunder after it, late by the distance. {@link #at} is what the deck's mesh asks of each point of the sea.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
final class SeaWeather {
    /** A flash's chance each tick in a storm that thunders: about one in four seconds. */
    private static final float FLASH_CHANCE = 0.0125f;
    private static final int FLASH_TICKS = 8;
    /** Blocks of cloud a flash lights. */
    private static final double FLASH_RADIUS = 72;
    /** Blocks sound carries in a tick. */
    private static final double SOUND_SPEED = 17;

    private record Flash(double x, double z, long start, float power) {
    }

    private record Rumble(double x, double z, long at, float volume) {
    }

    private static final List<Flash> FLASHES = new ArrayList<>();
    private static final List<Rumble> RUMBLES = new ArrayList<>();
    private static List<SeaPatch> patches = List.of();
    private static float now;

    private SeaWeather() {
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || !Welkin.is(level)) {
            SeaStorms.clear();
            FLASHES.clear();
            RUMBLES.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        long t = level.getGameTime();
        FLASHES.removeIf(f -> t - f.start() > FLASH_TICKS);
        RandomSource random = level.random;
        Vec3 eye = mc.player.getEyePosition();
        for (SeaPatch p : SeaStorms.shown()) {
            if (!p.flashes() || random.nextFloat() >= FLASH_CHANCE) {
                continue;
            }
            double a = random.nextDouble() * Math.PI * 2, d = Math.sqrt(random.nextDouble()) * p.radius() * 0.8;
            double x = p.x() + Math.cos(a) * d, z = p.z() + Math.sin(a) * d;
            FLASHES.add(new Flash(x, z, t, 0.6f + random.nextFloat() * 0.4f));
            double far = Math.sqrt(sq(x - eye.x) + sq(z - eye.z) + sq(Welkin.SEA_TOP - eye.y));
            RUMBLES.add(new Rumble(x, z, t + (long) (far / SOUND_SPEED), (float) Math.max(0.15, 0.8 * (1 - far / 1024))));
        }
        for (Iterator<Rumble> it = RUMBLES.iterator(); it.hasNext(); ) {
            Rumble r = it.next();
            if (r.at() > t) {
                continue;
            }
            it.remove();
            // Heard from its bearing, near enough to carry, and low: thunder comes up muffled through the cloud.
            Vec3 dir = new Vec3(r.x() - eye.x, Welkin.SEA_TOP - eye.y, r.z() - eye.z).normalize().scale(12);
            level.playLocalSound(eye.x + dir.x, eye.y + dir.y, eye.z + dir.z, SoundEvents.LIGHTNING_BOLT_THUNDER,
                    SoundSource.WEATHER, r.volume(), 0.5f + random.nextFloat() * 0.2f, false);
        }
    }

    /** Whether lightning is lit in the sea: its flicker changes within a tick, so the sea is redrawn every frame. */
    static boolean flashing() {
        return !FLASHES.isEmpty();
    }

    /** Ready for one frame of the sea: the patches and the flashes' time as of now. */
    static void frame(ClientLevel level, float partialTick) {
        patches = SeaStorms.shown();
        now = level.getGameTime() + partialTick;
    }

    /**
     * What the weather does to the sea's top at (x, z), into {@code out}: how dark (0 to 1), how lit by a flash (0 to
     * 1), and how many blocks it swells.
     */
    static void at(double x, double z, float[] out) {
        float dark = 0, rise = 0, glow = 0;
        for (SeaPatch p : patches) {
            double d = Math.sqrt(sq(x - p.x()) + sq(z - p.z())) / p.radius();
            if (d >= 1.1) {
                continue;
            }
            float k = (float) (1 - smooth((d - 0.5) / 0.6)) * billow(x, z);
            dark = Math.max(dark, p.dark() * k);
            rise = Math.max(rise, p.rise() * k);
        }
        for (Flash f : FLASHES) {
            double d = Math.sqrt(sq(x - f.x()) + sq(z - f.z())) / FLASH_RADIUS;
            if (d < 1) {
                glow = Math.max(glow, f.power() * flicker(now - f.start()) * (float) (1 - smooth(d)));
            }
        }
        out[0] = dark;
        out[1] = glow;
        out[2] = rise;
    }

    /** Lightning's flicker: a bright stroke, a dip, a second stroke, a fading glow. */
    private static float flicker(float t) {
        if (t < 0) {
            return 0;
        }
        if (t < 2) {
            return 1;
        }
        if (t < 3.5f) {
            return 0.25f;
        }
        if (t < 5.5f) {
            return 0.8f;
        }
        return Math.max(0, 1 - (t - 5.5f) / 2.5f) * 0.4f;
    }

    /** Uneven edges, so a storm reads as cloud and not a disc. */
    private static float billow(double x, double z) {
        return (float) (0.82 + 0.18 * Math.sin(x * 0.043 + z * 0.029) * Math.sin(z * 0.051 - x * 0.017));
    }

    private static double smooth(double t) {
        double c = Math.clamp(t, 0.0, 1.0);
        return c * c * (3 - 2 * c);
    }

    private static double sq(double v) {
        return v * v;
    }
}
