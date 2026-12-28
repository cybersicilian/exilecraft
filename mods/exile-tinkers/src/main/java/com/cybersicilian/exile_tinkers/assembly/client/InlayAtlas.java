package com.cybersicilian.exile_tinkers.assembly.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.fml.loading.LoadingModList;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.ArmorTexture;

/**
 * Store only nonzero pixels of our loose/askew overlays after the real palette loader has run.
 * A tiny transparent sprite ties the table to one atlas generation, including aborted reloads.
 * Never swap a static global table while the previous atlas is being rendered.
 */
public final class InlayAtlas extends SpriteContents {
    private static final ResourceLocation SHEET = ResourceLocation.withDefaultNamespace("textures/atlas/armor_trims.png");
    public static final ResourceLocation KEY = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "deferred_inlays");
    private final Map<ResourceLocation, Pixels> images = new HashMap<>();
    private final Map<ResourceLocation, WornInlay> used = new HashMap<>();

    private InlayAtlas() {
        super(KEY, new FrameSize(16, 16), new NativeImage(16, 16, true), ResourceMetadata.EMPTY);
    }

    public static boolean owned(ResourceLocation id) {
        return id.getNamespace().equals("exile_tinkers") && (id.getPath().startsWith("trims/models/armor/inlay_loose/")
                || id.getPath().startsWith("trims/models/armor/inlay_askew/"));
    }

    public static List<SpriteContents> prepare(ResourceLocation sheet, List<SpriteContents> sprites) {
        if (!SHEET.equals(sheet) || !Boolean.parseBoolean(System.getProperty("exilecraft.optimize.inlays", "true"))) return sprites;
        var file = LoadingModList.get().getModFileById("tconstruct");
        if (file == null || file.getMods().stream().noneMatch(m -> "tconstruct".equals(m.getModId())
                && "1.21.1-3.12.1-v1.33-dev".equals(m.getVersion().toString()))) return sprites;
        return pack(sprites);
    }

    static List<SpriteContents> pack(List<SpriteContents> sprites) {
        for (var sprite : sprites) if (KEY.equals(sprite.name())) return sprites;
        var kept = new ArrayList<SpriteContents>(sprites.size());
        InlayAtlas bank = null;
        for (var sprite : sprites) {
            Pixels pixels = Pixels.read(sprite);
            if (pixels == null) {
                kept.add(sprite);
                continue;
            }
            if (bank == null) bank = new InlayAtlas();
            bank.images.put(sprite.name(), pixels);
            sprite.close();
        }
        if (bank == null) return sprites;
        kept.add(bank);
        return kept;
    }

    public ArmorTexture resolve(ResourceLocation id) {
        Pixels pixels = images.get(id);
        if (pixels == null) return null;
        return used.computeIfAbsent(id, key -> new WornInlay(key, pixels, byMipLevel.length - 1));
    }

    @Override public void close() {
        used.values().forEach(WornInlay::retire);
        used.clear();
        images.clear();
        super.close();
    }

    // Keep transparent RGB too. Mip generation may sample it.
    record Pixels(short[] offsets, int[] colors) {
        static Pixels read(SpriteContents sprite) {
            if (!owned(sprite.name()) || sprite.getClass() != SpriteContents.class
                    || sprite.metadata() != ResourceMetadata.EMPTY || sprite.byMipLevel.length != 1
                    || sprite.width() != 64 || sprite.height() != 32) return null;
            NativeImage image = sprite.getOriginalImage();
            if (image.getWidth() != 64 || image.getHeight() != 32 || image.format() != NativeImage.Format.RGBA
                    || sprite.byMipLevel[0] != image) return null;
            int[] rgba = image.getPixelsRGBA();
            int count = 0;
            for (int pixel : rgba) if (pixel != 0) count++;
            if (count > 512) return null;
            short[] offsets = new short[count];
            int[] colors = new int[count];
            for (int i = 0, j = 0; i < rgba.length; i++) {
                if (rgba[i] == 0) continue;
                offsets[j] = (short)i;
                colors[j++] = rgba[i];
            }
            return new Pixels(offsets, colors);
        }

        SpriteContents expand(ResourceLocation id) {
            NativeImage image = new NativeImage(64, 32, true);
            for (int i = 0; i < offsets.length; i++)
                image.setPixelRGBA(offsets[i] & 63, offsets[i] >> 6, colors[i]);
            return new SpriteContents(id, new FrameSize(64, 32), image, ResourceMetadata.EMPTY);
        }
    }
}
