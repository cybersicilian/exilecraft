import com.cybersicilian.exile_core.client.perf.SceneDepthTarget;
import com.mojang.blaze3d.pipeline.MainTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import java.util.Arrays;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL32C.*;
import static team.lodestar.lodestone.handlers.LodestoneRenderHandler.*;

final class CheckSceneDepth {
    private static final boolean measure = Boolean.getBoolean("fixture.measure");

    private static void sample(String name) throws Exception {
        glFinish();
        assert glGetError() == GL_NO_ERROR : name;
        if (measure) {
            // Finish the same GPU work before each footprint sample. Avoid
            // comparing in-flight transfer buffers with an idle driver.
            Minecraft.main.bindWrite(true);
            for (int i=0; i<16; i++) {
                glClearBufferfv(GL_COLOR, 0, new float[]{.25f,.5f,.75f,1f});
                glFinish();
            }
            assert glGetError() == GL_NO_ERROR : name;
            System.out.println("SNAP " + name);
            System.out.flush();
            if (System.in.read() != 'x') throw new IllegalStateException("missing acknowledgement");
        }
    }

    private static void stencil(boolean combined) throws Exception {
        var field = net.neoforged.neoforge.common.ModConfigSpec.ConfigValue.class.getDeclaredField("cachedValue");
        field.setAccessible(true);
        field.set(net.neoforged.neoforge.common.NeoForgeConfig.CLIENT.useCombinedDepthStencilAttachment, combined);
        Minecraft.main.enableStencil();
    }

    private static void frame(float depth) {
        Minecraft.main.bindWrite(true);
        glClearBufferfv(GL_COLOR, 0, new float[]{.25f,.5f,.75f,1f});
        glClearBufferfv(GL_DEPTH, 0, new float[]{depth});
        render();
    }

