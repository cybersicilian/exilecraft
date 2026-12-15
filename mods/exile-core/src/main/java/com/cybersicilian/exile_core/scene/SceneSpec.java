package com.cybersicilian.exile_core.scene;

import com.cybersicilian.exile.rules.scene.CameraTrack;
import com.cybersicilian.exile.rules.scene.Ramp;
import com.cybersicilian.exile.rules.scene.SceneTime;
import com.cybersicilian.exile.rules.scene.V3;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

/**
 * One scene, as read from {@code data/<ns>/exile/scenes/<id>.json} on the server and from the play packet on the
 * client (both parse the same text). Times are ticks, or beats of {@code bpm} when {@code "clock": "beats"}.
 * <pre>{
 *   "length": 200, "clock": "ticks",
 *   "letterbox": {"in": 15, "out": 15, "style": "thin"},  // "intro" for a boss's reveal; or false
 *   "audience": "self",                      // or {"radius": 48} (everyone that near the anchor), or "arena"
 *   "skippable": true, "clip": true, "needs_sky": false,
 *   "seen": 60,                              // a seen scene plays only this long; 0 skips it; absent plays it whole
 *   "track": [{"t": 0, "eye": true},
 *             {"t": 50, "pos": [0, 1.7, 0.4], "look": [0, 1.5, 8], "fov": 1.0, "cut": true}],
 *   "black": [{"t": 0, "from": 1, "to": 0, "length": 20}],
 *   "frost": [{"t": 0, "from": 1, "to": 0, "length": 40}],
 *   "cues": [{"t": 0, "sound": "exile_core:music.f02", "music": true},
 *            {"t": 10, "sound": "minecraft:block.bell.use", "at": "anchor", "source": "blocks"},
 *            {"t": 20, "card": "exile_core.scene.card.example", "under": "exile_core.scene.card.example.under",
 *             "length": 80},
 *            {"t": 30, "say": "exile_core.scene.say.example"},   // the anchor's entity says it, in a world bubble
 *            {"t": 40, "event": "exile_frontier:roar"}]          // a world event, handled by Scenes.on
 * }</pre>
 * Points are in the scene's frame: x right, y up, z forward from the anchor ({@code docs/score-and-scenes.md}).
 */
