package com.cybersicilian.exile_portals_spike.client;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

/**
 * The unshaded fallback, independent of any shader pack: at the last world stage the window's visible pixels are
 * marked in a mask (depth-tested against the pipeline's own depth texture, whichever framebuffer is bound) and the
 * far mesh is drawn into an offscreen target with a raw GL program; after the pack's final pass (RenderGuiEvent.Pre)
 * the far image is pasted through the mask onto the main framebuffer.
 */
final class Overlay {
    private static int maskFbo = -1, maskTex, farFbo, farTex, farDepth, w, h;
    private static int meshProg = -1, mvpLoc, offLoc, pasteProg, pasteVao;
    private static boolean ready, warned;

    private Overlay() {}

    private static int shader(int type, String src) {
        int s = GL20.glCreateShader(type);
        GL20.glShaderSource(s, src);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) ExilePortalsSpike.LOG.error("portalspike: overlay shader: {}", GL20.glGetShaderInfoLog(s));
        return s;
    }

    private static int program(String vs, String fs, String... attribs) {
        int p = GL20.glCreateProgram();
        GL20.glAttachShader(p, shader(GL20.GL_VERTEX_SHADER, vs));
        GL20.glAttachShader(p, shader(GL20.GL_FRAGMENT_SHADER, fs));
        for (int i = 0; i < attribs.length; i++) GL20.glBindAttribLocation(p, i, attribs[i]);
        GL20.glLinkProgram(p);
        if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) ExilePortalsSpike.LOG.error("portalspike: overlay link: {}", GL20.glGetProgramInfoLog(p));
        return p;
    }

    private static void init() {
        // Vanilla's block vertex layout (and Iris's extended one, which starts the same): Position, Color, UV0, UV2.
        meshProg = program("""
                #version 150
                uniform mat4 mvp; uniform vec3 offset; uniform sampler2D lightmap;
                in vec3 Position; in vec4 Color; in vec2 UV0; in ivec2 UV2;
                out vec4 vColor; out vec2 vUv;
                void main() {
                    gl_Position = mvp * vec4(Position + offset, 1.0);
                    vUv = UV0;
                    vColor = Color * texelFetch(lightmap, clamp(UV2 / 16, ivec2(0), ivec2(15)), 0);
                }""", """
                #version 150
                uniform sampler2D atlas; in vec4 vColor; in vec2 vUv; out vec4 outColor;
                void main() { vec4 c = texture(atlas, vUv) * vColor; if (c.a < 0.1) discard; outColor = vec4(c.rgb, 1.0); }""",
                "Position", "Color", "UV0", "UV2");
        GL20.glUseProgram(meshProg);
        mvpLoc = GL20.glGetUniformLocation(meshProg, "mvp");
        offLoc = GL20.glGetUniformLocation(meshProg, "offset");
        GL20.glUniform1i(GL20.glGetUniformLocation(meshProg, "atlas"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(meshProg, "lightmap"), 2);
        pasteProg = program("""
                #version 150
                out vec2 uv;
                void main() { vec2 p = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2); uv = p; gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0); }""", """
                #version 150
                uniform sampler2D far; uniform sampler2D mask; in vec2 uv; out vec4 outColor;
                void main() { if (texture(mask, uv).r < 0.5) discard; outColor = vec4(texture(far, uv).rgb, 1.0); }""");
        GL20.glUseProgram(pasteProg);
        GL20.glUniform1i(GL20.glGetUniformLocation(pasteProg, "far"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(pasteProg, "mask"), 1);
        GL20.glUseProgram(0);
        pasteVao = GL30.glGenVertexArrays();
    }

    private static int texture(int internal, int format, int type) {
        int t = GL11.glGenTextures();
        GlStateManager._bindTexture(t);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internal, w, h, 0, format, type, (java.nio.ByteBuffer) null);
        return t;
    }

    private static void size(int width, int height) {
        if (maskFbo >= 0 && width == w && height == h) return;
        if (maskFbo >= 0) {
            GL30.glDeleteFramebuffers(new int[]{maskFbo, farFbo});
            GL11.glDeleteTextures(new int[]{maskTex, farTex, farDepth});
        }
        w = width;
        h = height;
        maskTex = texture(GL30.GL_R8, GL30.GL_RED, GL11.GL_UNSIGNED_BYTE);
        farTex = texture(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE);
        farDepth = texture(GL30.GL_DEPTH_COMPONENT32F, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT);
        maskFbo = GL30.glGenFramebuffers();
        farFbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, farFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, farTex, 0);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, farDepth, 0);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, maskFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, maskTex, 0);
    }

    /** At the last world stage: the mask (against the bound framebuffer's depth) and the far image. */
    static void mark(Matrix4f mvp, FarMesh mesh, FarBox box, float x0, float z0, float x1, float z1, float y, float ox, float oy, float oz) {
        if (meshProg < 0) init();
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING), read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        if (draw == 0 || GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE) != GL11.GL_TEXTURE) {
            if (!warned) ExilePortalsSpike.LOG.warn("portalspike: overlay: bound framebuffer {} has no depth texture", draw);
            warned = true;
            return;
        }
        int depthTex = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
        int[] vp = new int[4];
        try (MemoryStack s = MemoryStack.stackPush()) {
            IntBuffer b = s.mallocInt(4);
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, b);
            b.get(vp);
        }
        var main = Minecraft.getInstance().getMainRenderTarget();
        size(main.width, main.height);
        GlStateManager._viewport(0, 0, w, h);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        // The mask: the window quad, depth-tested against the scene's own depth, writes 1.
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, maskFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depthTex, 0);
        GL20.glDrawBuffers(GL30.GL_COLOR_ATTACHMENT0);
        RenderSystem.colorMask(true, true, true, true);
        GL11.glClearColor(0, 0, 0, 0);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RawQuad.floor(mvp, x0, z0, x1, z1, y, 1, 1, 1, 1);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, 0, 0);
        // The far image, with its own depth.
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, farFbo);
        GL20.glDrawBuffers(GL30.GL_COLOR_ATTACHMENT0);
        GL11.glClearColor(WindowRenderer.FAR_AIR[0], WindowRenderer.FAR_AIR[1], WindowRenderer.FAR_AIR[2], 1);
        RenderSystem.depthMask(true);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        RenderSystem.enableCull();
        GlStateManager._glUseProgram(meshProg);
        try (MemoryStack s = MemoryStack.stackPush()) {
            GL20.glUniformMatrix4fv(mvpLoc, false, mvp.get(s.mallocFloat(16)));
        }
        GL20.glUniform3f(offLoc, ox, oy, oz);
        RenderSystem.activeTexture(GL13.GL_TEXTURE2);
        GlStateManager._bindTexture(FarLightmap.id(box.open.ambient(), box.open.skyLight()));
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(Minecraft.getInstance().getTextureManager().getTexture(InventoryMenu.BLOCK_ATLAS).getId());
        for (VertexBuffer vb : mesh.layers.values()) {
            vb.bind();
            vb.draw();
        }
        VertexBuffer.unbind();
        GlStateManager._glUseProgram(0);
        BufferUploader.invalidate();
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        GlStateManager._viewport(vp[0], vp[1], vp[2], vp[3]);
        ready = true;
    }

    /** After the pack's final pass: paste the far image through the mask. */
    static void paste() {
        if (!ready) return;
        ready = false;
        GpuTimer.begin();
        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.colorMask(true, true, true, true);
        GlStateManager._glUseProgram(pasteProg);
        RenderSystem.activeTexture(GL13.GL_TEXTURE1);
        GlStateManager._bindTexture(maskTex);
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(farTex);
        GL30.glBindVertexArray(pasteVao);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        GL30.glBindVertexArray(0);
        GlStateManager._glUseProgram(0);
        BufferUploader.invalidate();
        GpuTimer.end();
    }
}
