package com.cybersicilian.exile_tinkers.assembly.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.renderer.texture.atlas.sources.PalettedPermutations.PalettedSpriteSupplier;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.fml.loading.LoadingModList;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.ArmorTexture;

/**
 * Store only differences from a transparent background of our loose/askew overlays after the real palette loader has run.
 * A tiny transparent sprite ties the table to one atlas generation, including aborted reloads.
 * Never swap a static global table while the previous atlas is being rendered.
 */
public final class InlayAtlas extends SpriteContents {
    private static final ResourceLocation SHEET = ResourceLocation.withDefaultNamespace("textures/atlas/armor_trims.png");
    public static final ResourceLocation KEY = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "deferred_inlays");
    private final Map<ResourceLocation, Pixels> images;
    private final Map<ResourceLocation, WornInlay> used = new HashMap<>();

    private InlayAtlas(Map<ResourceLocation, Pixels> images) {
        super(KEY, new FrameSize(16, 16), new NativeImage(16, 16, true), ResourceMetadata.EMPTY);
        this.images = images;
    }

    public static boolean owned(ResourceLocation id) {
        return id.getNamespace().equals("exile_tinkers") && (id.getPath().startsWith("trims/models/armor/inlay_loose/")
                || id.getPath().startsWith("trims/models/armor/inlay_askew/"));
    }

    public static boolean enabled(ResourceLocation sheet) {
        if (!SHEET.equals(sheet) || !Boolean.parseBoolean(System.getProperty("exilecraft.optimize.inlays", "true"))) return false;
        var file = LoadingModList.get().getModFileById("tconstruct");
        return file != null && file.getMods().stream().anyMatch(m -> "tconstruct".equals(m.getModId())
                && "1.21.1-3.12.1-v1.33-dev".equals(m.getVersion().toString()));
    }

    // The loader schedules each palette independently, waits for all tasks and filters nulls.
    // Close our private copies before those futures can retain an entire atlas of native images.
    public static CompletionStage<List<SpriteContents>> load(
            List<Function<SpriteResourceLoader, SpriteContents>> factories,
            Function<List<Function<SpriteResourceLoader, SpriteContents>>, CompletionStage<List<SpriteContents>>> run) {
        var images = new ConcurrentHashMap<ResourceLocation, Pixels>();
        var tasks = new ArrayList<>(factories);
        for (int i = 0; i < tasks.size(); i++) {
            if (!(tasks.get(i) instanceof PalettedSpriteSupplier source) || !owned(source.permutationLocation())) continue;
            tasks.set(i, loader -> {
                var sprite = source.apply(loader);
                if (sprite == null || !source.permutationLocation().equals(sprite.name())) return sprite;
                Pixels pixels = Pixels.read(sprite);
                if (pixels == null) return sprite;
                sprite.close();
                images.put(source.permutationLocation(), pixels);
                return null;
            });
        }
        // Allocate the native marker only on success. A pack using its ID needs ordinary sprites.
        return run.apply(tasks).thenApply(loaded -> {
            if (images.isEmpty()) return loaded;
            var sprites = new ArrayList<>(loaded);
            if (loaded.stream().anyMatch(sprite -> KEY.equals(sprite.name()))) {
                images.forEach((id, pixels) -> sprites.add(pixels.expand(id)));
            } else {
                sprites.add(new InlayAtlas(images));
            }
            return sprites;
        });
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
    record Pixels(int background, short[] offsets, int[] colors) {
        static Pixels read(SpriteContents sprite) {
            if (!owned(sprite.name()) || sprite.getClass() != SpriteContents.class
                    || sprite.metadata() != ResourceMetadata.EMPTY || sprite.byMipLevel.length != 1
                    || sprite.width() != 64 || sprite.height() != 32) return null;
            NativeImage image = sprite.getOriginalImage();
            if (image.getWidth() != 64 || image.getHeight() != 32 || image.format() != NativeImage.Format.RGBA
                    || sprite.byMipLevel[0] != image) return null;
            // Two direct passes avoid a temporary 8 KiB heap array per variant.
            // Sodium colors transparent texels in the constructor. Encode that exact tint
            // once. Keep zero as a candidate for overlays with a few isolated RGB values.
            int background = -1, differences = 0, nonzero = 0;
            for (int i = 0; i < 2048; i++) {
                int pixel = image.getPixelRGBA(i & 63, i >> 6);
                if (background == -1 && pixel >>> 24 == 0) background = pixel;
                if (background == -1 || pixel != background) differences++;
                if (pixel != 0) nonzero++;
                if (differences > 512 && nonzero > 512) return null;
            }
            if (nonzero < differences) background = 0;
            int count = Math.min(nonzero, differences);
            short[] offsets = new short[count];
            int[] colors = new int[count];
            for (int i = 0, j = 0; i < 2048 && j < count; i++) {
                int pixel = image.getPixelRGBA(i & 63, i >> 6);
                if (pixel == background) continue;
                offsets[j] = (short)i;
                colors[j++] = pixel;
            }
            return new Pixels(background, offsets, colors);
        }

        SpriteContents expand(ResourceLocation id) {
            NativeImage image = new NativeImage(64, 32, background == 0);
            if (background != 0) image.fillRect(0, 0, 64, 32, background);
            for (int i = 0; i < offsets.length; i++)
                image.setPixelRGBA(offsets[i] & 63, offsets[i] >> 6, colors[i]);
            return new SpriteContents(id, new FrameSize(64, 32), image, ResourceMetadata.EMPTY);
        }
    }
}
