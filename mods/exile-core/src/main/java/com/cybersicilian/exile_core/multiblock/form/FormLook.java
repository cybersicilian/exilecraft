package com.cybersicilian.exile_core.multiblock.form;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;

/**
 * How a formed machine moves and sounds while it works (#2547, docs/multiblock-look-and-panels.md § Part 1): its
 * signature, the one moving part that says what it is, and its working loop's own sound and particles. Read from the
 * {@code "signature"} and {@code "working"} keys of a definition's {@code "form"} block:
 * <pre>"signature": {
 *   "part": "hammer",                                  // what moves, by name (for the reader; the model is drawn)
 *   "model": "exile_core:formed/trip_hammer_forge_arm", // a model under models/formed/, drawn over the body
 *   "pivot": [8, 13.5, 9],                             // pixels from the controller cell's corner, as the pattern is written
 *   "axis": "x",                                       // x, y or z, as the pattern is written
 *   "motion": "lift",                                  // lift: up over a beat, down on it; spin: round; rock: to and fro
 *   "swing": -20,                                      // degrees at the top of a lift or rock; a spin ignores it
 *   "cycle": "period", "beat": "struck",              // keys of the machine's data: ticks per beat, game time of the last
 *   "scale": 3                                         // optional: the model is drawn about its own centre (8, 8, 8),
 * },                                                   // set on the pivot and scaled, so a part can reach past one block
 * "working": { "sound": "exile_core:machine.trip_hammer", "particle": "exile_core:forge_spark", "every": 20 }</pre>
 * Both are optional. The part moves only while the machine works ({@link FormedBody#state}); stopped, it stands still.
 * A cycle key that is missing or 0 means one beat a second. The sound and particle must be the machine's own, never a
 * vanilla stand-in. The sound is played by its {@code sounds.json} name (no registration needed); a particle id that
 * isn't a registered particle type shows nothing. The master copies its look on forming and loading, so a
 * client draws it without the server's data.
 */
public record FormLook(Optional<Signature> signature, Optional<Working> working) {
    public static final FormLook NONE = new FormLook(Optional.empty(), Optional.empty());
    /** Ticks per beat when the machine's data names no cycle. */
    public static final int DEFAULT_CYCLE = 20;

    public enum Motion {
        LIFT, SPIN, ROCK;

        static Motion of(String s) { return valueOf(s.toUpperCase(Locale.ROOT)); }
    }

    /**
     * The moving part: its model, the pin it turns on and how. A {@code scale} of 0 draws the model where it was
     * authored, in the controller cell's frame; above 0 the model is authored about its own centre and drawn on the
     * pivot at that scale (a windmill's sails, many blocks across, from a model that must fit -16 to 32 pixels).
     */
    public record Signature(String part, String model, float px, float py, float pz, Direction.Axis axis, Motion motion,
                            float swing, String cycle, String beat, float scale) {
        /**
         * Degrees the part stands turned at {@code time} (game ticks and the partial tick), working with {@code cycle}
         * ticks per beat and the last beat at {@code beat}.
         */
        public float angle(double time, int cycle, long beat) {
            int c = cycle > 0 ? cycle : DEFAULT_CYCLE;
            return switch (motion) {
                case LIFT -> swing * (float) Mth.clamp((time - beat) / c, 0, 1);
                case SPIN -> (float) ((time * 360 / c) % 360);
                case ROCK -> swing * Mth.sin((float) (time * Mth.TWO_PI / c));
            };
        }
    }

    /** The working loop: a sound id and a particle id, played every {@code every} ticks while it works. */
    public record Working(String sound, String particle, int every) {
        public Working { every = Math.max(1, every); }
    }

    public boolean isEmpty() { return signature.isEmpty() && working.isEmpty(); }

    /** The keys of a form block; NONE when it has neither. */
    public static FormLook parse(JsonObject form) {
        Optional<Signature> sig = Optional.empty();
        if (form.has("signature")) {
            JsonObject s = GsonHelper.getAsJsonObject(form, "signature");
            JsonArray pivot = GsonHelper.getAsJsonArray(s, "pivot", new JsonArray());
            float[] p = {8, 8, 8};
            for (int i = 0; i < Math.min(3, pivot.size()); i++) p[i] = pivot.get(i).getAsFloat();
            Direction.Axis axis = Direction.Axis.byName(GsonHelper.getAsString(s, "axis", "x"));
            if (axis == null) throw new IllegalArgumentException("signature axis must be x, y or z");
            sig = Optional.of(new Signature(GsonHelper.getAsString(s, "part", ""), GsonHelper.getAsString(s, "model"),
                    p[0], p[1], p[2], axis, Motion.of(GsonHelper.getAsString(s, "motion", "spin")),
                    GsonHelper.getAsFloat(s, "swing", 0f), GsonHelper.getAsString(s, "cycle", ""), GsonHelper.getAsString(s, "beat", ""),
                    GsonHelper.getAsFloat(s, "scale", 0f)));
        }
        Optional<Working> work = Optional.empty();
        if (form.has("working")) {
            JsonObject w = GsonHelper.getAsJsonObject(form, "working");
            work = Optional.of(new Working(GsonHelper.getAsString(w, "sound", ""), GsonHelper.getAsString(w, "particle", ""),
                    GsonHelper.getAsInt(w, "every", DEFAULT_CYCLE)));
        }
        return sig.isEmpty() && work.isEmpty() ? NONE : new FormLook(sig, work);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        signature.ifPresent(s -> {
            CompoundTag c = new CompoundTag();
            c.putString("part", s.part());
            c.putString("model", s.model());
            c.putFloat("px", s.px());
            c.putFloat("py", s.py());
            c.putFloat("pz", s.pz());
            c.putString("axis", s.axis().getName());
            c.putString("motion", s.motion().name());
            c.putFloat("swing", s.swing());
            c.putString("cycle", s.cycle());
            c.putString("beat", s.beat());
            if (s.scale() > 0) c.putFloat("scale", s.scale());
            t.put("signature", c);
        });
        working.ifPresent(w -> {
            CompoundTag c = new CompoundTag();
            c.putString("sound", w.sound());
            c.putString("particle", w.particle());
            c.putInt("every", w.every());
            t.put("working", c);
        });
        return t;
    }

    public static FormLook load(CompoundTag t) {
        Optional<Signature> sig = Optional.empty();
        if (t.contains("signature")) {
            CompoundTag c = t.getCompound("signature");
            Direction.Axis axis = Direction.Axis.byName(c.getString("axis"));
            Motion motion;
            try {
                motion = Motion.valueOf(c.getString("motion"));
            } catch (IllegalArgumentException ex) {
                motion = Motion.SPIN;
            }
            sig = Optional.of(new Signature(c.getString("part"), c.getString("model"), c.getFloat("px"), c.getFloat("py"),
                    c.getFloat("pz"), axis == null ? Direction.Axis.X : axis, motion, c.getFloat("swing"), c.getString("cycle"), c.getString("beat"), c.getFloat("scale")));
        }
        Optional<Working> work = Optional.empty();
        if (t.contains("working")) {
            CompoundTag c = t.getCompound("working");
            work = Optional.of(new Working(c.getString("sound"), c.getString("particle"), c.getInt("every")));
        }
        return sig.isEmpty() && work.isEmpty() ? NONE : new FormLook(sig, work);
    }
}
