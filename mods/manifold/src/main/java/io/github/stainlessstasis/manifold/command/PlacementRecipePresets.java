package io.github.stainlessstasis.manifold.command;

import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlacementRecipePresets {
    private static final Map<UUID, ResourceLocation> PRESETS = new ConcurrentHashMap<>();

    private PlacementRecipePresets() {}

    public static void set(UUID playerId, ResourceLocation recipeId) {
        PRESETS.put(playerId, recipeId);
    }

    public static void clear(UUID playerId) {
        PRESETS.remove(playerId);
    }

    public static ResourceLocation get(UUID playerId) {
        return PRESETS.get(playerId);
    }
}