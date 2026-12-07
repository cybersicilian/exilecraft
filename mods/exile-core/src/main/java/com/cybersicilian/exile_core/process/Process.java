package com.cybersicilian.exile_core.process;

import com.cybersicilian.exile.rules.hints.HintBook;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One diegetic process from the registry ({@code assets/<ns>/exile_processes/*.json}, docs/process-registry.md): where it is
 * worked, what it is for, and its steps. The words are translation keys ({@code exile_core.process.<id>}, {@code .goal},
 * {@code .step.<n>}), so every surface (the how-to card, the Ledger's Processes page, the block's tooltip) says the same
 * thing. {@code hint} is the text key of its how-to card; {@code in} and {@code out} are item ids or {@code #tags}.
 */
public record Process(String id, String family, int act, String skill, List<String> blocks, String hint, String kit,
                      List<String> in, List<String> out, List<String> feeds, int steps) {
    public Process {
        blocks = List.copyOf(blocks);
        in = List.copyOf(in);
        out = List.copyOf(out);
        feeds = List.copyOf(feeds);
    }

    public String key() { return "exile_core.process." + id; }

    public Component name() { return Component.translatable(key()); }

    public Component goal() { return Component.translatable(key() + ".goal"); }

    /** The skill its work trains, by name ({@code waste_management} reads "Waste management"); empty for none. */
    public Component skillName() {
        if (skill.isEmpty()) return Component.empty();
        String words = skill.replace('_', ' ');
        return Component.literal(Character.toUpperCase(words.charAt(0)) + words.substring(1));
    }

    /** Step {@code n}, counted from 1. */
    public Component step(int n) { return Component.translatable(key() + ".step." + n); }

    /** Whether {@code state} is one of the blocks it is worked at: an id, a glob or a {@code #tag}. */
    public boolean worksAt(BlockState state) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        for (String m : blocks) {
            if (!m.startsWith("#")) {
                if (HintBook.glob(m, id)) return true;
                continue;
            }
            ResourceLocation tag = ResourceLocation.tryParse(m.substring(1));
            if (tag != null && state.is(TagKey.create(Registries.BLOCK, tag))) return true;
        }
        return false;
    }
}
