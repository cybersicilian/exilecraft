package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceMetadata;

/** A bundled static sprite. Keep its base pixels for colour sampling, transparency and model queries. */
final class StaticSprite extends SpriteContents {
    // Zero until the first upload, positive while released, negative once another consumer needs the chain.
    private int released;

    static SpriteContents create(ResourceLocation id, FrameSize frame, NativeImage image, ResourceMetadata metadata) {
        // The Roads More Travelled rewrites its generated mips. Never discard a custom chain.
        if (id.getNamespace().equals("trmt") || !(id.getPath().startsWith("block/") || id.getPath().startsWith("item/"))
                || frame.width() != image.getWidth() || frame.height() != image.getHeight()
                || image.format() != NativeImage.Format.RGBA
                || metadata.getSection(AnimationMetadataSection.SERIALIZER).isPresent())
            return new SpriteContents(id, frame, image, metadata);
        return new StaticSprite(id, frame, image, metadata);
    }

    private StaticSprite(ResourceLocation id, FrameSize frame, NativeImage image, ResourceMetadata metadata) {
        super(id, frame, image, metadata);
    }

    @Override
    public void uploadFirstFrame(int x, int y) {
        prepareUpload();
        super.uploadFirstFrame(x, y);
        // Off-thread NativeImage uploads enqueue render calls which still need the buffers.
        finishUpload(RenderSystem.isOnRenderThread());
    }

    void prepareUpload() {
        if (released > 0) {
            // Use Minecraft's active mip generator, including any renderer patches, exactly once.
            increaseMipLevel(released);
            released = -1;
        }
    }

    void finishUpload(boolean synchronous) {
        if (!synchronous) {
            released = -1;
            return;
        }
        NativeImage[] levels = byMipLevel;
        if (released != 0 || levels.length < 2 || levels[0] != getOriginalImage()) return;
        for (int i = 1; i < levels.length; i++) {
            NativeImage image = levels[i];
            if (image == null || image.getWidth() != width() >> i || image.getHeight() != height() >> i
                    || image.format() != NativeImage.Format.RGBA) return;
        }
        byMipLevel = new NativeImage[]{levels[0]};
        released = levels.length - 1;
        for (int i = 1; i < levels.length; i++) levels[i].close();
    }
}
