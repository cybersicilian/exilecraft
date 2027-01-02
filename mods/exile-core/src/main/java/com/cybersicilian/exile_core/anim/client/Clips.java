package com.cybersicilian.exile_core.anim.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Bedrock body clips under {@code assets/punchy_moves/animations/exile/}, read by the game itself so bodies Punchy!
 * Moves doesn't draw (townsfolk, {@link WorkPose}) play the very clips the player does (docs/animation.md).
 *
 * <p>It reads what our clips use: {@code animation_length}, and per bone {@code rotation} and {@code position} keyed by
 * time, each key a plain {@code [x, y, z]} or an object with {@code post}/{@code vector} (and {@code pre}, ignored).
 * Keys between are eased in and out (Moves' {@code catmullrom} reads much the same at work-clip speeds); Molang strings
 * read as zero. Clips are named by their key in {@code animations}, as Moves names them; a later file wins.
 */
public final class Clips extends SimplePreparableReloadListener<Map<String, Clips.Clip>> {
    private static final Logger LOG = LoggerFactory.getLogger("exile_core/clips");
    private static final String NAMESPACE = "punchy_moves";
    private static final String ROOT = "animations/exile";

    private static volatile Map<String, Clip> clips = Map.of();

    /** One bone's channel: times in seconds to {x, y, z}. */
    public record Channel(float[] times, float[][] values) {
        /** The value at {@code t} seconds, eased between keys and held at either end. */
        public void sample(float t, float[] out) {
            int n = times.length;
            if (n == 0) return;
            if (t <= times[0] || n == 1) {
                copy(values[0], out);
                return;
            }
            if (t >= times[n - 1]) {
                copy(values[n - 1], out);
                return;
            }
            int i = 1;
            while (times[i] < t) i++;
            float span = times[i] - times[i - 1];
            float f = span <= 0 ? 1 : (t - times[i - 1]) / span;
            f = f * f * (3 - 2 * f);   // smoothstep: each blow eases in and lands
            for (int k = 0; k < 3; k++) out[k] = values[i - 1][k] + (values[i][k] - values[i - 1][k]) * f;
        }

        private static void copy(float[] v, float[] out) {
            System.arraycopy(v, 0, out, 0, 3);
        }
    }

    /** A bone's rotation (degrees) and position (pixels); either may be null. */
    public record Bone(Channel rotation, Channel position) {}

    /** A clip: its length in seconds and its bones by lower-case name. */
    public record Clip(float length, boolean loop, Map<String, Bone> bones) {}

    /** The clip of that name, or null. */
    public static Clip get(String name) {
        return clips.get(name);
    }

    @Override
    protected Map<String, Clip> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<String, Clip> out = new HashMap<>();
        // path order, as Moves reads them, so a later file's clip of the same name wins there and here alike
        var found = new TreeMap<ResourceLocation, net.minecraft.server.packs.resources.Resource>(
                manager.listResources(ROOT, rl -> rl.getNamespace().equals(NAMESPACE) && rl.getPath().endsWith(".json")));
        for (var entry : found.entrySet()) {
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                if (!root.has("animations")) continue;
                for (var clip : root.getAsJsonObject("animations").entrySet()) {
                    out.put(clip.getKey(), clip(clip.getValue().getAsJsonObject()));
                }
            } catch (Exception e) {
                LOG.warn("Skipping clip file {}: {}", entry.getKey(), e.toString());
            }
        }
        return out;
    }

    @Override
    protected void apply(Map<String, Clip> prepared, ResourceManager manager, ProfilerFiller profiler) {
        ToolParts.clear();
        clips = Map.copyOf(prepared);
    }

    static Clip clip(JsonObject o) {
        float length = o.has("animation_length") ? o.get("animation_length").getAsFloat() : 1f;
        boolean loop = o.has("loop") && o.get("loop").isJsonPrimitive() && o.get("loop").getAsJsonPrimitive().isBoolean()
                && o.get("loop").getAsBoolean();
        Map<String, Bone> bones = new HashMap<>();
        if (o.has("bones")) {
            for (var b : o.getAsJsonObject("bones").entrySet()) {
                JsonObject bone = b.getValue().getAsJsonObject();
                bones.put(b.getKey().toLowerCase(java.util.Locale.ROOT),
                        new Bone(channel(bone.get("rotation")), channel(bone.get("position"))));
            }
        }
        return new Clip(length, loop, Map.copyOf(bones));
    }

    static Channel channel(JsonElement e) {
        if (e == null || e.isJsonNull()) return null;
        if (e.isJsonArray()) return new Channel(new float[] {0}, new float[][] {vec(e)});
        TreeMap<Float, float[]> keys = new TreeMap<>();
        for (var k : e.getAsJsonObject().entrySet()) keys.put(Float.parseFloat(k.getKey()), vec(k.getValue()));
        float[] times = new float[keys.size()];
        float[][] values = new float[keys.size()][];
        int i = 0;
        for (var k : keys.entrySet()) {
            times[i] = k.getKey();
            values[i++] = k.getValue();
        }
        return new Channel(times, values);
    }

    static float[] vec(JsonElement e) {
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            e = o.has("post") ? o.get("post") : o.has("vector") ? o.get("vector") : o.get("pre");
        }
        float[] v = new float[3];
        if (e == null) return v;
        if (e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();
            for (int k = 0; k < 3 && k < a.size(); k++) v[k] = number(a.get(k));
        } else {
            float s = number(e);
            v[0] = v[1] = v[2] = s;
        }
        return v;
    }

    private static float number(JsonElement e) {
        return e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsFloat() : 0f;
    }
}
