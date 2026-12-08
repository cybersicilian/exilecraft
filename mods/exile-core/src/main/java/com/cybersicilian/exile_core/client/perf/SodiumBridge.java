package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ledger.client.InkLine;
import com.mojang.serialization.Codec;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.caffeinemc.mods.sodium.api.config.option.SteppedValidator;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.config.ConfigManager;
import net.caffeinemc.mods.sodium.client.config.structure.BooleanOption;
import net.caffeinemc.mods.sodium.client.config.structure.EnumOption;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalButtonOption;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalPage;
import net.caffeinemc.mods.sodium.client.config.structure.IntegerOption;
import net.caffeinemc.mods.sodium.client.config.structure.ModOptions;
import net.caffeinemc.mods.sodium.client.config.structure.Option;
import net.caffeinemc.mods.sodium.client.config.structure.OptionGroup;
import net.caffeinemc.mods.sodium.client.config.structure.Page;
import net.caffeinemc.mods.sodium.client.gui.SodiumOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;

/**
 * Sodium's leaves and weather quality, and every page of its video settings as Ledger lines. Only loaded when Sodium
 * is ({@link PerfApplier}, {@link PerfSettings}).
 */
final class SodiumBridge {
    private SodiumBridge() {}

    static String leaves() {
        return PerfSettings.text(SodiumClientMod.options().quality.leavesQuality);
    }

    static String weather() {
        return PerfSettings.text(SodiumClientMod.options().quality.weatherQuality);
    }

    /**
     * Sets either or both (null leaves one as it is) and saves Sodium's file; true when leaves changed (the terrain
     * must be rebuilt).
     */
    static boolean apply(PerfProfiles.SodiumQuality leaves, PerfProfiles.SodiumQuality weather) {
        SodiumOptions o = SodiumClientMod.options();
        if (o.isReadOnly() || (leaves == null && weather == null)) return false;
        boolean leavesChanged = false;
        if (leaves != null) {
            SodiumOptions.LeavesQuality newLeaves = SodiumOptions.LeavesQuality.valueOf(leaves.name());
            leavesChanged = o.quality.leavesQuality != newLeaves;
            o.quality.leavesQuality = newLeaves;
        }
        if (weather != null) o.quality.weatherQuality = SodiumOptions.WeatherQuality.valueOf(weather.name());
        try {
            SodiumOptions.writeToDisk(o);
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Graphics: can't save Sodium's options: {}", e.getMessage());
        }
        return leavesChanged;
    }

    // ---- Its video settings, page by page, in the Ledger's ink ----------------------------------------------------

    /**
     * Every page Sodium's video settings hold (its own and other mods'), gathered into {@link VideoTopic}s: one leaf per
     * topic that has anything, each page a heading in it. Exile's graphics page and the game's options Sight and Comfort
     * already write are left out, and so are the mods {@link VideoTopic#LEFT_OUT}. Each option is wrapped as an
     * {@link OptionInstance} that sets Sodium's option and applies it at once, as the screen's Apply would; a page or
     * button that opens a screen of its own stays a link. {@code shaders}, when there is one, leads the Shaders leaf.
     * Read afresh on each call.
     */
    static List<InkLine.Leaf> pages(List<InkLine> shaders) {
        var config = ConfigManager.CONFIG;
        if (config == null) return List.of();
        config.resetAllOptionsFromBindings();
        Map<VideoTopic, List<InkLine>> topics = new EnumMap<>(VideoTopic.class);
        if (!shaders.isEmpty()) topics.put(VideoTopic.SHADERS, new ArrayList<>(shaders));
        for (ModOptions mod : config.getModOptions()) {
            String id = mod.configId();
            if (id.equals(ExileCore.MODID) || VideoTopic.LEFT_OUT.contains(id)) continue;
            for (Page page : mod.pages()) {
                if (page instanceof ExternalPage && id.equals(VideoTopic.SHADER_MOD)) continue;   // the Shaders leaf's packs
                List<InkLine> lines = page(page);
                if (lines.isEmpty()) continue;
                List<InkLine> topic = topics.computeIfAbsent(VideoTopic.of(id, page.name()), t -> new ArrayList<>());
                topic.add(new InkLine.Head(page.name()));
                topic.addAll(lines);
            }
        }
        List<InkLine.Leaf> out = new ArrayList<>();
        topics.forEach((t, lines) -> out.add(new InkLine.Leaf(t.title(), lines)));
        return out;
    }

