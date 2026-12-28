package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL42;

/** Experiment for synchronous standalone base coats. Never changes an atlas or an existing UV. */
public final class StandaloneBc7 {
    private StandaloneBc7() {}

    static boolean candidate(ResourceLocation id, int width, int height) {
        if (!id.getNamespace().equals("exile_frontier") || width != 1024 || height != 1024) return false;
        return switch (id.getPath()) {
            case "textures/entity/kaplan.png", "textures/entity/mossback_engine.png",
                 "textures/entity/sapper_leviathan.png", "textures/entity/hundredcar.png",
                 "textures/entity/iron_harrier.png", "textures/entity/selenarch.png" -> true;
            default -> false;
        };
    }

    static boolean supported(boolean core, boolean extension, boolean shaders, boolean original) {
        return original && !shaders && (core || extension);
    }

    private static boolean eligible(ResourceManager assets, ResourceLocation id) {
        var caps = GL.getCapabilities();
        if (!caps.OpenGL42 && !caps.GL_ARB_texture_compression_bptc) return false;
        try {
            var resource = assets.getResource(id).orElse(null);
            if (resource == null || resource.source() == null ||
                    !supported(caps.OpenGL42, caps.GL_ARB_texture_compression_bptc, PerfApplier.shadersOn(),
                            resource.sourcePackId().equals("mod/" + id.getNamespace()))) return false;
            String base = id.getPath().substring(0, id.getPath().length() - 4);
            for (String suffix : new String[]{".png.mcmeta", "_n.png", "_s.png"})
                if (assets.getResource(id.withPath(base + suffix)).isPresent()) return false;
            return true;
        } catch (RuntimeException | LinkageError unsupported) {
            return false;
        }
    }

    /** Lossy color must stay inside both bounds. No changes to transparency or cutouts. */
    static boolean acceptable(NativeImage source, NativeImage result) {
        int width = source.getWidth(), height = source.getHeight();
        if (result.getWidth() != width || result.getHeight() != height) return false;
        long error = 0;
        for (int y=0; y<height; y++) for (int x=0; x<width; x++) {
            int a=source.getPixelRGBA(x,y), b=result.getPixelRGBA(x,y);
            if ((a >>> 24) != (b >>> 24)) return false;
            for (int shift=0; shift<24; shift+=8) {
                int d=((a >>> shift)&255) - ((b >>> shift)&255);
                if (Math.abs(d)>32) return false;
                error += d*d;
            }
        }
        return error <= (long) width * height * 3 * 3 * 3;
    }

    /** False hands the still-owned pixels back to SimpleTexture.doLoad for ordinary reallocation. */
    public static boolean upload(ResourceManager assets, ResourceLocation id, int texture,
                                 NativeImage image, boolean blur, boolean clamp) {
        int w=image.getWidth(), h=image.getHeight();
        if (!candidate(id,w,h) || !RenderSystem.isOnRenderThread() || image.format()!=NativeImage.Format.RGBA
                || !eligible(assets,id)) return false;
        // Both transfers require ordinary tightly packed CPU memory, with no pixel buffer offsets.
        if (GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING)!=0 ||
                GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING)!=0 ||
                GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH)!=0 || GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS)!=0 ||
                GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS)!=0) return false;
        int alignment=GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        int target=GL11.GL_TEXTURE_2D;
        try (var copy=new NativeImage(w,h,false)) {
            TextureUtil.prepareImage(texture,0,w,h);
            if (GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)!=texture) return false;
            GL11.glTexImage2D(target,0,GL42.GL_COMPRESSED_RGBA_BPTC_UNORM,w,h,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,0L);
            if (GL11.glGetTexLevelParameteri(target,0,GL11.GL_TEXTURE_INTERNAL_FORMAT)!=GL42.GL_COMPRESSED_RGBA_BPTC_UNORM
                    || GL11.glGetTexLevelParameteri(target,0,GL13.GL_TEXTURE_COMPRESSED)!=GL11.GL_TRUE
                    || GL11.glGetTexLevelParameteri(target,0,GL13.GL_TEXTURE_COMPRESSED_IMAGE_SIZE)!=w*h
                    || GL11.glGetTexLevelParameteri(target,0,GL11.GL_TEXTURE_WIDTH)!=w
                    || GL11.glGetTexLevelParameteri(target,0,GL11.GL_TEXTURE_HEIGHT)!=h) return false;
            image.upload(0,0,0,0,0,w,h,blur,clamp,false,false);
            copy.downloadTexture(0,false);
            return acceptable(image,copy);
        } catch (RuntimeException | LinkageError incompatible) {
            return false;
        } finally {
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT,alignment);
        }
    }
}
