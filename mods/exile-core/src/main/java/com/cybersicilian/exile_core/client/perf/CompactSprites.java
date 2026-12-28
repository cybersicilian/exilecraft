package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.SpriteBudget;
import com.cybersicilian.exile.rules.perf.SpriteBudget.Coverage;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.neoforge.client.textures.SpriteContentsConstructor;

/** Use a smaller Minecraft mip as the base level, before stitching or allocating the atlas. */
public record CompactSprites(SpriteResourceLoader source, SpriteBudget budget) implements SpriteResourceLoader {
    @Override
    public SpriteContents loadSprite(ResourceLocation id, Resource resource) {
        String path = id.getPath();
        if (!path.startsWith("block/") && !path.startsWith("item/") && !path.startsWith("misc/panorama/")
                && !extraAtlasCopy(id, resource)) return source.loadSprite(id, resource);
        return source.loadSprite(id, resource, this::sprite);
    }

    // Other mods add entire legacy directories to the block atlas, including UI and overlay sheets.
    // Only reduce known object textures from the supplying mod. Never change a separate render texture.
    private static boolean extraAtlasCopy(ResourceLocation id, Resource resource) {
        String path = id.getPath();
        boolean allowed = switch (id.getNamespace()) {
            case "apotheosis" -> path.equals("blocks/basic_gem_case") || path.equals("blocks/ender_gem_case")
                    || path.equals("blocks/gem_case") || path.equals("blocks/gem_cutting_table");
            case "weather2" -> path.equals("blocks/wind_vane") || path.equals("blocks/te/wind_vane")
                    || path.equals("blocks/wind_turbine") || path.equals("blocks/te/wind_turbine");
            case "celestisynth" -> path.equals("misc/keres_carnage_0") || path.equals("misc/keres_carnage_2");
            case "immersiveengineering" -> path.equals("misc/wiring");
            default -> false;
        };
        return allowed && resource.source() != null && ("mod/" + id.getNamespace()).equals(resource.sourcePackId());
    }

    /** A mod supplying its own constructor can depend on the original pixel grid. */
    @Override
    public SpriteContents loadSprite(ResourceLocation id, Resource resource, SpriteContentsConstructor constructor) {
        return source.loadSprite(id, resource, constructor);
    }

    private SpriteContents sprite(ResourceLocation id, FrameSize frame, NativeImage image, ResourceMetadata metadata) {
        int steps = budget.reductions(image.getWidth(), image.getHeight(), frame.width(), frame.height());
        if (steps == 0 || metadata.getSection(AnimationMetadataSection.SERIALIZER).isPresent()
                || image.format() != NativeImage.Format.RGBA)
            return new SpriteContents(id, frame, image, metadata);

        NativeImage current = image;
        try {
            var base = coverage(image);
            for (int i = 0; i < steps; i++) {
                boolean withinBudget = Math.max(current.getWidth(), current.getHeight()) <= budget.maxEdge();
                NativeImage next = MipmapGenerator.generateMipLevels(new NativeImage[]{current}, 1)[1];
                try {
                    if (!coverage(next).preserves(base, withinBudget)) break;
                    current.close();
                    current = next;
                } finally {
                    if (current != next) next.close();
                }
            }
            return new SpriteContents(id, new FrameSize(current.getWidth(), current.getHeight()), current, metadata);
        } catch (RuntimeException | Error failure) {
            current.close();
            throw failure;
        }
    }

    private static Coverage coverage(NativeImage image) {
        int w = image.getWidth(), h = image.getHeight();
        int visible = 0, cutout = 0, solid = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int alpha = image.getPixelRGBA(x, y) >>> 24;
                if (alpha != 0) visible++;
                if (alpha >= 26) cutout++;
                if (alpha >= 128) solid++;
            }
        }
        return new Coverage(w * h, visible, cutout, solid);
    }
}
