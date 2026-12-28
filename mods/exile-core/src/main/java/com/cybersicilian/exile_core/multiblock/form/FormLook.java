package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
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
 * "working": { "sound": "exile_core:machine.trip_hammer", "particle": "exile_core:forge_spark", "every": 20 },
 * "body": { "scale": 2.3333, "at": [8, 56, 56] },      // optional: the formed model is authored about its own centre
 *                                                      // (8, 8, 8), set on "at" (pixels, as the pivot) and scaled, so
 *                                                      // a frame wider than three blocks fits a model's -16 to 32
 * "dress": [                                           // state on the body (look rule 4): models in the body's space
 *   { "model": "exile_core:formed/kiln_3_fire", "when": ["hot"], "lit": true },
 *   { "model": "exile_core:formed/grain_silo_5_grain", "level": "silo.count", "of": 576, "base": 16 },
 *   { "model": "exile_core:formed/field_gantry_5_carriage", "slide": "row", "axis": "z", "step": -16 }
 * ]</pre>
 * All are optional. A dressing is drawn while every one of its {@code when} holds: {@code working}, {@code starved},
 * {@code blocked}, {@code hot}, {@code idle} (the body's state), {@code stopped} (starved, blocked or hot),
 * {@code key:<path>} (a number of the machine's data that is not 0, or a compound or string that is not empty; a path
 * goes into compounds by dots, {@code silo.count}), {@code until:<path>} (game time is before that number); a leading
 * {@code !} turns one round. With {@code level} it is drawn as high as that number over {@code of}, from 0 to 1,
 * measured up from {@code base} (pixels above the controller cell's foot), and not at all at 0. With {@code slide} it
 * stands moved along {@code axis} by that number times {@code step} pixels. {@code lit} draws it full bright. The part moves only while the machine works ({@link FormedBody#state}); stopped, it stands still.
 * A cycle key that is missing or 0 means one beat a second. The sound and particle must be the machine's own, never a
 * vanilla stand-in. The sound is played by its {@code sounds.json} name (no registration needed); a particle id that
 * isn't a registered particle type shows nothing. The master copies its look on forming and loading, so a
 * client draws it without the server's data.
 */
public record FormLook(Optional<Signature> signature, Optional<Working> working, Optional<Body> body, List<Dress> dress) {
    public static final FormLook NONE = new FormLook(Optional.empty(), Optional.empty(), Optional.empty(), List.of());

    public FormLook { dress = List.copyOf(dress); }
    /** Ticks per beat when the machine's data names no cycle. */
    public static final int DEFAULT_CYCLE = 20;

    /** How the signature moves; {@code SLIDE} goes to and fro along its axis, {@code swing} pixels at the far end (#2550). */
    public enum Motion {
        LIFT, SPIN, ROCK, SLIDE;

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
         * Degrees the part stands turned (for a slide, pixels it stands moved along its axis) at {@code time} (game ticks and the partial tick), working with {@code cycle}
         * ticks per beat and the last beat at {@code beat}.
         */
        public float angle(double time, int cycle, long beat) {
            int c = cycle > 0 ? cycle : DEFAULT_CYCLE;
            return switch (motion) {
                case LIFT -> swing * (float) Mth.clamp((time - beat) / c, 0, 1);
                case SPIN -> (float) ((time * 360 / c) % 360);
                case ROCK -> swing * Mth.sin((float) ((time % c) * Mth.TWO_PI / c));
                case SLIDE -> swing * (0.5f - 0.5f * Mth.cos((float) ((time % c) * Mth.TWO_PI / c)));
            };
        }
    }

    /**
     * Where a formed model wider than a model's own bounds stands (#2550): authored about its centre (8, 8, 8), set on
     * {@code px, py, pz} (pixels from the controller cell's corner, as the pattern is written) and scaled.
     */
    public record Body(float scale, float px, float py, float pz) {}

    /** One piece of state on the body (look rule 4, #2550): a model in the body's space and when and how it shows. */
    public record Dress(String model, List<String> when, String level, float of, float base, String slide,
                        Direction.Axis axis, float step, boolean lit) {
        public Dress { when = List.copyOf(when); }

        /** Whether it is drawn: every condition holds for a body in {@code state} with {@code data} at game time {@code now}. */
        public boolean shows(MachinePanel.Kind state, CompoundTag data, long now) {
            for (String w : when) {
                boolean not = w.startsWith("!");
                if (holds(not ? w.substring(1) : w, state, data, now) == not) return false;
            }
            return true;
        }

        private static boolean holds(String w, MachinePanel.Kind state, CompoundTag data, long now) {
            if (w.startsWith("key:")) return number(data, w.substring(4)) != 0;
            if (w.startsWith("until:")) return now < number(data, w.substring(6));
            if (w.equals("stopped")) return state != MachinePanel.Kind.WORKING && state != MachinePanel.Kind.IDLE;
            return state.id().equals(w);
        }

        /** How full it is drawn, 0 to 1; 1 for a dressing with no level. */
        public float fill(CompoundTag data) {
            if (level.isEmpty()) return 1f;
            return of <= 0 ? 0f : (float) Mth.clamp(number(data, level) / of, 0, 1);
        }

        /** Pixels it stands moved along its axis; 0 for a dressing with no slide. */
        public float slid(CompoundTag data) { return slide.isEmpty() ? 0f : (float) number(data, slide) * step; }
    }

    /**
     * The number at {@code path} in a machine's data, going into compounds by dots: a numeric tag's value, 1 for a
     * compound or string that is not empty, else 0.
     */
    public static double number(CompoundTag data, String path) {
        Tag at = data;
        for (String key : path.split("\\.")) {
            if (!(at instanceof CompoundTag c)) return 0;
            at = c.get(key);
        }
        if (at instanceof NumericTag n) return n.getAsDouble();
        if (at instanceof CompoundTag c) return c.isEmpty() ? 0 : 1;
        if (at instanceof StringTag s) return s.getAsString().isEmpty() ? 0 : 1;
        return 0;
    }

    /** The working loop: a sound id and a particle id, played every {@code every} ticks while it works. */
    public record Working(String sound, String particle, int every) {
        public Working { every = Math.max(1, every); }
    }

    public boolean isEmpty() { return signature.isEmpty() && working.isEmpty() && body.isEmpty() && dress.isEmpty(); }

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
        Optional<Body> body = Optional.empty();
        if (form.has("body")) {
            JsonObject b = GsonHelper.getAsJsonObject(form, "body");
            float[] at = pixels(GsonHelper.getAsJsonArray(b, "at", new JsonArray()));
            float scale = GsonHelper.getAsFloat(b, "scale", 1f);
            if (scale <= 0) throw new IllegalArgumentException("body scale must be above 0");
            body = Optional.of(new Body(scale, at[0], at[1], at[2]));
        }
        List<Dress> dress = new ArrayList<>();
        if (form.has("dress")) {
            for (JsonElement e : GsonHelper.getAsJsonArray(form, "dress")) {
                JsonObject d = GsonHelper.convertToJsonObject(e, "dress");
                List<String> when = new ArrayList<>();
                if (d.has("when")) {
                    if (d.get("when").isJsonArray()) for (JsonElement w : d.getAsJsonArray("when")) when.add(w.getAsString());
                    else when.add(GsonHelper.getAsString(d, "when"));
                }
                Direction.Axis axis = Direction.Axis.byName(GsonHelper.getAsString(d, "axis", "y"));
                if (axis == null) throw new IllegalArgumentException("dress axis must be x, y or z");
                dress.add(new Dress(GsonHelper.getAsString(d, "model"), when, GsonHelper.getAsString(d, "level", ""),
                        GsonHelper.getAsFloat(d, "of", 1f), GsonHelper.getAsFloat(d, "base", 0f), GsonHelper.getAsString(d, "slide", ""),
                        axis, GsonHelper.getAsFloat(d, "step", 16f), GsonHelper.getAsBoolean(d, "lit", false)));
            }
        }
        FormLook look = new FormLook(sig, work, body, dress);
        return look.isEmpty() ? NONE : look;
    }

    private static float[] pixels(JsonArray at) {
        float[] p = {8, 8, 8};
        for (int i = 0; i < Math.min(3, at.size()); i++) p[i] = at.get(i).getAsFloat();
        return p;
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
        body.ifPresent(b -> {
            CompoundTag c = new CompoundTag();
            c.putFloat("scale", b.scale());
            c.putFloat("px", b.px());
            c.putFloat("py", b.py());
            c.putFloat("pz", b.pz());
            t.put("body", c);
        });
        if (!dress.isEmpty()) {
            ListTag list = new ListTag();
            for (Dress d : dress) {
                CompoundTag c = new CompoundTag();
                c.putString("model", d.model());
                ListTag when = new ListTag();
                for (String w : d.when()) when.add(StringTag.valueOf(w));
                c.put("when", when);
                c.putString("level", d.level());
                c.putFloat("of", d.of());
                c.putFloat("base", d.base());
                c.putString("slide", d.slide());
                c.putString("axis", d.axis().getName());
                c.putFloat("step", d.step());
                c.putBoolean("lit", d.lit());
                list.add(c);
            }
            t.put("dress", list);
        }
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
        Optional<Body> body = Optional.empty();
        if (t.contains("body")) {
            CompoundTag c = t.getCompound("body");
            body = Optional.of(new Body(c.getFloat("scale"), c.getFloat("px"), c.getFloat("py"), c.getFloat("pz")));
        }
        List<Dress> dress = new ArrayList<>();
        for (Tag e : t.getList("dress", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            List<String> when = new ArrayList<>();
            for (Tag w : c.getList("when", Tag.TAG_STRING)) when.add(w.getAsString());
            Direction.Axis axis = Direction.Axis.byName(c.getString("axis"));
            dress.add(new Dress(c.getString("model"), when, c.getString("level"), c.getFloat("of"), c.getFloat("base"),
                    c.getString("slide"), axis == null ? Direction.Axis.Y : axis, c.getFloat("step"), c.getBoolean("lit")));
        }
        FormLook look = new FormLook(sig, work, body, dress);
        return look.isEmpty() ? NONE : look;
    }
}
