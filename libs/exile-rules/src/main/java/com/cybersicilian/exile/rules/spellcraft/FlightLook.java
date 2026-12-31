package com.cybersicilian.exile.rules.spellcraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** A finish is purchased on the book. Nothing here participates in targeting, cost or damage. */
public record FlightLook(Core core, Trail trail, Motion motion, Impact impact, Tint primary, Tint secondary,
                         Gradient gradient, Voice voice) {
    // Ordinals are persisted in Flight version 1. Append new values.
    public enum Core { NATURAL, CRYSTAL, FLAME, SKULL, STAR, EYE, RUNE, FEATHER }
    public enum Trail { NATURAL, SPARKS, SMOKE, RIBBON, LIGHTNING, PETALS, STARDUST }
    public enum Motion { STILL, SPIN, PULSE, FLICKER, SHIMMER, DISTORT }
    public enum Impact { NATURAL, SHOCKWAVE, SHATTER, BLOOM, IMPLOSION, DISSOLVE }
    public enum Gradient { SOLID, FADE, RAINBOW }
    public enum Voice { NATURAL, WHISPER, CRACKLE, CHIME, THUNDER, HUM }
    public enum Tint {
        NATURAL(0), WHITE(0xfff9d8), ORANGE(0xff9235), MAGENTA(0xf257d4), LIGHT_BLUE(0x86eeff),
        YELLOW(0xffdb40), LIME(0xb5fe59), PINK(0xff9cbe), GRAY(0x686387), LIGHT_GRAY(0xc4c5d1),
        CYAN(0x15d5d1), PURPLE(0x9760fa), BLUE(0x3983ff), BROWN(0xcb8650), GREEN(0x27e593),
        RED(0xff484a), BLACK(0x29213c);
        public final int rgb;
        Tint(int rgb) { this.rgb = rgb; }
    }
    public static final FlightLook PLAIN = new FlightLook(Core.NATURAL, Trail.NATURAL, Motion.STILL,
            Impact.NATURAL, Tint.NATURAL, Tint.NATURAL, Gradient.SOLID, Voice.NATURAL);
    public FlightLook {
        Objects.requireNonNull(core); Objects.requireNonNull(trail); Objects.requireNonNull(motion);
        Objects.requireNonNull(impact); Objects.requireNonNull(primary); Objects.requireNonNull(secondary);
        Objects.requireNonNull(gradient); Objects.requireNonNull(voice);
    }

    public List<Enum<?>> choices() {
        return List.of(core, trail, motion, impact, primary, secondary, gradient, voice);
    }

    /** One ingredient for each new non-default setting. Reverting to plain returns no supplies. */
    public List<Enum<?>> due(FlightLook before) {
        var previous = before.choices();
        var current = choices();
        var bill = new ArrayList<Enum<?>>();
        for (int i = 0; i < current.size(); i++) {
            var value = current.get(i);
            if (value.ordinal() != 0 && value != previous.get(i)) bill.add(value);
        }
        return List.copyOf(bill);
    }

    public FlightLook with(int index, int choice) {
        int[] v = choices().stream().mapToInt(Enum::ordinal).toArray();
        v[index] = choice;
        return of(v);
    }

    static FlightLook of(int[] v) {
        return new FlightLook(Core.values()[v[0]], Trail.values()[v[1]], Motion.values()[v[2]],
                Impact.values()[v[3]], Tint.values()[v[4]], Tint.values()[v[5]],
                Gradient.values()[v[6]], Voice.values()[v[7]]);
    }

    /** RGB, with the chosen tint at the head and secondary highlights along the trail. */
    public int color(int base, double along, double age) {
        int a = primary == Tint.NATURAL ? base : primary.rgb;
        int b = secondary == Tint.NATURAL ? mix(a, 0xfff7dc, .7) : secondary.rgb;
        return switch (gradient) {
            case SOLID -> along < .64 ? a : b;
            case FADE -> mix(a, b, Math.clamp(along, 0, 1));
            case RAINBOW -> {
                double t = (age * .035 + along * .78) * Math.PI * 2;
                int rgb = channel(t) << 16 | channel(t - 2.094) << 8 | channel(t + 2.094);
                yield mix(rgb, along < .5 ? a : b, .18);
            }
        };
    }
    private static int channel(double phase) { return (int) (160 + 95 * Math.cos(phase)); }
    private static int mix(int a, int b, double t) {
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = a >> shift & 255, y = b >> shift & 255;
            rgb |= Math.round(x + (y - x) * t) << shift;
        }
        return rgb;
    }
}
