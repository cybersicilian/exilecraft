package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The pack's own client settings ({@code config/exile_*.toml}, each player's switches such as the kill cam and swinging
 * doors) as Ledger lines: every client config an Exile mod registers, a heading each, its switches as ticked boxes, its
 * ranges as ruled sliders and its choices as words, each saved to its file as it is set. A new client config shows up
 * by itself; its lines are named by {@code exile_core.ledger.settings.config.<file>.<path>} (the file's heading by
 * {@code ...config.<file>}), else by the value's own translation key, else by its path in plain words.
 */
final class ConfigInk {
    private ConfigInk() {}

    /** Every Exile client config's settings, in file order. */
    static List<InkLine> lines() {
        List<InkLine> out = new ArrayList<>();
        ModConfigs.getConfigSet(ModConfig.Type.CLIENT).stream()
                .filter(m -> m.getModId().startsWith("exile") && m.getSpec() instanceof ModConfigSpec s && s.isLoaded())
                .sorted(Comparator.comparing(ModConfig::getFileName))
                .forEach(m -> {
                    String file = file(m);
                    out.add(new InkLine.Head(Component.translatable(name(key(file, null), file))));
                    ModConfigSpec spec = (ModConfigSpec) m.getSpec();
                    values(spec.getValues(), v -> {
                        OptionInstance<?> o = option(spec, file, v);
                        if (o != null) out.add(InkLine.opt(o));
                    });
                });
        return out;
    }

    private static String file(ModConfig m) {
        String f = m.getFileName();
        f = f.substring(f.lastIndexOf('/') + 1);
        return f.endsWith(".toml") ? f.substring(0, f.length() - 5) : f;
    }

    private static void values(UnmodifiableConfig c, java.util.function.Consumer<ModConfigSpec.ConfigValue<?>> each) {
        for (Object v : c.valueMap().values()) {
            if (v instanceof ModConfigSpec.ConfigValue<?> cv) each.accept(cv);
            else if (v instanceof UnmodifiableConfig inner) values(inner, each);
        }
    }

    private static String key(String file, List<String> path) {
        return "exile_core.ledger.settings.config." + file + (path == null ? "" : "." + String.join(".", path));
    }

    /** The first of: the Ledger's key, the value's own key, the path in words. */
    private static String name(String ours, String fallback) {
        if (I18n.exists(ours)) return ours;
        return fallback;
    }

    private static String words(List<String> path) {
        String s = String.join(" ", path).replaceAll("([a-z])([A-Z])", "$1 $2").replace('_', ' ').toLowerCase(Locale.ROOT);
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** A value as an option; null for what a page does not set (lists, strings, unbounded numbers). */
    @SuppressWarnings("unchecked")   // each cast follows the type of the value read from the spec
    private static OptionInstance<?> option(ModConfigSpec spec, String file, ModConfigSpec.ConfigValue<?> v) {
        ModConfigSpec.ValueSpec vs = v.getSpec();
        String own = vs.getTranslationKey();
        String caption = name(key(file, v.getPath()), own != null && I18n.exists(own) ? own : words(v.getPath()));
        String comment = vs.getComment();
        Object now = v.get();
        if (now instanceof Boolean b) {
            ModConfigSpec.ConfigValue<Boolean> bv = (ModConfigSpec.ConfigValue<Boolean>) v;
            return OptionInstance.createBoolean(caption, tip(comment), b, x -> save(spec, bv, x));
        }
        if (now instanceof Integer i && vs.getRange() != null) {
            ModConfigSpec.Range<Integer> r = vs.getRange();
            ModConfigSpec.ConfigValue<Integer> iv = (ModConfigSpec.ConfigValue<Integer>) v;
            boolean time = caption.equals("exile_core.ledger.settings.config.exile_core-motion.swing.ticks")
                    || caption.equals("exile_core.ledger.settings.config.exile_core-killcam.ticks");
            return new OptionInstance<>(caption, tip(comment), (cap, x) -> time
                    ? Options.genericValueLabel(cap, Component.literal(PhysicalUnits.duration(x)))
                    : Options.genericValueLabel(cap, x.intValue()),
                    new OptionInstance.IntRange(r.getMin(), r.getMax(), false), i, x -> save(spec, iv, x));
        }
        if (now instanceof Enum<?> e) return choice(spec, caption, comment, (ModConfigSpec.ConfigValue<Enum<?>>) v, e);
        return null;
    }

    private static <T> OptionInstance.TooltipSupplier<T> tip(String comment) {
        return comment == null || comment.isBlank() ? OptionInstance.noTooltip()
                : OptionInstance.cachedConstantTooltip(Component.literal(comment.lines().findFirst().orElse("")));
    }

    /** A choice among an enum's values; the words are the constants' names in plain case. */
    private static OptionInstance<Enum<?>> choice(ModConfigSpec spec, String caption, String comment, ModConfigSpec.ConfigValue<Enum<?>> v, Enum<?> now) {
        Enum<?>[] all = now.getDeclaringClass().getEnumConstants();
        Codec<Enum<?>> codec = Codec.STRING.xmap(s -> Arrays.stream(all).filter(c -> c.name().equals(s)).findFirst().orElse(now), Enum::name);
        return new OptionInstance<>(caption, tip(comment), (cap, x) -> Component.literal(words(List.of(x.name()))),
                new OptionInstance.Enum<>(List.of(all), codec), codec, now, x -> save(spec, v, x));
    }

    private static <T> void save(ModConfigSpec spec, ModConfigSpec.ConfigValue<T> v, T x) {
        v.set(x);
        spec.save();
    }
}