    /** One page's lines: its groups, each under its name when it has one; empty when nothing on it is left to show. */
    private static List<InkLine> page(Page page) {
        List<InkLine> lines = new ArrayList<>();
        if (page instanceof ExternalPage ext) {
            lines.add(new InkLine.Link(arrow(ext.name()), null, () -> ext.currentScreenConsumer().accept(Minecraft.getInstance().screen)));
        }
        for (OptionGroup group : page.groups()) {
            List<InkLine> opts = new ArrayList<>();
            for (Option o : group.options()) {
                String key = VideoTopic.key(o.getName());   // null for a literal name; Set.of's contains(null) throws (#2667)
                if (key != null && VideoTopic.ELSEWHERE.contains(key)) continue;
                InkLine line = line(o);
                if (line != null) opts.add(line);
            }
            if (opts.isEmpty()) continue;
            Component name = group.name();
            if (name != null && !name.getString().isBlank() && !name.getString().equals(page.name().getString())) {
                lines.add(new InkLine.Head(name));
            }
            lines.addAll(opts);
        }
        return lines;
    }

    private static Component arrow(Component name) { return Component.literal("→ ").append(name); }

    private static InkLine line(Option o) {
        String caption = o.getName().getString();   // a caption key that is no key reads as itself
        return switch (o) {
            case BooleanOption b -> new InkLine.Opt(OptionInstance.createBoolean(caption, tip(b.getTooltip()),
                    b.getValidatedValue(), v -> set(() -> b.modifyValue(v))), b::isEnabled);
            case IntegerOption i -> new InkLine.Opt(slider(i, caption), i::isEnabled);
            case EnumOption<?> e -> new InkLine.Opt(choice(e, caption), e::isEnabled);
            case ExternalButtonOption x -> new InkLine.Link(arrow(x.getName()), x.getTooltip(),
                    () -> x.getCurrentScreenConsumer().accept(Minecraft.getInstance().screen));
            default -> null;   // a kind of option Sodium adds later is left to its own screen
        };
    }

    /**
     * A stepped integer as a slider over its steps (the option holds the step's index), the value written as Sodium
     * formats it; set when the bead is let go, so a drag does not apply every step.
     */
    private static OptionInstance<Integer> slider(IntegerOption o, String caption) {
        SteppedValidator s = o.getSteppedValidator();
        int min = s.min(), step = Math.max(1, s.step()), steps = (s.max() - min) / step;
        int now = Math.max(0, Math.min(steps, (o.getValidatedValue() - min) / step));
        return new OptionInstance<>(caption, tip(o.getTooltip()), (cap, i) -> Options.genericValueLabel(cap, o.formatValue(min + i * step)),
                new OptionInstance.IntRange(0, steps, false), now, i -> set(() -> o.modifyValue(min + i * step)));
    }

    private static <E extends Enum<E>> OptionInstance<E> choice(EnumOption<E> o, String caption) {
        Class<E> type = o.getEnumClass();
        List<E> allowed = Arrays.stream(type.getEnumConstants()).filter(o::isValueAllowed).toList();
        Codec<E> codec = Codec.STRING.xmap(n -> Enum.valueOf(type, n), Enum::name);
        return new OptionInstance<>(caption, tip(o.getTooltip()), (cap, v) -> o.getElementName(v),
                new OptionInstance.Enum<>(allowed, codec), codec, o.getValidatedValue(), v -> set(() -> o.modifyValue(v)));
    }

    private static <T> OptionInstance.TooltipSupplier<T> tip(Component c) {
        return c == null ? OptionInstance.noTooltip() : OptionInstance.cachedConstantTooltip(c);
    }

    /** Sets one option and applies it, saving Sodium's file and rebuilding what it needs (as the screen's Apply does). */
    private static void set(Runnable change) {
        change.run();
        ConfigManager.CONFIG.applyAllOptions();
    }
}
