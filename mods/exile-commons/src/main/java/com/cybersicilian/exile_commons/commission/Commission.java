package com.cybersicilian.exile_commons.commission;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.cybersicilian.exile.rules.commission.Brief;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * A builder's commission, from {@code data/<namespace>/exile/commissions/*.json} (#459, after Aequus's Carpenter):
 * a brief a room must meet, judged from a survey photo of it, and what it pays once per town.
 *
 * @param by        the specialist who posts it (a townsfolk id, e.g. {@code exile_frontier:builder})
 * @param title     a lang key naming the brief ("A kitchen to cook for six")
 * @param room      the room type it must be, or "any"
 * @param furniture at least this many of each furniture category
 * @param work      work blocks it must hold
 * @param reward    the item it pays, found nowhere else
 * @param furnishing optional room fitting given with the first payment, never sold with a repeat order
 * @param copper    what the specialist sells the reward for afterwards, one a day (#486); 0 never sells it
 */
public record Commission(ResourceLocation by, String title, String room, double minScore, int windows, int light,
                         Map<String, Integer> furniture, List<ResourceLocation> work, ResourceLocation reward,
                         int count, long copper, Optional<ResourceLocation> furnishing) {
    /** A paid commission's reward costs this much at the specialist's shop unless its file says otherwise. */
    public static final long DEFAULT_COPPER = 400;

    public static final Codec<Commission> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("by").forGetter(Commission::by),
            Codec.STRING.fieldOf("title").forGetter(Commission::title),
            Codec.STRING.optionalFieldOf("room", "any").forGetter(Commission::room),
            Codec.DOUBLE.optionalFieldOf("min_score", 0.0).forGetter(Commission::minScore),
            Codec.INT.optionalFieldOf("windows", 0).forGetter(Commission::windows),
            Codec.INT.optionalFieldOf("light", 0).forGetter(Commission::light),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("furniture", Map.of()).forGetter(Commission::furniture),
            ResourceLocation.CODEC.listOf().optionalFieldOf("work", List.of()).forGetter(Commission::work),
            ResourceLocation.CODEC.fieldOf("reward").forGetter(Commission::reward),
            Codec.INT.optionalFieldOf("count", 1).forGetter(Commission::count),
            Codec.LONG.optionalFieldOf("copper", DEFAULT_COPPER).forGetter(Commission::copper),
            ResourceLocation.CODEC.optionalFieldOf("furnishing").forGetter(Commission::furnishing)
    ).apply(i, Commission::new));

    /** The brief alone, for the rules' judge. */
    public Brief brief() {
        return new Brief(room, minScore, windows, light, furniture, work.stream().map(ResourceLocation::toString).toList());
    }

    /** Everything the surveyed room still lacks for this brief, written for the player; empty when it meets it. */
    public List<Component> missing(Survey s) {
        return brief().shortfalls(s.asRoom()).stream().map(Commission::describe).toList();
    }

    static Component describe(Brief.Shortfall f) {
        return switch (f) {
            case Brief.Shortfall.WrongRoom w -> Component.translatable("exile_commons.commission.missing.room",
                    Component.translatableWithFallback("exile_commons.room." + w.wanted(), w.wanted()));
            case Brief.Shortfall.LowScore l -> Component.translatable("exile_commons.commission.missing.score",
                    String.format("%.1f", l.wanted()), String.format("%.1f", l.had()));
            case Brief.Shortfall.FewWindows w -> Component.translatable("exile_commons.commission.missing.windows", w.wanted());
            case Brief.Shortfall.TooDark d -> Component.translatable("exile_commons.commission.missing.light", d.wanted());
            case Brief.Shortfall.LacksFurniture c -> Component.translatable("exile_commons.commission.missing.furniture",
                    c.wanted(), Component.translatableWithFallback("exile_commons.furniture." + c.category(), c.category()));
            case Brief.Shortfall.LacksWork b -> {
                ResourceLocation id = ResourceLocation.parse(b.block());
                yield Component.translatable("exile_commons.commission.missing.work", Component.translatableWithFallback(
                        "block." + id.getNamespace() + "." + id.getPath(), b.block()));
            }
        };
    }
}