    private static void verify(float depth, boolean optimized) {
        var main = Minecraft.main;
        var cache = LODESTONE_DEPTH_CACHE;
        int w = main.width, h = main.height;
        assert cache.width == w && cache.height == h && cache.useDepth;
        assert cache.isStencilEnabled() == main.isStencilEnabled();
        assert (cache.getColorTextureId() == -1) == optimized;
        GlStateManager._bindTexture(cache.getDepthTextureId());
        assert glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_WIDTH) == w;
        assert glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_HEIGHT) == h;
        GlStateManager._bindTexture(0);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, cache.frameBufferId);
        assert glCheckFramebufferStatus(GL_READ_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE;
        float[] pixel = new float[4];
        glReadPixels(w-1,h-1,1,1,GL_DEPTH_COMPONENT,GL_FLOAT,pixel);
        assert Math.abs(pixel[0]-depth) < .0001f : Arrays.toString(pixel);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, main.frameBufferId);
        glReadPixels(w-1,h-1,1,1,GL_RGBA,GL_FLOAT,pixel);
        assert Math.abs(pixel[0]-.25f)<.005 && Math.abs(pixel[1]-.5f)<.005 && Math.abs(pixel[2]-.75f)<.005;
        glBindFramebuffer(GL_READ_FRAMEBUFFER, 0);
        if (!measure) CheckParticle.draw(main, cache.getDepthTextureId(), depth);
        assert glGetError() == GL_NO_ERROR;
    }

    private static long firstUse(boolean optimized) {
        // The first sampler must see the current depth right out to the far corner.
        var cache = LODESTONE_DEPTH_CACHE;
        Minecraft.main.bindWrite(false);
        GlStateManager._viewport(1, 2, 13, 19);
        GlStateManager._bindTexture(Minecraft.main.getColorTextureId());
        GlStateManager._enableScissorTest();
        glScissor(0,0,5,4);
        GlStateManager._depthMask(false);
        GlStateManager._colorMask(false,true,false,true);
        glFinish();
        long start = System.nanoTime();
        int id = cache.getDepthTextureId();
        glFinish();
        long ns = System.nanoTime()-start;
        assert glIsTexture(id);
        assert glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) == Minecraft.main.frameBufferId;
        assert glGetInteger(GL_READ_FRAMEBUFFER_BINDING) == Minecraft.main.frameBufferId;
        assert glGetInteger(GL_TEXTURE_BINDING_2D) == Minecraft.main.getColorTextureId();
        assert glIsEnabled(GL_SCISSOR_TEST) && !glGetBoolean(GL_DEPTH_WRITEMASK);
        int[] values = new int[4];
        glGetIntegerv(GL_VIEWPORT, values);
        assert Arrays.equals(values,new int[]{1,2,13,19});
        glGetIntegerv(GL_COLOR_WRITEMASK, values);
        assert Arrays.equals(values,new int[]{0,1,0,1});
        GlStateManager._disableScissorTest();
        GlStateManager._bindTexture(0);
        GlStateManager._depthMask(true);
        GlStateManager._colorMask(true,true,true,true);
        verify(.375f, optimized);
        return ns;
    }

    private static void run(boolean optimized, int w, int h, int mode) throws Exception {
        Minecraft.main = new MainTarget(w,h);
        if (mode == 1) stencil(false);
        cacheModelViewMatrix(new Matrix4f());
        Minecraft.main.bindWrite(true);
        if (measure) {
            // Prime first-use GL transfer and readback storage on both paths.
            var small = new TextureTarget(32, 32, true, true);
            small.copyDepthFrom(Minecraft.main);
            small.bindWrite(true);
            float[] pixel = new float[4];
            glReadPixels(0,0,1,1,GL_DEPTH_COMPONENT,GL_FLOAT,pixel);
            glReadPixels(0,0,1,1,GL_RGBA,GL_FLOAT,pixel);
            small.destroyBuffers();
            Minecraft.main.bindWrite(true);
            glFinish();
            System.gc();
        }
        sample("start");
        frame(.125f);
        var cache = LODESTONE_DEPTH_CACHE;
        assert (cache instanceof SceneDepthTarget) == optimized;
        if (!measure) {
            Minecraft.main.resize(w+2,h+4,true);
            resize(w+2,h+4);
        }
        frame(.375f);
        glFinish();
        long begin = System.nanoTime();
        for (int n=0; n<24; n++) render();
        glFinish();
        long idle = (System.nanoTime()-begin)/24;
        assert cache.width == (optimized ? 1 : Minecraft.main.width);
        sample("idle");
        long first = firstUse(optimized);
        if (measure) {
            for (int i=0; i<24; i++) frame(.375f);
            verify(.375f, optimized);
        }
        sample("sampled");
        if (mode == 2) stencil(true);
        frame(.75f);
        verify(.75f, optimized);
        if (!measure) {
            Minecraft.main.resize(w+12,h+8,true);
            resize(w+12,h+8);
            frame(.625f);
            verify(.625f, optimized);
        }
        assert cache == LODESTONE_DEPTH_CACHE;
        int texture = cache.getDepthTextureId(), fbo = cache.frameBufferId;
        cache.destroyBuffers();
        LODESTONE_DEPTH_CACHE = null;
        assert !glIsTexture(texture) && !glIsFramebuffer(fbo) && cache.getDepthTextureId() == -1;
        sample("released");
        Minecraft.main.destroyBuffers();
        assert glGetError() == GL_NO_ERROR;
        System.out.printf("PASS depth optimized=%s width=%d mode=%d emptyNs=%d firstNs=%d%n",
                optimized,w,mode,idle,first);
    }

    public static void main(String[] args) throws Exception {
        boolean optimized = args[0].equals("auto");
        glfwInitHint(GLFW_COCOA_MENUBAR,GLFW_FALSE);
        if (!glfwInit()) throw new IllegalStateException("GLFW unavailable");
        long win = 0;
        try {
            glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);
            glfwWindowHint(GLFW_FOCUSED,GLFW_FALSE);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,4);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,1);
            glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT,GLFW_TRUE);
            win = glfwCreateWindow(96,96,"Depth check",0,0);
            if (win == 0) throw new IllegalStateException("No GL context");
            glfwMakeContextCurrent(win);
            GL.createCapabilities();
            RenderSystem.initRenderThread();
            boolean high = Boolean.getBoolean("fixture.high");
            if (measure) run(optimized,high ? 3456 : 1920,high ? 2168 : 1080,0);
            else for (int mode=0; mode<3; mode++) run(optimized,138,112,mode);
        } finally {
            if (win!=0) glfwDestroyWindow(win);
            glfwTerminate();
        }
    }
}
