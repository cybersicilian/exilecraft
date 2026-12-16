package com.cybersicilian.exile_core.process;

import com.cybersicilian.exile.rules.hints.HintBook;
import java.util.List;
import java.util.Map;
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
 * thing. {@code hint} is the text key of its how-to card, and {@code cards} those of any other card that teaches it (the one
 * its own block stands on first look, where {@code hint} fires on a pickup); {@code in} and {@code out} are item ids or {@code #tags}.
 * {@code lit} maps the key of the step a block says is next ({@code Tells.key}: {@code load:fuel}, {@code stroke},
 * {@code take}, {@code wait}, {@code blocked}) to the number of the step its card lights (docs/diegetic-tells.md, layer 3).
 * {@code icons} is one item id or {@code #tag} per step, the thing that step is done with or to: the card draws them as
 * its strip and beside each step in place of its number (icons before words); a step with none, or a process with no
 * list, keeps its number.
 */
public record Process(String id, String family, int act, String skill, List<String> blocks, String hint, List<String> cards, String kit,
                      List<String> in, List<String> out, List<String> feeds, int steps, Map<String, Integer> lit,
                      List<String> icons) {
    public Process {
        blocks = List.copyOf(blocks);
        cards = List.copyOf(cards);
        in = List.copyOf(in);
        out = List.copyOf(out);
        feeds = List.copyOf(feeds);
        lit = Map.copyOf(lit);
        icons = List.copyOf(icons);
    }

    /** Step {@code n}'s icon id, counted from 1; empty when it has none. */
    public String icon(int n) { return n >= 1 && n <= icons.size() ? icons.get(n - 1) : ""; }

    /**
     * The step to light for the block's next-step key, counted from 1; 0 when it lights none. A named stroke
     * ({@code stroke:bellows}) not in the map lights what the plain {@code stroke} does.
     */
    public int litStep(String key) {
        int n = lit.getOrDefault(key, key.startsWith("stroke:") ? lit.getOrDefault("stroke", 0) : 0);
        return n >= 1 && n <= steps ? n : 0;
    }

    /** Whether the card with the text key {@code text} teaches this process. */
    public boolean taughtBy(String text) { return text.equals(hint) || cards.contains(text); }

    /** Whether any card that teaches it is among {@code seen}, the Diary's text keys. */
    public boolean met(java.util.Set<String> seen) { return seen.contains(hint) || cards.stream().anyMatch(seen::contains); }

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
