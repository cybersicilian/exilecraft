package com.cybersicilian.exile_wilderness.client.sky;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.zip.CRC32;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;

/** Hidden GL context, actual Minecraft uploads. Uses a test clock for the inactivity threshold. */
public final class CheckDeck {
    private static final long GRACE = 5_000_000_000L;
    private static final Field VBO;
    private static final Field HANDLE;
    private static final ByteBuffer pixels = org.lwjgl.BufferUtils.createByteBuffer(1024 * 1024);

    static {
        try {
            VBO = DeckBuffer.class.getDeclaredField("buffer");
            VBO.setAccessible(true);
            HANDLE = VertexBuffer.class.getDeclaredField("vertexBufferId");
            HANDLE.setAccessible(true);
        } catch (ReflectiveOperationException ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static int id(DeckBuffer deck) throws Exception {
        Object vbo = VBO.get(deck);
        return vbo == null ? 0 : HANDLE.getInt(vbo);
    }

    private static int upload(DeckBuffer deck, boolean sea) throws Exception {
        var builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
        Vec3 c = new Vec3(.8, .85, .9);
        if (sea) DeckMesh.sea(builder, 0, 0, 0, c, 256, 96, 1, (x,z,w) -> {});
        else DeckMesh.underside(builder, 0, 0, 0, c, 256, 96, 1, (x,z) -> 1f);
        MeshData data = builder.buildOrThrow();
        int size = data.vertexBuffer().remaining();
        CRC32 expected = new CRC32();
        expected.update(data.vertexBuffer().duplicate());
        deck.upload(data, 0, 0, 0);
        if (!glIsBuffer(id(deck))) throw new AssertionError("VBO not allocated");
        glBindBuffer(GL_ARRAY_BUFFER, id(deck));
        if (glGetBufferParameteri(GL_ARRAY_BUFFER, GL_BUFFER_SIZE) != size) throw new AssertionError("size");
        pixels.clear().limit(size);
        glGetBufferSubData(GL_ARRAY_BUFFER, 0, pixels);
        CRC32 actual = new CRC32();
        actual.update(pixels);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        if (expected.getValue() != actual.getValue()) throw new AssertionError("upload mismatch");
        return size;
    }

    private static void sample(String name) throws Exception {
        glFinish();
        if (glGetError() != GL_NO_ERROR) throw new AssertionError("GL error at " + name);
        Thread.sleep(300);
        System.out.println("SNAP " + name);
        if (System.in.read() < 0) throw new IOException("recorder closed");
    }

    private static void exercise(boolean measure, boolean on) throws Exception {
        DeckBuffer sea = new DeckBuffer(), underside = new DeckBuffer();
        if (measure) sample("empty");
        int a = upload(sea, true), b = upload(underside, false);
        int first = id(sea), second = id(underside);
        if (measure) {
            System.out.println("UPLOAD " + a + " " + b);
            sample("both");
        }
        if (sea.inactive(0) || sea.inactive(GRACE - 1)) throw new AssertionError("early retirement");
        sea.active();
        if (sea.inactive(GRACE) || sea.inactive(2*GRACE) != on || sea.inactive(3*GRACE))
            throw new AssertionError("return, deadline or duplicate close");
        if (glIsBuffer(first) == on || !glIsBuffer(second)) throw new AssertionError("wrong VBO closed");
        if (measure) sample("oneIdle");
        underside.upload(null, 0, 0, 0);
        if (glIsBuffer(second) == on) throw new AssertionError("null mesh");
        if (measure) sample("bothIdle");
        sea.active();
        if (upload(sea,true) != a || upload(underside,false) != b) throw new AssertionError("return");
        if (measure) sample("returned");
        int last = id(sea), other = id(underside);
        sea.close(); underside.close(); sea.close(); underside.close();
        if (glIsBuffer(last) || glIsBuffer(other)) throw new AssertionError("logout");
        if (measure) sample("closed");
    }

    public static void main(String[] args) throws Exception {
        glfwInitHint(GLFW_COCOA_MENUBAR, GLFW_FALSE);
        if (!glfwInit()) throw new IllegalStateException("GLFW unavailable");
        long win = 0;
        try {
            glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);
            glfwWindowHint(GLFW_FOCUSED,GLFW_FALSE);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,4);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,1);
            glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT,GLFW_TRUE);
            win = glfwCreateWindow(96,96,"Cloud buffer check",0,0);
            if (win == 0) throw new IllegalStateException("no GL context");
            glfwMakeContextCurrent(win);
            GL.createCapabilities();
            RenderSystem.initRenderThread();
            Tesselator.init();
            boolean on = Boolean.parseBoolean(args[0]);
            if (DeckBuffer.RETIRE_UNUSED != on) throw new AssertionError("profile gating");
            System.out.println("DRIVER " + glGetString(GL_VERSION) + " BC7=" + GL.getCapabilities().GL_ARB_texture_compression_bptc);
            for (int i = 0; i < 4; i++) exercise(false, on);
            exercise(true, on);
        } finally {
            if (win != 0) glfwDestroyWindow(win);
            glfwTerminate();
        }
    }
}
