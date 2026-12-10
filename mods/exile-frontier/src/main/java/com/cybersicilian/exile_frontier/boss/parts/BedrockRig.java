package com.cybersicilian.exile_frontier.boss.parts;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.saksolm.monsterexpansion.entity.animations.hitbox.AnimationChannel;
import net.saksolm.monsterexpansion.entity.animations.hitbox.AnimationDefinition;
import net.saksolm.monsterexpansion.entity.animations.hitbox.AnimationPlayer;
import net.saksolm.monsterexpansion.entity.animations.hitbox.Keyframe;
import net.saksolm.monsterexpansion.entity.animations.hitbox.KeyframeAnimations;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * A GeckoLib (Bedrock) model's skeleton and clips, read on the server so part hitboxes follow the poses the client
 * draws: the same {@code geo/entity/<name>.geo.json} and {@code animations/entity/<name>.animation.json} GeckoLib
 * loads, fed to Monster Expansion's server {@link AnimationPlayer}.
 *
 * <p>That player works in GeckoLib's own space: Bedrock's x turned (so +x is the model's right), y up, the front at
 * -z, blocks for offsets and pixels for animated positions. A bone's offset is its pivot less its parent's; rest and
 * keyed rotations are Bedrock's degrees as they stand (the player turns x and y itself); keyed positions turn x. Molang
 * values read as 0 (they are the small idle wobbles, which a hitbox doesn't need) and every key is linear.
 */
public final class BedrockRig {
    /** A bone: its parent, pivot (Bedrock pixels) and rest rotation (degrees). */
    public record Bone(String name, @Nullable String parent, Vec3 pivot, Vec3 rotation) {}

    /** What every centre marker's name ends with: {@code maul#centre} sits at the middle of the maul's boxes. */
    public static final String CENTRE = "#centre";

    private static final Map<ResourceLocation, Optional<BedrockRig>> CACHE = new ConcurrentHashMap<>();

    private final Map<String, Bone> bones;
    private final Map<String, AABB> own;
    private final Map<String, AnimationDefinition> clips;

    private BedrockRig(Map<String, Bone> bones, Map<String, AABB> own, Map<String, AnimationDefinition> clips) {
        this.bones = bones;
        this.own = own;
        this.clips = clips;
    }

    /** The rig of model {@code id} ({@code exile_frontier:slag_regent}), or null while its files aren't shipped. */
    public static @Nullable BedrockRig get(ResourceLocation id) {
        return CACHE.computeIfAbsent(id, BedrockRig::load).orElse(null);
    }

    public boolean has(String bone) {
        return bones.containsKey(bone);
    }

    public Set<String> clipNames() {
        return clips.keySet();
    }

    /**
     * The box {@code bone}'s cubes and its descendants' fill, in Bedrock pixels, leaving out the subtrees of the bones in
     * {@code stop} (other hitboxes' bones); null when there are none.
     */
    public @Nullable AABB bounds(String bone, Set<String> stop) {
        AABB box = own.get(bone);
        for (Bone b : bones.values()) {
            if (bone.equals(b.parent()) && !stop.contains(b.name())) {
                AABB child = bounds(b.name(), stop);
                if (child != null) box = box == null ? child : box.minmax(child);
            }
        }
        return box;
    }

    /** Bone {@code name} (Bedrock pixels and degrees), or null when the model has none. */
    public @Nullable Bone bone(String name) {
        return bones.get(name);
    }

    /**
     * Each bone's own cubes as one box (Bedrock pixels), for every bone not in or under the bones in {@code stop}: the
     * body without its legs, cube by cube, so a corner is one the model really has ({@link Sag}).
     */
    public List<AABB> boxes(Set<String> stop) {
        List<AABB> out = new ArrayList<>();
        for (Map.Entry<String, AABB> e : own.entrySet()) {
            boolean under = false;
            for (Bone b = bones.get(e.getKey()); b != null && !under; b = b.parent() == null ? null : bones.get(b.parent())) {
                under = stop.contains(b.name());
            }
            if (!under) out.add(e.getValue());
        }
        return out;
    }

    /**
     * A fresh pose player with every clip registered under its short name ({@code maul_slam}) and a centre marker
     * ({@link #CENTRE}) under each bone in {@code centres}, at the middle of the given box (Bedrock pixels).
     */
    public AnimationPlayer player(Map<String, AABB> centres) {
        Map<String, String> parents = new HashMap<>();
        Map<String, Vec3> offsets = new HashMap<>();
        Map<String, Vec3> rotations = new HashMap<>();
        for (Bone b : bones.values()) {
            Bone up = b.parent() == null ? null : bones.get(b.parent());
            Vec3 from = up == null ? Vec3.ZERO : up.pivot();
            if (up != null) parents.put(b.name(), up.name());
            offsets.put(b.name(), space(b.pivot().subtract(from)).scale(1 / 16.0));
            rotations.put(b.name(), new Vec3(Math.toRadians(b.rotation().x), Math.toRadians(b.rotation().y),
                    Math.toRadians(b.rotation().z)));
        }
        centres.forEach((bone, box) -> {
            parents.put(bone + CENTRE, bone);
            offsets.put(bone + CENTRE, space(box.getCenter().subtract(bones.get(bone).pivot())).scale(1 / 16.0));
        });
        AnimationPlayer player = new AnimationPlayer(parents, offsets, rotations);
        clips.forEach(player::registerAnimation);
        return player;
    }

    /** Bedrock to the pose player's space: x turned. */
    private static Vec3 space(Vec3 v) {
        return new Vec3(-v.x, v.y, v.z);
    }

    private static Optional<BedrockRig> load(ResourceLocation id) {
        JsonObject geo = read(id.getNamespace(), "geo", "entity", id.getPath() + ".geo.json");
        if (geo == null) {
            ExileFrontier.LOG.warn("Boss parts: no model {} shipped yet, so it has no part hitboxes", id);
            return Optional.empty();
        }
        try {
            Map<String, Bone> bones = new LinkedHashMap<>();
            Map<String, AABB> own = new HashMap<>();
            JsonObject geometry = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            for (JsonElement e : geometry.getAsJsonArray("bones")) {
                JsonObject b = e.getAsJsonObject();
                String name = b.get("name").getAsString();
                String parent = b.has("parent") ? b.get("parent").getAsString() : null;
                bones.put(name, new Bone(name, parent, vec(b.get("pivot")), vec(b.get("rotation"))));
                if (b.has("cubes")) {
                    for (JsonElement c : b.getAsJsonArray("cubes")) {
                        Vec3 origin = vec(c.getAsJsonObject().get("origin"));
                        AABB cube = new AABB(origin, origin.add(vec(c.getAsJsonObject().get("size"))));
                        own.merge(name, cube, AABB::minmax);
                    }
                }
            }
            Map<String, AnimationDefinition> clips = new HashMap<>();
            JsonObject anims = read(id.getNamespace(), "animations", "entity", id.getPath() + ".animation.json");
            if (anims != null && anims.has("animations")) {
                for (Map.Entry<String, JsonElement> clip : anims.getAsJsonObject("animations").entrySet()) {
                    String name = clip.getKey().substring(clip.getKey().lastIndexOf('.') + 1);
                    clips.put(name, clip(clip.getValue().getAsJsonObject()));
                }
            }
            return Optional.of(new BedrockRig(bones, own, clips));
        } catch (RuntimeException ex) {
            ExileFrontier.LOG.error("Boss parts: can't read model {}", id, ex);
            return Optional.empty();
        }
    }

    private static AnimationDefinition clip(JsonObject json) {
        Map<String, List<AnimationChannel>> channels = new HashMap<>();
        float length = 0;
        if (json.has("bones")) {
            for (Map.Entry<String, JsonElement> bone : json.getAsJsonObject("bones").entrySet()) {
                JsonObject tracks = bone.getValue().getAsJsonObject();
                for (AnimationChannel.Targets target : List.of(AnimationChannel.Targets.ROTATION, AnimationChannel.Targets.POSITION)) {
                    String key = target == AnimationChannel.Targets.ROTATION ? "rotation" : "position";
                    if (!tracks.has(key)) continue;
                    Keyframe[] keys = keys(tracks.get(key), target);
                    channels.computeIfAbsent(bone.getKey(), k -> new ArrayList<>()).add(new AnimationChannel(target, keys));
                    length = Math.max(length, keys[keys.length - 1].timestamp());
                }
            }
        }
        if (json.has("animation_length")) length = json.get("animation_length").getAsFloat();
        JsonElement loop = json.get("loop");
        boolean looping = loop != null && loop.isJsonPrimitive() && loop.getAsJsonPrimitive().isBoolean() && loop.getAsBoolean();
        return new AnimationDefinition(Math.max(length, 0.05F), looping, channels);
    }

    /** One track's keys: a constant (one key at 0) or a time-keyed map, each value a vector, {vector} or {pre, post}. */
    private static Keyframe[] keys(JsonElement track, AnimationChannel.Targets target) {
        List<Keyframe> out = new ArrayList<>();
        if (track.isJsonObject() && !track.getAsJsonObject().has("vector")) {
            for (Map.Entry<String, JsonElement> key : track.getAsJsonObject().entrySet()) {
                float time;
                try {
                    time = Float.parseFloat(key.getKey());
                } catch (NumberFormatException ex) {
                    continue;
                }
                out.add(key(time, value(key.getValue()), target));
            }
            out.sort(Comparator.comparingDouble(Keyframe::timestamp));
        }
        if (out.isEmpty()) out.add(key(0, value(track), target));
        return out.toArray(Keyframe[]::new);
    }

    private static Keyframe key(float time, Vec3 v, AnimationChannel.Targets target) {
        Vector3f to = target == AnimationChannel.Targets.ROTATION
                ? KeyframeAnimations.degreeVec((float) v.x, (float) v.y, (float) v.z)
                : KeyframeAnimations.posVec((float) v.x, (float) v.y, (float) v.z);
        return new Keyframe(time, to, AnimationChannel.Interpolations.LINEAR);
    }

    private static Vec3 value(JsonElement e) {
        if (e != null && e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            return vec(o.has("vector") ? o.get("vector") : o.has("post") ? o.get("post") : o.get("pre"));
        }
        return vec(e);
    }

    /** [x, y, z] (numbers, or Molang read as 0), one number for all three, or zero. */
    private static Vec3 vec(@Nullable JsonElement e) {
        if (e == null || e.isJsonNull()) return Vec3.ZERO;
        if (e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();
            return new Vec3(number(a.get(0)), number(a.get(1)), number(a.get(2)));
        }
        double n = number(e);
        return new Vec3(n, n, n);
    }

    private static double number(JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) return e.getAsDouble();
        try {
            return Double.parseDouble(e.getAsString().trim());
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    /** A JSON file of the mod's own assets, from its jar (or the dev resources), or null when it isn't there. */
    static @Nullable JsonObject read(String namespace, String... path) {
        String[] full = new String[path.length + 2];
        full[0] = "assets";
        full[1] = namespace;
        System.arraycopy(path, 0, full, 2, path.length);
        try {
            var file = ModList.get() == null ? null : ModList.get().getModFileById(ExileFrontier.MOD_ID);
            if (file != null) {
                Path p = file.getFile().findResource(full);
                if (Files.exists(p)) {
                    try (var r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
                        return JsonParser.parseReader(r).getAsJsonObject();
                    }
                }
            }
            try (InputStream in = BedrockRig.class.getResourceAsStream("/" + String.join("/", full))) {
                if (in == null) return null;
                return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
        } catch (Exception ex) {
            ExileFrontier.LOG.error("Boss parts: can't read {}", String.join("/", full), ex);
            return null;
        }
    }
}
