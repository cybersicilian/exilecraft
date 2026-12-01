package com.cybersicilian.exile_core.technique;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

/**
 * A technique, as data ({@code data/<ns>/exile/techniques/<id>.json}): a player animation and the named moments in it
 * that the server acts on. Any playerAnimator animation works ({@code bettercombat:one_handed_slam},
 * {@code celestisynth:cs_crescentia_throw}, our own {@code exile_core:*}).
 *
 * <pre>{@code {"animation": "bettercombat:one_handed_slam", "priority": 1500, "speed": 1.0,
 *  "fade_in": 2, "fade_out": 4, "marks": {"release": 10}, "length": 20}}</pre>
 *
 * @param animation the playerAnimator animation id
 * @param priority  the layer it plays on; higher draws over lower (Better Combat's swings sit near 1000)
 * @param speed     playback speed; mark ticks are animation ticks, so the server fires them at {@code tick / speed}
 * @param fadeIn    ticks to blend in from the pose before it
 * @param fadeOut   ticks to blend out when it is cut short
 * @param marks     named moments, in animation ticks ({@code release}, {@code hit}, ...)
 * @param length    animation ticks until the technique ends; 0 means one tick after the last mark
 */
public record Technique(ResourceLocation animation, int priority, float speed, int fadeIn, int fadeOut,
                        Map<String, Integer> marks, int length) {
    public static final int DEFAULT_PRIORITY = 1500;

    public static final Codec<Technique> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("animation").forGetter(Technique::animation),
            Codec.INT.optionalFieldOf("priority", DEFAULT_PRIORITY).forGetter(Technique::priority),
            ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("speed", 1f).forGetter(Technique::speed),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("fade_in", 2).forGetter(Technique::fadeIn),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("fade_out", 4).forGetter(Technique::fadeOut),
            Codec.unboundedMap(Codec.STRING, ExtraCodecs.NON_NEGATIVE_INT).optionalFieldOf("marks", Map.of())
                    .forGetter(Technique::marks),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("length", 0).forGetter(Technique::length)
    ).apply(i, Technique::new));

    /** A mark as the server fires it: its name and the server tick (from the start) it falls on. */
    public record Mark(String name, int serverTick) {}

    public Technique {
        marks = Map.copyOf(marks);
    }

    /** Animation ticks to server ticks at this technique's speed (rounded up, so a mark never fires early). */
    public int toServerTicks(int animationTicks) {
        return (int) Math.ceil(animationTicks / speed);
    }

    /** The marks in firing order. */
    public List<Mark> schedule() {
        List<Mark> out = new ArrayList<>();
        marks.forEach((name, tick) -> out.add(new Mark(name, toServerTicks(tick))));
        out.sort(Comparator.comparingInt(Mark::serverTick).thenComparing(Mark::name));
        return List.copyOf(out);
    }

    /** Server ticks from start until it ends on its own. */
    public int serverLength() {
        int last = marks.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        return toServerTicks(length > 0 ? Math.max(length, last) : last + 1);
    }
}
