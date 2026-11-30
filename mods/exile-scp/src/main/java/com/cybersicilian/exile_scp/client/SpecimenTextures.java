package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.specimen.Specimen;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * A specimen's texture: {@code textures/entity/<name>.png} for the plain form, and
 * {@code textures/entity/<name>_<mutation path>.png} for a mutated one when that file exists (otherwise the plain
 * texture, so a new mutation never shows a missing texture). Lookups are cached; a resource reload clears them.
 */
public final class SpecimenTextures {
    private SpecimenTextures() {}

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();

    public static ResourceLocation forSpecimen(Specimen specimen, String name) {
        String mutation = specimen.mutationId();
        String key = name + "|" + mutation;
        return CACHE.computeIfAbsent(key, k -> resolve(name, mutation));
    }

    private static ResourceLocation resolve(String name, String mutation) {
        ResourceLocation plain = ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID, "textures/entity/" + name + ".png");
        if (mutation.isEmpty()) return plain;
        int colon = mutation.indexOf(':');
        String path = colon < 0 ? mutation : mutation.substring(colon + 1);
        ResourceLocation mutated = ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID,
                "textures/entity/" + name + "_" + path + ".png");
        return Minecraft.getInstance().getResourceManager().getResource(mutated).isPresent() ? mutated : plain;
    }

    static void clear() { CACHE.clear(); }
}
