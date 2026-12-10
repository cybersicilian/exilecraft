package com.cybersicilian.exile_frontier.boss.parts;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A model's body as it falls and lies, and how far each step of its wounded gaits carries it: the gait file
 * {@code tools/textures/gait.py} and {@code kneel.py} work out from the model and write beside it
 * ({@code assets/<ns>/gait/<model>.json}).
 *
 * <p>A fallen body is turned whole, here rather than in a clip, so it lies the same on every client and on the server's
 * hitboxes, under whatever its arms do: pitched forward about the model's origin ({@link #pitch}), raised by
 * {@code lift} so its lowest corner rests on the floor, and slid back by {@code shift} so the body lying down stays
 * centred over the entity, its knees skidding back as it goes over. Both are model pixels by whole degree of pitch.
 *
 * <p>The fall's beats, in ticks from the last leg's break ({@code gait.py}'s, which the clips are timed to): it sways on
 * its stumps till {@link #TEETER}, pitches over faster and faster (gravity) and hits the floor at {@link #IMPACT},
 * rebounds till {@link #SETTLE}, lies {@code downed} till {@link #RISE} and pushes itself up onto its arms by
 * {@link #RISEN}. Dead, it sinks flat over {@link #SINK}.
 */
public final class Fall {
    public static final int TEETER = 8, IMPACT = 24, SETTLE = 32, RISE = 92, RISEN = 112;
    /** The topple clip's length (1.8 s): it ends on the downed pose. */
    public static final int TOPPLE = 36;
    /** Ticks a body felled from standing (both legs at once) takes to drop onto its knees. */
    public static final int DROP = 4;
    /** Ticks a fallen body takes to sink flat once it dies. */
    public static final int SINK = 12;
    private static final Map<ResourceLocation, Optional<Fall>> CACHE = new ConcurrentHashMap<>();

    /** A gait's stride: its length in ticks, and how far it carries the body each tick of it (blocks, at scale 1). */
    public record Stride(int ticks, float[] travel) {
        /** Blocks it carries the body this game tick (its clip plays on the world clock, so they keep in step). */
        public float at(long gameTime) {
            return ticks <= 0 ? 0.0F : travel[(int) Math.floorMod(gameTime, (long) ticks)];
        }

        /** The longest run of ticks it carries the body nothing (round the loop): the wait between hauls or pushes. */
        public int pause() {
            int longest = 0, run = 0;
            for (int i = 0; i < 2 * ticks; i++) { // twice round, so a wait across the loop's seam counts whole
                run = travel[i % ticks] <= 1.0E-4F ? run + 1 : 0;
                longest = Math.max(longest, run);
            }
            return Math.min(longest, ticks);
        }

        /** Whether a haul (or a push) starts this tick: it carried nothing the tick before and carries the body now. */
        public boolean starts(long gameTime) {
            return at(gameTime) > 1.0E-4F && at(gameTime - 1) <= 1.0E-4F;
        }
    }

    private final float flat, propped;
    private final float[] lift, shift;
    /** The lying body's height and length, model pixels. */
    public final float heightPropped, length;
    private final @Nullable Stride crawl;
    private final Map<Limbs.Side, Stride> hobble;

    private Fall(float flat, float propped, float[] lift, float[] shift, float heightPropped, float length,
            @Nullable Stride crawl, Map<Limbs.Side, Stride> hobble) {
        this.flat = flat;
        this.propped = propped;
        this.lift = lift;
        this.shift = shift;
        this.heightPropped = heightPropped;
        this.length = length;
        this.crawl = crawl;
        this.hobble = hobble;
    }

    /** The gait file of model {@code id}, or null while it has none. */
    public static @Nullable Fall of(ResourceLocation id) {
        return CACHE.computeIfAbsent(id, Fall::load).orElse(null);
    }

    /** Whether the model can lie down: its file has the fall's tables (gait.py), not only a hobble (kneel.py). */
    public boolean lies() {
        return lift.length > 1;
    }

    /** The crawl's stride (two hauls, one an arm), or null. */
    public @Nullable Stride crawl() {
        return crawl;
    }

    /** The hobble's stride down on the {@code side} knee (pushing off the other foot), or null. */
    public @Nullable Stride hobble(Limbs.Side side) {
        return hobble.get(side);
    }

    /**
     * The pitch {@code t} ticks after its last leg broke (degrees forward); {@code dead} ticks after it died, or -1
     * while it lives.
     */
    public float pitch(float t, float dead) {
        float phi;
        if (t < TEETER) phi = -3.0F * Mth.sin(Mth.PI * t / TEETER); // it sways back on its stumps
        else if (t < IMPACT) {
            float u = (t - TEETER) / (IMPACT - TEETER);
            phi = flat * u * u; // over, faster and faster
        } else if (t < SETTLE) {
            float u = (t - IMPACT) / (SETTLE - IMPACT);
            phi = flat - 5.0F * Mth.sin(Mth.PI * u) * (1.0F - u); // the rebound off the floor
        } else if (t < RISE) phi = flat;
        else if (t < RISEN) {
            float u = (t - RISE) / (RISEN - RISE);
            phi = flat + (propped - flat) * u * u * (3.0F - 2.0F * u);
        } else phi = propped;
        if (dead >= 0) phi = Mth.lerp(Math.min(1.0F, dead / SINK), phi, flat); // its arms give out
        return phi;
    }

    /** Model pixels the body is raised at {@code deg} of pitch so it rests on the floor. */
    public float lift(float deg) {
        return table(lift, deg);
    }

    /** Model pixels the body is slid along z at {@code deg} of pitch so it stays centred lying down. */
    public float shift(float deg) {
        return table(shift, deg);
    }

    private static float table(float[] by, float deg) {
        if (by.length == 0) return 0.0F;
        float d = Mth.clamp(deg, 0.0F, by.length - 1);
        int i = Mth.floor(d);
        int j = Math.min(by.length - 1, i + 1);
        return Mth.lerp(d - i, by[i], by[j]);
    }

    /**
     * {@code v} (model blocks, GeckoLib's space: y up, front -z) as the body lying at {@code deg} puts it, raised by
     * only {@code drop} of the way from standing to its stumps (1 once it has dropped, below 1 for the ticks a body felled
     * from standing takes to come down onto its knees).
     */
    public Vec3 apply(Vec3 v, float deg, float drop) {
        float a = -deg * Mth.DEG_TO_RAD, c = Mth.cos(a), s = Mth.sin(a);
        double y = v.y * c - v.z * s, z = v.y * s + v.z * c;
        return new Vec3(v.x, y + raise(deg, drop) / 16.0, z + shift(deg) / 16.0);
    }

    /** Model pixels the body is raised at {@code deg}, {@code drop} of the way down onto its stumps. */
    public float raise(float deg, float drop) {
        return lift(deg) - (1.0F - drop) * lift(0.0F);
    }

    private static Optional<Fall> load(ResourceLocation id) {
        JsonObject json = BedrockRig.read(id.getNamespace(), "gait", id.getPath() + ".json");
        if (json == null) return Optional.empty();
        Map<Limbs.Side, Stride> hobble = new EnumMap<>(Limbs.Side.class);
        if (json.has("hobble")) {
            JsonObject sides = json.getAsJsonObject("hobble");
            for (Limbs.Side side : Limbs.Side.values()) {
                if (sides.has(side.name)) hobble.put(side, stride(sides.getAsJsonObject(side.name)));
            }
        }
        JsonObject height = json.has("height") ? json.getAsJsonObject("height") : new JsonObject();
        return Optional.of(new Fall(number(json, "flat", 80.0F), number(json, "propped", 64.0F), floats(json.get("lift")),
                floats(json.get("shift")), number(height, "propped", 24.0F), number(json, "length", 48.0F),
                json.has("crawl") ? stride(json.getAsJsonObject("crawl")) : null, hobble));
    }

    private static Stride stride(JsonObject json) {
        return new Stride(json.get("ticks").getAsInt(), floats(json.get("travel")));
    }

    private static float number(JsonObject json, String key, float otherwise) {
        return json.has(key) ? json.get(key).getAsFloat() : otherwise;
    }

    private static float[] floats(@Nullable JsonElement e) {
        if (e == null || !e.isJsonArray()) return new float[0];
        JsonArray a = e.getAsJsonArray();
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsFloat();
        return out;
    }
}
