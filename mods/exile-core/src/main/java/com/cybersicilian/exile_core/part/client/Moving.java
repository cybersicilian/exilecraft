package com.cybersicilian.exile_core.part.client;

import com.cybersicilian.exile_core.part.Moves;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * How one moving part of a block is drawn: its model ({@code models/block/works/<block>_<part>}, drawn in place facing
 * north with the part at rest), which of the block entity's parts it is, what drives it and how it moves. A part on
 * another one (the bow on its mount) names that one as {@code on}.
 */
public record Moving(ModelResourceLocation model, int part, Drive drive, Motion motion, @javax.annotation.Nullable Moving on,
                     Look look) {
    /** Reads the part's share of its travel, 0 to 1, at game time {@code now}. */
    @FunctionalInterface
    public interface Drive {
        float at(Moves be, int part, double now);

        /** Eases to where it should stand; a full travel takes {@code ticks}. */
        static Drive ease(float ticks) { return (be, p, now) -> be.parts().ease(p, be.want(p), ticks, false, now); }

        /** As {@link #ease}, for a part that turns all the way round. */
        static Drive round(float ticks) { return (be, p, now) -> be.parts().ease(p, be.want(p), ticks, true, now); }

        /** Out and back when told to. */
        static Drive pulse(float out, float hold, float back) { return (be, p, now) -> be.parts().pulse(p, out, hold, back, now); }

        /** Once round for each pulse, with weight ({@code PartState.spin}). */
        static Drive spin(float stiff) { return (be, p, now) -> be.parts().spin(p, stiff, now); }

        /** Work on a piece: eases forward, and starts again at once with a new one. */
        static Drive forward(float ticks) { return (be, p, now) -> be.parts().forward(p, ticks, now); }

        /** Rocking after each pulse, about the middle of its travel. */
        static Drive sway(float period, float fade) { return (be, p, now) -> be.parts().sway(p, period, fade, now); }

        /** Swings to where it should stand, a little past it and back ({@code PartState.swing}): a lid, a handle. */
        static Drive swing(float stiff) { return (be, p, now) -> be.parts().swing(p, be.want(p), stiff, now); }

        /**
         * A lid on its hinge: it lifts with a swing, drops with a small bounce on its rim, and dips when a hand puts
         * something under it or takes it out ({@code PartState.pulse}).
         */
        static Drive lid(float stiff) {
            return lid(stiff, (be, p, now) -> be.want(p));
        }

        /** A client-side target can hold the same hinge open while a player is using it. */
        static Drive lid(float stiff, Drive target) {
            Drive swing = (be, p, now) -> be.parts().swing(p, target.at(be, p, now), stiff, now);
            Drive hinge = swing.through(Linkage.STOP);
            return (be, p, now) -> {
                float dip = be.parts().pulse(p, 2, 0, 7, now), at = hinge.at(be, p, now);
                return at + dip * Mth.clampedLerp(0.12f, -0.22f, at);   // shut, the hand lifts it a crack instead
            };
        }

        /** This drive through a linkage: a cam, a pitman, a gear ({@code shape} takes its share and gives the part's). */
        default Drive through(Linkage shape) { return (be, p, now) -> shape.at(at(be, p, now)); }

        /** To and fro, once in {@code period} ticks, while it works. */
        static Drive work(float period) {
            return (be, p, now) -> be.parts().ease(p, be.want(p), 6, false, now) * (0.5f - 0.5f * Mth.cos((float) (now % period / period * Math.PI * 2)));
        }
    }

    /** What a linkage makes of a share. */
    @FunctionalInterface
    public interface Linkage {
        float at(float share);

        /** The other way about. */
        Linkage BACK = s -> 1 - s;

        /** It can't go below 0: it bounces there (a lid on its rim). */
        Linkage STOP = Math::abs;

        /** A pitman on a crank: out and back once a turn. */
        Linkage PITMAN = s -> 0.5f - 0.5f * Mth.cos(s * Mth.TWO_PI);

        /** A cam under a stamp, {@code lead} of a turn ahead: lifts it over half a turn, then lets it drop. */
        static Linkage cam(float lead) {
            return s -> {
                float at = Mth.frac(s + lead);
                if (at < 0.5f) return Mth.sin(at * Mth.PI);
                float fall = (at - 0.5f) / 0.12f;
                return fall < 1 ? 1 - fall * fall : 0;
            };
        }
    }

    /** Places the part for a share. */
    @FunctionalInterface
    public interface Motion {
        void apply(PoseStack pose, float share);

        /** Turns about a line through a point (texels), from one angle to another. */
        static Motion turn(float ax, float ay, float az, float px, float py, float pz, float from, float to) {
            return (pose, s) -> {
                pose.translate(px / 16, py / 16, pz / 16);
                pose.mulPose(new Quaternionf().rotationAxis(Mth.lerp(s, from, to) * Mth.DEG_TO_RAD, ax, ay, az));
                pose.translate(-px / 16, -py / 16, -pz / 16);
            };
        }

        /** This motion, the part gone from sight while its share is 0 (a cut not begun, an empty trough). */
        default Motion unlessNone() {
            return (pose, s) -> {
                if (s > 0.004f) apply(pose, s);
                else pose.scale(0, 0, 0);
            };
        }

        /** Stays where it is drawn (a part that only changes colour). */
        static Motion still() { return (pose, s) -> {}; }

        /** Slides that far (texels). */
        static Motion slide(float dx, float dy, float dz) { return (pose, s) -> pose.translate(dx * s / 16, dy * s / 16, dz * s / 16); }

        /** Rises or sinks (texels) from one height to another. */
        static Motion raise(float from, float to) { return (pose, s) -> pose.translate(0, Mth.lerp(s, from, to) / 16, 0); }

        /** Grows out of a point (texels): nothing at 0, whole at 1. */
        static Motion grow(float px, float py, float pz) {
            return (pose, s) -> {
                float k = Math.max(s, 0.001f);
                pose.translate(px / 16, py / 16, pz / 16);
                pose.scale(k, k, k);
                pose.translate(-px / 16, -py / 16, -pz / 16);
            };
        }

        /** Unrolls downward from {@code top} (texels): nothing at 0, whole at 1. */
        static Motion unroll(float top) {
            return (pose, s) -> {
                pose.translate(0, top / 16, 0);
                pose.scale(1, Math.max(s, 0.001f), 1);
                pose.translate(0, -top / 16, 0);
            };
        }
    }

    /** The part's tint (0xRRGGBB) and how much it shines for a share. */
    public interface Look {
        /** From one tint through another to a third as the share goes 0, 0.5, 1; it shines as much as its share. */
        static Look heat(int cold, int warm, int hot) {
            return new Look() {
                @Override
                public int tint(float s) { return s < 0.5f ? mix(cold, warm, s * 2) : mix(warm, hot, s * 2 - 1); }

                @Override
                public float glow(float s) { return s; }
            };
        }

        private static int mix(int a, int b, float t) {
            int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255);
            return r << 16 | g << 8 | (int) Mth.lerp(t, a & 255, b & 255);
        }

        Look PLAIN = new Look() {
            @Override public int tint(float share) { return 0xFFFFFF; }

            @Override public float glow(float share) { return 0; }
        };

        int tint(float share);

        float glow(float share);
    }

    /** The model of {@code <block>}'s part {@code <name>}. */
    public static ModelResourceLocation model(String namespace, String block, String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(namespace, "block/works/" + block + "_" + name));
    }

    public static Moving of(String namespace, String block, String name, int part, Drive drive, Motion motion) {
        return new Moving(model(namespace, block, name), part, drive, motion, null, Look.PLAIN);
    }

    public Moving on(Moving other) { return new Moving(model, part, drive, motion, other, look); }

    public Moving look(Look look) { return new Moving(model, part, drive, motion, on, look); }
}
