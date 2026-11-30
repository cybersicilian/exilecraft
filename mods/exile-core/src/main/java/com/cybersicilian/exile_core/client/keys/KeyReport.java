package com.cybersicilian.exile_core.client.keys;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * {@code logs/exile-keys.tsv}: every binding in the running game with its key, its default, its mod's own context
 * and the pack rule it got, then every pair Controls still shows in red. {@code pack/tools/keybinds/keybinds.py
 * --report} reads it, so the pack's key table is checked against what the mods really register, not a guess.
 */
final class KeyReport {
    private KeyReport() {}

    static void write(KeyMapping[] mappings, Map<String, ContextualConflict> contexts) {
        KeyMapping[] sorted = mappings.clone();
        Arrays.sort(sorted, Comparator.comparing(KeyMapping::getName));
        StringBuilder out = new StringBuilder("# binding\tcategory\tkey\tmodifier\tdefault_key\tdefault_modifier\tcontext\tpriority\twhen\n");
        for (KeyMapping m : sorted) {
            ContextualConflict c = contexts.get(m.getName());
            out.append(m.getName()).append('\t').append(m.getCategory()).append('\t')
                    .append(m.getKey().getName()).append('\t').append(m.getKeyModifier()).append('\t')
                    .append(m.getDefaultKey().getName()).append('\t').append(m.getDefaultKeyModifier()).append('\t')
                    .append(c == null ? "?" : context(c)).append('\t')
                    .append(c == null ? 0 : c.priority()).append('\t')
                    .append(c == null ? "" : c.when()).append('\n');
        }
        int clashes = 0;
        for (int i = 0; i < sorted.length; i++) {
            for (int j = i + 1; j < sorted.length; j++) {
                if (sorted[i].isUnbound() || !sorted[i].same(sorted[j])) continue;
                out.append("# clash\t").append(sorted[i].getName()).append('\t').append(sorted[j].getName())
                        .append('\t').append(sorted[i].getKey().getName()).append('\n');
                clashes++;
            }
        }
        Path file = FMLPaths.GAMEDIR.get().resolve("logs").resolve("exile-keys.tsv");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, out);
        } catch (IOException ex) {
            ExileCore.LOGGER.warn("Could not write {}: {}", file, ex.getMessage());
        }
        ExileCore.LOGGER.info("Contextual keys: {} bindings, {} with pack rules, {} pairs still shared (see {})",
                sorted.length, contexts.values().stream().filter(c -> c.rule != null).count(), clashes,
                Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().relativize(file.toAbsolutePath()));
    }

    private static String context(ContextualConflict c) {
        return c.original instanceof KeyConflictContext k ? k.name() : c.original.getClass().getName();
    }
}
