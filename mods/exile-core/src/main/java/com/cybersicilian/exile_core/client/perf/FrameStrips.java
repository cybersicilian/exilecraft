package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationFrame;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.neoforge.client.textures.SpriteContentsConstructor;

/** One private image and ticker per sprite. Only identical rows of a regular vertical strip may share pixels. */
public record FrameStrips(SpriteResourceLoader source, ResourceManager resources) implements SpriteResourceLoader {
    @Override public SpriteContents loadSprite(ResourceLocation id, Resource resource, SpriteContentsConstructor custom) {
        return source.loadSprite(id, resource, custom);
    }

    @Override public SpriteContents loadSprite(ResourceLocation id, Resource resource) {
        SpriteContents sprite = source.loadSprite(id, resource);
        if (sprite == null || sprite.getClass() != SpriteContents.class || resource.source() == null) return sprite;
        SpriteContents replacement;
        try {
            if (!eligible(id, resource)) return sprite;
            replacement = compact(sprite);
        } catch (RuntimeException unavailable) {
            return sprite;
        }
        if (replacement != sprite) sprite.close();
        return replacement;
    }

    private boolean eligible(ResourceLocation id, Resource resource) {
        String path = id.getPath();
        boolean audited = switch (id.getNamespace()) {
            case "simplehats" -> path.startsWith("item/hats/") && !path.endsWith("_e");
            case "legendary_monsters" -> path.equals("item/soul_great_sword_3d");
            case "createdieselgenerators", "delightfulcreators", "createcafe" ->
                    path.startsWith("block/") && (path.endsWith("_flow") || path.endsWith("_still"));
            case "garnished" -> path.startsWith("fluid/") && (path.endsWith("_flow") || path.endsWith("_still"));
            case "electrodynamics", "nuclearscience" -> path.startsWith("block/model/");
            default -> false;
        };
        if (!audited || !resource.sourcePackId().equals("mod/" + id.getNamespace())) return false;
        ResourceLocation base = id.withPrefix("textures/");
        // Metadata can come from a different pack even if the image is bundled.
        Resource meta = resources.getResource(base.withSuffix(".png.mcmeta")).orElse(null);
        if (meta == null || meta.source() != resource.source()) return false;
        for (String suffix : List.of("_n.png", "_s.png", "_e.png"))
            if (resources.getResource(base.withSuffix(suffix)).isPresent()) return false;
        return true;
    }

    static SpriteContents compact(SpriteContents sprite) {
        NativeImage image = sprite.getOriginalImage();
        int size = sprite.width();
        if (image.format() != NativeImage.Format.RGBA || size != sprite.height() || size != image.getWidth()
                || size < 16 || size > 128 || (size & (size - 1)) != 0 || image.getHeight() % size != 0) return sprite;
        int count = image.getHeight() / size;
        if (count < 3 || count > 64) return sprite;
        var section = sprite.metadata().getSection(AnimationMetadataSection.SERIALIZER).orElse(null);
        if (section == null || section.isInterpolatedFrames() || section.getDefaultFrameTime() < 1) return sprite;
        boolean[] explicit = {false};
        section.forEachFrame((index, time) -> explicit[0] = true);
        if (explicit[0]) return sprite;

        int[] originals = new int[count], order = new int[count];
        int unique = 0;
        for (int i = 0; i < count; i++) {
            int row = 0;
            while (row < unique && !equal(image, size, originals[row], i)) row++;
            if (row == unique) originals[unique++] = i;
            order[i] = row;
        }
        if (unique < 2 || unique == count) return sprite;
        var sequence = new ArrayList<AnimationFrame>(count);
        for (int row : order) sequence.add(new AnimationFrame(row, section.getDefaultFrameTime()));
        var animation = new AnimationMetadataSection(sequence, size, size, section.getDefaultFrameTime(), false);
        var metadata = new Remapped(sprite.metadata(), animation);
        var result = new NativeImage(size, size * unique, false);
        boolean complete = false;
        try {
            for (int row = 0; row < unique; row++)
                image.copyRect(result, 0, originals[row] * size, 0, row * size, size, size, false, false);
            var replacement = new SpriteContents(sprite.name(), new FrameSize(size, size), result, metadata);
            complete = true;
            return replacement;
        } finally {
            if (!complete) result.close();
        }
    }

    private static boolean equal(NativeImage image, int size, int a, int b) {
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++)
            if (image.getPixelRGBA(x, a * size + y) != image.getPixelRGBA(x, b * size + y)) return false;
        return true;
    }

    private record Remapped(ResourceMetadata original, AnimationMetadataSection animation) implements ResourceMetadata {
        @Override @SuppressWarnings("unchecked")
        public <T> Optional<T> getSection(MetadataSectionSerializer<T> key) {
            if (key == AnimationMetadataSection.SERIALIZER) return Optional.of((T) animation);
            return original.getSection(key);
        }
    }
}
