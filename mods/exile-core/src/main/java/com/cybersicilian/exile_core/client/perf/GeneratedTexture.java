package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.Consumer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * A generated texture that nobody samples on the CPU after upload. Only for owned, fully painted
 * images. No atlas sprites, animated strips, skins or mod-supplied images. Like DynamicTexture the
 * owner regenerates on invalidation. Never close pixels queued for a later render-thread call.
 */
public final class GeneratedTexture extends AbstractTexture {
    private static final boolean RELEASE = PerfProfiles.launchOption("uploadOnly", PerfProfiles.compact());

    private GeneratedTexture(NativeImage image) {
        try (image) {
            TextureUtil.prepareImage(getId(), image.getWidth(), image.getHeight());
            write(image);
        } catch (RuntimeException | Error failure) {
            releaseId();
            throw failure;
        }
    }

    /** Take ownership of a finished canvas. */
    public static AbstractTexture create(NativeImage image) {
        return RELEASE && RenderSystem.isOnRenderThread() ? new GeneratedTexture(image) : new DynamicTexture(image);
    }

    /** Repaint the same GL allocation without keeping one CPU canvas per cached map. */
    public static AbstractTexture repaint(AbstractTexture previous, int size, Consumer<NativeImage> painter) {
        if (previous instanceof DynamicTexture dynamic) {
            var pixels = java.util.Objects.requireNonNull(dynamic.getPixels(), "Released texture");
            painter.accept(pixels);
            dynamic.upload();
            return dynamic;
        }
        if (previous instanceof GeneratedTexture texture) {
            RenderSystem.assertOnRenderThread();
            try (var canvas = new NativeImage(size, size, false)) {
                painter.accept(canvas);
                texture.write(canvas);
            }
            return texture;
        }
        if (previous != null) throw new IllegalArgumentException("Not a generated texture");
        var image = new NativeImage(size, size, false);
        try {
            painter.accept(image);
        } catch (RuntimeException | Error failure) {
            image.close();
            throw failure;
        }
        return create(image);
    }

    private void write(NativeImage image) {
        bind();
        image.upload(0, 0, 0, false);
    }

    @Override public void load(ResourceManager manager) {}
    @Override public void close() { releaseId(); }
}
