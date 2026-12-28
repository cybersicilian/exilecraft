package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/** Client resources for one open book. Live language and recipes follow the active resource packs and level. */
final class GuideSource implements GuideBook.Source {
    private final Minecraft mc = Minecraft.getInstance();

    public Map<String, String> language() { return Language.getInstance().getLanguageData(); }
    public String locale() { return mc.getLanguageManager().getSelected(); }

    public Map<String, String> files(String namespace, String root, String suffix) {
        if (namespace.equals("wildernature") && root.equals("field_guide")) return fieldGuide();
        Map<String, String> files = new TreeMap<>();
        mc.getResourceManager().listResources(root, key -> key.getNamespace().equals(namespace)
                && key.getPath().endsWith(suffix)).forEach((key, resource) -> {
            String path = key.getPath();
            String name = path.substring(root.length() + 1, path.length() - suffix.length());
            try (var reader = resource.openAsReader()) {
                files.put(name, reader.lines().collect(Collectors.joining("\n")));
            } catch (IOException | java.io.UncheckedIOException ex) {
                ExileCore.LOGGER.warn("Unreadable journal page {}", key, ex);
            }
        });
        return files;
    }

    // Wilder Nature ships these as server data. Read the bundled definitions without using the item.
    private Map<String, String> fieldGuide() {
        var root = ModList.get().getModFileById("wildernature").getFile().findResource("data", "wildernature", "field_guide");
        Map<String, String> files = new TreeMap<>();
        try (var paths = Files.list(root)) {
            for (var path : paths.toList()) {
                String name = path.getFileName().toString();
                if (name.endsWith(".json")) files.put(name.substring(0, name.length() - 5), Files.readString(path));
            }
        } catch (IOException ex) {
            ExileCore.LOGGER.warn("Could not load field guide", ex);
        }
        return files;
    }

    public String key(String name) {
        for (var key : mc.options.keyMappings) {
            if (key.getName().equals(name)) return key.getTranslatedKeyMessage().getString();
        }
        return language().getOrDefault(name, GuideBook.label(name.substring(name.lastIndexOf('.') + 1)));
    }

    public String recipe(String name, java.util.function.Consumer<String> resultItem) {
        String fallback = GuideBook.label(name);
        ResourceLocation id = ResourceLocation.tryParse(name);
        if (mc.level == null || id == null) return fallback;
        try {
            var holder = mc.level.getRecipeManager().byKey(id);
            if (holder.isEmpty()) return fallback;
            var recipe = holder.get().value();
            var result = recipe.getResultItem(mc.level.registryAccess());
            if (!result.isEmpty()) resultItem.accept(result.getItemHolder().getRegisteredName());
            String output = result.isEmpty() ? fallback : result.getHoverName().getString();
            var inputs = new java.util.LinkedHashMap<String, Integer>();
            for (var ingredient : recipe.getIngredients()) {
                var options = ingredient.getItems();
                if (options.length > 0) inputs.merge(options[0].getHoverName().getString(), 1, Integer::sum);
            }
            if (inputs.isEmpty()) return output;
            return inputs.entrySet().stream().map(e -> e.getValue() == 1 ? e.getKey() : e.getValue() + " × " + e.getKey())
                    .collect(Collectors.joining(" + ")) + " → " + (result.getCount() > 1 ? result.getCount() + " × " : "") + output;
        } catch (RuntimeException | LinkageError unsupported) {
            return fallback;
        }
    }

    public boolean visible(String requirement) {
        try {
            var progress = Class.forName("com.github.alexmodguy.alexscaves.server.misc.CaveBookProgress");
            Object data = progress.getMethod("getCaveBookProgress", net.minecraft.world.entity.player.Player.class).invoke(null, mc.player);
            return data != null && (boolean) progress.getMethod("isUnlockedFor", String.class).invoke(data, requirement);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }
}
