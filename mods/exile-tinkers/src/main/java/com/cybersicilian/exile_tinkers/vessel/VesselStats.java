package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.primitive.StringLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.materials.stats.IMaterialStats;
import slimeknights.tconstruct.library.materials.stats.MaterialStatType;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.tools.stat.ModifierStatsBuilder;

/**
 * The three Tinkers material stat types of a wand or staff (docs/progression/spellcraft.md, Vessels; #736): each part's
 * material carries the Noita stats of its part, read into {@link Vessel}'s records by {@link Vessels#stats}. They feed
 * no Tinkers tool stat ({@code apply} does nothing): a vessel's numbers are its own, shown on the part and the tool.
 * Materials get them in {@code tinkering/materials/stats} (merged across packs), written by
 * {@code mods/exile-tinkers/tools/vessel_stats.py}.
 */
public final class VesselStats {
    private VesselStats() {}

    /** A focus crystal: slots, cards per cast, and the schools it takes (empty: every school). */
    public record Crystal(int capacity, int draw, List<String> schools) implements IMaterialStats {
        public static final MaterialStatsId ID = new MaterialStatsId(ExileTinkers.id("crystal"));
        public static final MaterialStatType<Crystal> TYPE = new MaterialStatType<>(ID, new Crystal(3, 1, List.of()),
                RecordLoadable.create(
                        IntLoadable.FROM_ONE.defaultField("capacity", 3, true, Crystal::capacity),
                        IntLoadable.FROM_ONE.defaultField("draw", 1, true, Crystal::draw),
                        StringLoadable.DEFAULT.list(0).defaultField("schools", List.of(), Crystal::schools),
                        Crystal::new));

        /** The rules' crystal; unknown school ids are dropped (a bad id shows as a school-less crystal). */
        public Vessel.Crystal toRules() {
            Set<School> set = EnumSet.noneOf(School.class);
            schools.forEach(id -> School.byId(id).ifPresent(set::add));
            return new Vessel.Crystal(capacity, Math.min(draw, capacity), set);
        }

        @Override public MaterialStatType<?> getType() { return TYPE; }

        @Override
        public List<Component> getLocalizedInfo() {
            Component schoolsLine = schools.isEmpty()
                    ? Component.translatable("stat.exile_tinkers.schools.any")
                    : Component.literal(String.join(", ", schools.stream()
                            .map(s -> Component.translatable("school.irons_spellbooks." + s).getString()).toList()));
            return List.of(line("capacity", capacity), line("draw", draw),
                    Component.translatable("stat.exile_tinkers.schools").append(": ").withStyle(ChatFormatting.GRAY)
                            .append(schoolsLine.copy().withStyle(ChatFormatting.LIGHT_PURPLE)));
        }

        @Override
        public List<Component> getLocalizedDescriptions() {
            return List.of(desc("capacity"), desc("draw"), desc("schools"));
        }

        @Override public void apply(ModifierStatsBuilder builder, float scale) {}
    }

    /** A shaft: ticks between casts, and degrees each shot may fly off true. */
    public record Shaft(int castDelay, float spread) implements IMaterialStats {
        public static final MaterialStatsId ID = new MaterialStatsId(ExileTinkers.id("shaft"));
        public static final MaterialStatType<Shaft> TYPE = new MaterialStatType<>(ID, new Shaft(10, 2f),
                RecordLoadable.create(
                        IntLoadable.FROM_ZERO.defaultField("cast_delay", 10, true, Shaft::castDelay),
                        FloatLoadable.FROM_ZERO.defaultField("spread", 2f, true, Shaft::spread),
                        Shaft::new));

        public Vessel.Shaft toRules() { return new Vessel.Shaft(castDelay, spread); }

        @Override public MaterialStatType<?> getType() { return TYPE; }

        @Override
        public List<Component> getLocalizedInfo() {
            return List.of(seconds("cast_delay", castDelay), line("spread", String.format("%.1f°", spread)));
        }

        @Override
        public List<Component> getLocalizedDescriptions() { return List.of(desc("cast_delay"), desc("spread")); }

        @Override public void apply(ModifierStatsBuilder builder, float scale) {}
    }

    /** A binding: ticks to recharge after the deck runs out, and the share of each card's Resonance it costs. */
    public record Binding(int recharge, float burn) implements IMaterialStats {
        public static final MaterialStatsId ID = new MaterialStatsId(ExileTinkers.id("vessel_binding"));
        public static final MaterialStatType<Binding> TYPE = new MaterialStatType<>(ID, new Binding(30, 1f),
                RecordLoadable.create(
                        IntLoadable.FROM_ZERO.defaultField("recharge", 30, true, Binding::recharge),
                        FloatLoadable.FROM_ZERO.defaultField("burn", 1f, true, Binding::burn),
                        Binding::new));

        public Vessel.Binding toRules() { return new Vessel.Binding(recharge, Math.max(0.05f, burn)); }

        @Override public MaterialStatType<?> getType() { return TYPE; }

        @Override
        public List<Component> getLocalizedInfo() {
            return List.of(seconds("recharge", recharge), line("burn", Math.round(burn * 100) + "%"));
        }

        @Override
        public List<Component> getLocalizedDescriptions() { return List.of(desc("recharge"), desc("burn")); }

        @Override public void apply(ModifierStatsBuilder builder, float scale) {}
    }

    /** Every vessel stat type, for registration and the stats generator's check. */
    public static final List<MaterialStatType<?>> TYPES = List.of(Crystal.TYPE, Shaft.TYPE, Binding.TYPE);

    static Component line(String key, Object value) {
        return Component.translatable("stat.exile_tinkers." + key).append(": ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.valueOf(value)).withStyle(ChatFormatting.WHITE));
    }

    static Component seconds(String key, int ticks) {
        return line(key, String.format("%.2fs", ticks / 20f));
    }

    private static Component desc(String key) {
        return Component.translatable("stat.exile_tinkers." + key + ".description");
    }
}