public record SceneSpec(int length, double barIn, double barOut, boolean letterbox, Bars bars, boolean skippable,
        boolean clip, boolean needsSky, int seenLength, CameraTrack track, Ramp black, Ramp frost, List<Cue> cues,
        Audience audience) {

    /**
     * Who the scene plays to ({@code Scenes.audience}): the one player it is about; everyone within {@code radius}
     * blocks of the anchor; or everyone inside the arena its caller bounds (within {@code radius} when the caller
     * bounds none). Anything but {@code SELF} is a group scene, kept in step with the server's clock.
     */
    public record Audience(Kind kind, double radius) {
        public enum Kind { SELF, RADIUS, ARENA }

        public static final Audience SELF = new Audience(Kind.SELF, 0);

        static Audience parse(@Nullable JsonElement e) {
            if (e == null) return SELF;
            if (e.isJsonObject()) {
                double radius = GsonHelper.getAsDouble(e.getAsJsonObject(), "radius");
                if (radius <= 0) throw new IllegalArgumentException("an audience's radius must be positive");
                boolean arena = GsonHelper.getAsBoolean(e.getAsJsonObject(), "arena", false);
                return new Audience(arena ? Kind.ARENA : Kind.RADIUS, radius);
            }
            return switch (e.getAsString()) {
                case "self" -> SELF;
                case "arena" -> new Audience(Kind.ARENA, 64);
                default -> throw new IllegalArgumentException(
                        "audience must be \"self\", \"arena\" or {\"radius\": blocks}: " + e);
            };
        }
    }

    /**
     * How the letterbox looks: the thin bars every cinematic shares, with names standing on the lower one; or a boss's
     * intro, thick bars with its name stamped in large across the lower one's edge and its epithet in the bar.
     */
    public enum Bars { THIN, INTRO }

    /** No short form: a seen scene plays whole. */
    public static final int ALWAYS_WHOLE = -1;

    /** Something that happens at a tick of the scene. */
    public sealed interface Cue permits Sound, Card, Say, Event {
        int tick();

        /** True for a cue the server plays once in the world for everyone near, not each viewer's client. */
        default boolean world() { return false; }
    }

    /**
     * A sound: {@code music} plays it as the scene's music (stopping vanilla's); {@code atAnchor} places it in the
     * world at the anchor, else it plays to the viewer alone. {@code source} names the sound category.
     */
    public record Sound(int tick, ResourceLocation sound, float volume, float pitch, boolean music, boolean atAnchor,
            String source) implements Cue {}

    /**
     * A name in the lower letterbox bar (a lang key), for {@code length} ticks, with an optional smaller line under it
     * (a lang key too: a boss's epithet, a place's realm). Names and titles only: no narration.
     */
    public record Card(int tick, String key, @Nullable String under, int length) implements Cue {}

    /** A line (a lang key) the entity the anchor follows says aloud, in a bubble over its head; none without one. */
    public record Say(int tick, String key) implements Cue {
        @Override
        public boolean world() { return true; }
    }

    /** Something that happens in the world at this tick, done by the handler registered for {@code id} ({@code Scenes.on}). */
    public record Event(int tick, ResourceLocation id) implements Cue {
        @Override
        public boolean world() { return true; }
    }

    public static SceneSpec parse(JsonObject o) {
        double unit = "beats".equals(GsonHelper.getAsString(o, "clock", "ticks"))
                ? SceneTime.beatsToTicks(1, GsonHelper.getAsDouble(o, "bpm")) : 1.0;
        int length = ticks(GsonHelper.getAsDouble(o, "length"), unit);
        if (length <= 0) throw new IllegalArgumentException("length must be positive");
        boolean letterbox = true;
        double in = 15, out = 15;
        Bars bars = Bars.THIN;
        JsonElement lb = o.get("letterbox");
        if (lb != null && lb.isJsonPrimitive()) letterbox = lb.getAsBoolean();
        else if (lb != null && lb.isJsonObject()) {
            in = GsonHelper.getAsDouble(lb.getAsJsonObject(), "in", 15) * unit;
            out = GsonHelper.getAsDouble(lb.getAsJsonObject(), "out", 15) * unit;
            bars = Bars.valueOf(GsonHelper.getAsString(lb.getAsJsonObject(), "style", "thin").toUpperCase(Locale.ROOT));
        }
        int seen = o.has("seen") ? ticks(GsonHelper.getAsDouble(o, "seen"), unit) : ALWAYS_WHOLE;
        return new SceneSpec(length, in, out, letterbox, bars, GsonHelper.getAsBoolean(o, "skippable", true),
                GsonHelper.getAsBoolean(o, "clip", true), GsonHelper.getAsBoolean(o, "needs_sky", false),
                seen, track(GsonHelper.getAsJsonArray(o, "track", new JsonArray()), unit),
                ramp(GsonHelper.getAsJsonArray(o, "black", new JsonArray()), unit),
                ramp(GsonHelper.getAsJsonArray(o, "frost", new JsonArray()), unit),
                cues(GsonHelper.getAsJsonArray(o, "cues", new JsonArray()), unit), Audience.parse(o.get("audience")));
    }

    private static int ticks(double t, double unit) { return (int) Math.round(t * unit); }

    private static CameraTrack track(JsonArray a, double unit) {
        List<CameraTrack.Key> keys = new ArrayList<>();
        for (JsonElement e : a) {
            JsonObject k = e.getAsJsonObject();
            double t = GsonHelper.getAsDouble(k, "t") * unit;
            if (GsonHelper.getAsBoolean(k, "eye", false)) {
                keys.add(CameraTrack.Key.eye(t));
                continue;
            }
            keys.add(new CameraTrack.Key(t, v3(GsonHelper.getAsJsonArray(k, "pos")),
                    v3(GsonHelper.getAsJsonArray(k, "look")), GsonHelper.getAsDouble(k, "fov", 1.0),
                    GsonHelper.getAsBoolean(k, "cut", false), false));
        }
        return new CameraTrack(keys);
    }

    private static Ramp ramp(JsonArray a, double unit) {
        List<Ramp.Step> steps = new ArrayList<>();
        for (JsonElement e : a) {
            JsonObject s = e.getAsJsonObject();
            steps.add(new Ramp.Step(GsonHelper.getAsDouble(s, "t") * unit, GsonHelper.getAsDouble(s, "from"),
                    GsonHelper.getAsDouble(s, "to"), GsonHelper.getAsDouble(s, "length", 0) * unit));
        }
        return steps.isEmpty() ? Ramp.NONE : new Ramp(steps);
    }

    private static List<Cue> cues(JsonArray a, double unit) {
        List<Cue> out = new ArrayList<>();
        for (JsonElement e : a) {
            JsonObject c = e.getAsJsonObject();
            int t = ticks(GsonHelper.getAsDouble(c, "t"), unit);
            if (c.has("sound")) {
                out.add(new Sound(t, ResourceLocation.parse(GsonHelper.getAsString(c, "sound")),
                        GsonHelper.getAsFloat(c, "volume", 1.0F), GsonHelper.getAsFloat(c, "pitch", 1.0F),
                        GsonHelper.getAsBoolean(c, "music", false), "anchor".equals(GsonHelper.getAsString(c, "at", "ui")),
                        GsonHelper.getAsString(c, "source", "master")));
            } else if (c.has("card")) {
                out.add(new Card(t, GsonHelper.getAsString(c, "card"), GsonHelper.getAsString(c, "under", null),
                        ticks(GsonHelper.getAsDouble(c, "length", 80), unit)));
            } else if (c.has("say")) {
                out.add(new Say(t, GsonHelper.getAsString(c, "say")));
            } else if (c.has("event")) {
                out.add(new Event(t, ResourceLocation.parse(GsonHelper.getAsString(c, "event"))));
            } else {
                throw new IllegalArgumentException("a cue needs \"sound\", \"card\", \"say\" or \"event\": " + c);
            }
        }
        return List.copyOf(out);
    }

    private static V3 v3(JsonArray a) {
        if (a.size() != 3) throw new IllegalArgumentException("a point needs three numbers: " + a);
        return new V3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }
}
