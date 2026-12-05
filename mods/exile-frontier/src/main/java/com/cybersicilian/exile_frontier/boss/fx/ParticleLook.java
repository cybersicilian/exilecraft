package com.cybersicilian.exile_frontier.boss.fx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import net.minecraft.util.Mth;

/**
 * How one of a boss's own particles moves and looks: a particle in {@code boss_particles/<boss>.json}, read once at
 * startup by {@link BossParticles} and drawn by the client's {@code BossParticle}. Lifetimes are ticks; sizes, gravity
 * and jitter are blocks (gravity in blocks a tick each tick, negative to rise); {@code scale}, {@code alpha} and
 * {@code tint} are stops spread evenly over the particle's life. {@code tools/textures/boss_particles.py} checks the
 * same fields.
 *
 * @param frames   sprites in its set ({@code textures/particle/<boss>/<name>_<i>.png})
 * @param pick     which frame shows: by age (first to last over its life), one at random, or a new one every tick
 * @param friction what is left of its speed each tick
 * @param jitter   random speed added each tick, a crackle
 * @param popSide  random sideways speed it is born with, either way ({@code "pop": [side, up]}), as a spat ember
 * @param popUp    most random upward speed it is born with
 * @param spin     turns a tick, either way at random
 * @param glow     drawn at full brightness, as lit
 * @param collide  stops on blocks
 * @param flat     lies on the ground plane instead of facing the camera (a shock ring)
 * @param far      seen past vanilla's particle distance and at the decreased-particles setting
 */
public record ParticleLook(int frames, Pick pick, int lifeMin, int lifeMax, float sizeMin, float sizeMax,
        Stops scale, Stops alpha, Tint tint, float gravity, float friction, float jitter, float popSide, float popUp,
        float spin, boolean glow, boolean collide, boolean flat, boolean far) {

    /** Which sprite a particle shows. */
    public enum Pick { AGE, RANDOM, FLICKER }

    /** Values spread evenly over a life, eased linearly between; none is 1 throughout. */
    public record Stops(float[] values) {
        static final Stops ONE = new Stops(new float[0]);

        public float at(float t) {
            if (values.length == 0) return 1.0F;
            if (values.length == 1) return values[0];
            float x = Mth.clamp(t, 0.0F, 1.0F) * (values.length - 1);
            int i = Math.min((int) x, values.length - 2);
            return Mth.lerp(x - i, values[i], values[i + 1]);
        }
    }

    /** Colours spread evenly over a life, multiplied on the sprite; none leaves it as drawn. */
    public record Tint(int[] colours) {
        static final Tint NONE = new Tint(new int[0]);

        /** The tint at t as red, green and blue, 0 to 1. */
        public float[] at(float t) {
            if (colours.length == 0) return new float[] {1.0F, 1.0F, 1.0F};
            float x = Mth.clamp(t, 0.0F, 1.0F) * (colours.length - 1);
            int i = Math.min((int) x, Math.max(colours.length - 2, 0));
            int a = colours[i];
            int b = colours[Math.min(i + 1, colours.length - 1)];
            float f = x - i;
            return new float[] {channel(a, b, 16, f), channel(a, b, 8, f), channel(a, b, 0, f)};
        }

        private static float channel(int a, int b, int shift, float f) {
            return Mth.lerp(f, (a >> shift & 0xFF) / 255.0F, (b >> shift & 0xFF) / 255.0F);
        }
    }

    public int life(float roll) {
        return lifeMin + Math.round(roll * (lifeMax - lifeMin));
    }

    public float size(float roll) {
        return Mth.lerp(roll, sizeMin, sizeMax);
    }

    /** One particle of a set, as its file gives it; a missing field takes its quiet default. */
    static ParticleLook read(JsonObject p) {
        int[] life = pair(p, "life", 20, 20);
        JsonArray size = p.has("size") ? p.getAsJsonArray("size") : null;
        JsonArray pop = p.has("pop") ? p.getAsJsonArray("pop") : null;
        return new ParticleLook(
                p.has("frames") ? p.get("frames").getAsInt() : 1,
                Pick.valueOf((p.has("pick") ? p.get("pick").getAsString() : "age").toUpperCase(Locale.ROOT)),
                life[0], life[1],
                size == null ? 0.1F : size.get(0).getAsFloat(), size == null ? 0.1F : size.get(1).getAsFloat(),
                stops(p, "scale"), stops(p, "alpha"), tint(p),
                number(p, "gravity", 0.0F), number(p, "friction", 0.96F), number(p, "jitter", 0.0F),
                pop == null ? 0.0F : pop.get(0).getAsFloat(), pop == null ? 0.0F : pop.get(1).getAsFloat(),
                number(p, "spin", 0.0F), flag(p, "glow"), flag(p, "collide"), flag(p, "flat"), flag(p, "far"));
    }

    private static int[] pair(JsonObject p, String key, int least, int most) {
        if (!p.has(key)) return new int[] {least, most};
        JsonArray a = p.getAsJsonArray(key);
        return new int[] {a.get(0).getAsInt(), a.get(1).getAsInt()};
    }

    private static Stops stops(JsonObject p, String key) {
        if (!p.has(key)) return Stops.ONE;
        JsonArray a = p.getAsJsonArray(key);
        float[] v = new float[a.size()];
        for (int i = 0; i < v.length; i++) v[i] = a.get(i).getAsFloat();
        return new Stops(v);
    }

    private static Tint tint(JsonObject p) {
        if (!p.has("tint")) return Tint.NONE;
        JsonArray a = p.getAsJsonArray("tint");
        int[] c = new int[a.size()];
        int i = 0;
        for (JsonElement e : a) c[i++] = Integer.parseInt(e.getAsString(), 16);
        return new Tint(c);
    }

    private static float number(JsonObject p, String key, float otherwise) {
        return p.has(key) ? p.get(key).getAsFloat() : otherwise;
    }

    private static boolean flag(JsonObject p, String key) {
        return p.has(key) && p.get(key).getAsBoolean();
    }
}
