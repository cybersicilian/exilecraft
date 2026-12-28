package com.cybersicilian.exile_core.client.perf;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.neoforged.neoforge.client.textures.SpriteContentsConstructor;

/** Re-Avaritia imports every namespace's misc directory into the block atlas.
 * The two Quark config menus load these faces independently through CubeMap. */
public record PanoramaCopies(SpriteResourceLoader source) implements SpriteResourceLoader {
    public static SpriteResourceLoader filter(SpriteResourceLoader source) {
        return !Boolean.getBoolean("exilecraft.fullAtlas")
                && Boolean.parseBoolean(System.getProperty("exilecraft.optimize.panoramaCopies", "true"))
                ? new PanoramaCopies(source) : source;
    }

    @Override public SpriteContents loadSprite(ResourceLocation id, Resource resource) {
        String path = id.getPath();
        if (path.startsWith("misc/panorama/panorama_") && path.length() == "misc/panorama/panorama_0".length()
                && path.charAt(path.length() - 1) >= '0' && path.charAt(path.length() - 1) <= '5'
                && (id.getNamespace().equals("quark") || id.getNamespace().equals("ascended_quark"))
                && resource.source() != null && resource.sourcePackId().equals("mod/" + id.getNamespace()))
            return null; // SpriteLoader.runSpriteSuppliers filters absent sprites.
        return source.loadSprite(id, resource);
    }

    @Override public SpriteContents loadSprite(ResourceLocation id, Resource resource, SpriteContentsConstructor ctor) {
        return source.loadSprite(id, resource, ctor);
    }
}
