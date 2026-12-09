package com.cybersicilian.exile_earlywindow;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * A PNG from this jar, uploaded once to its own texture unit. The units start above the twelve Minecraft samples
 * (0 to 11) and the stock window's own (its font and pictures sit at 6 to 9), so neither the window nor the game
 * disturbs them; each draw binds its texture again all the same, since the game owns the GL context after hand-over.
 */
final class Texture {
    final int unit;
    final int width;
    final int height;
    private final int id;

    private Texture(int unit, int id, int width, int height) {
        this.unit = unit;
        this.id = id;
        this.width = width;
        this.height = height;
    }

    /** Loads a resource of this jar; GL's context must be current (it is, inside a painter). */
    static Texture load(String resource, int unit) {
        ByteBuffer file = read(resource);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var w = stack.mallocInt(1);
            var h = stack.mallocInt(1);
            var channels = stack.mallocInt(1);
            ByteBuffer pixels = STBImage.stbi_load_from_memory(file, w, h, channels, 4);
            if (pixels == null) {
                throw new IllegalStateException("Cannot decode " + resource + ": " + STBImage.stbi_failure_reason());
            }
            int previous = GL32C.glGetInteger(GL32C.GL_ACTIVE_TEXTURE);
            int id = GL32C.glGenTextures();
            GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + unit);
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, id);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MIN_FILTER, GL32C.GL_LINEAR);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MAG_FILTER, GL32C.GL_LINEAR);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_S, GL32C.GL_CLAMP_TO_EDGE);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_T, GL32C.GL_CLAMP_TO_EDGE);
            GL32C.glPixelStorei(GL32C.GL_UNPACK_ALIGNMENT, 4);
            GL32C.glTexImage2D(GL32C.GL_TEXTURE_2D, 0, GL32C.GL_RGBA, w.get(0), h.get(0), 0, GL32C.GL_RGBA,
                    GL32C.GL_UNSIGNED_BYTE, pixels);
            STBImage.stbi_image_free(pixels);
            GL32C.glActiveTexture(previous);
            return new Texture(unit, id, w.get(0), h.get(0));
        } finally {
            MemoryUtil.memFree(file);
        }
    }

    /** Binds this texture to its unit, leaving the active unit as it was. */
    void bind() {
        int previous = GL32C.glGetInteger(GL32C.GL_ACTIVE_TEXTURE);
        GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + unit);
        GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, id);
        GL32C.glActiveTexture(previous);
    }

    static ByteBuffer read(String resource) {
        try (InputStream in = Texture.class.getResourceAsStream("/" + resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + resource);
            }
            byte[] bytes = in.readAllBytes();
            ByteBuffer buf = MemoryUtil.memAlloc(bytes.length);
            buf.put(bytes).flip();
            return buf;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
