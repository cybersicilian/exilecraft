package com.cybersicilian.exile_core.ui.client.dusk;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.Reader;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FastColor;

/**
 * Inks GUI textures as they load ({@link DuskInk}) and remembers which are dusk, so the labels drawn over them can be
 * made readable ({@link DuskText}). {@code assets/exile_core/dusk.json} holds the exceptions, as path prefixes of
 * {@code namespace:textures/...png}: {@code skip} (pictures, not screens), {@code force} (screens the signature
 * misses), and {@code dark} (textures drawn in dusk already, whose labels still need it).
 */
public final class DuskTextures {
    private static final ResourceLocation RULES = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "dusk.json");
    private static final Set<ResourceLocation> INKED = ConcurrentHashMap.newKeySet();
    private static volatile Rules rules;

    private record Rules(List<String> skip, List<String> force, List<String> dark) {
        private static boolean any(List<String> list, String name) {
            if (list != null) for (String prefix : list) if (name.startsWith(prefix)) return true;
            return false;
        }
    }

    private DuskTextures() {}

    /** Whether a texture or sprite shows as dusk: inked here, or drawn that way. */
    public static boolean isDusk(ResourceLocation id) { return INKED.contains(id); }

    /** A whole texture just read from the packs. */
    public static void texture(ResourceManager packs, ResourceLocation id, NativeImage image) {
        String path = id.getPath();
        if (!path.startsWith("textures/") || path.startsWith("textures/item/") || path.startsWith("textures/block/")
                || path.startsWith("textures/entity/") || path.startsWith("textures/particle")) return;
        Rules rules = rules(packs);
        String name = id.toString();
        if (Rules.any(rules.dark, name)) INKED.add(id);
        boolean forced = Rules.any(rules.force, name);
        if (!forced && !(path.contains("gui") || path.contains("screen") || path.contains("jei/"))) return;
        if (!Rules.any(rules.skip, name) && ink(image, false, forced)) INKED.add(id);
    }

    /** A sprite about to be stitched into the GUI atlas. */
    public static void sprite(ResourceManager packs, SpriteContents sprite, NativeImage image) {
        ResourceLocation id = sprite.name();
        String name = id.getNamespace() + ":textures/gui/sprites/" + id.getPath() + ".png";
        Rules rules = rules(packs);
        if (Rules.any(rules.dark, name)) INKED.add(id);
        if (!Rules.any(rules.skip, name) && ink(image, true, Rules.any(rules.force, name))) INKED.add(id);
    }

    private static boolean ink(NativeImage image, boolean sprite, boolean forced) {
        if (image.format() != NativeImage.Format.RGBA) return false;
        int w = image.getWidth(), h = image.getHeight();
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = FastColor.ABGR32.fromArgb32(image.getPixelRGBA(x, y));
        if (!forced && !DuskInk.isGrey(px, w, h, sprite)) return false;
        int[] out = DuskInk.ink(px, w, h, sprite);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (out[i] != px[i]) image.setPixelRGBA(x, y, FastColor.ABGR32.fromArgb32(out[i]));
            }
        }
        return true;
    }

    private static Rules rules(ResourceManager packs) {
        Rules found = rules;
        if (found != null) return found;
        try (Reader in = packs.getResourceOrThrow(RULES).openAsReader()) {
            found = new Gson().fromJson(in, Rules.class);
        } catch (IOException ex) {
            ExileCore.LOGGER.warn("Could not read {}: {}", RULES, ex.getMessage());
            found = new Rules(List.of(), List.of(), List.of());
        }
        return rules = found;
    }
}
