import com.cybersicilian.exile.compat.ars.SkyDepth;
import com.hollingsworth.arsnouveau.client.ClientInfo;
import com.hollingsworth.arsnouveau.client.SkyTextureHandler;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL32C.*;

final class CheckSkyDepth {
    private static final boolean measure = Boolean.getBoolean("fixture.measure");

    private static void sample(String stage) throws Exception {
        Minecraft.main.bindWrite(true);
        glFinish();
        assert glGetError() == GL_NO_ERROR : stage;
        if (!measure) return;
        for (int i=0; i<16; i++) {
            glClearBufferfv(GL_COLOR, 0, new float[]{.25f,.5f,.75f,1f});
            glFinish();
        }
        System.out.println("SNAP " + stage);
        System.out.flush();
        if (System.in.read() != 'x') throw new IllegalStateException("missing acknowledgement");
    }

    static void depthSize(TextureTarget target, boolean small) {
        GlStateManager._bindTexture(target.getDepthTextureId());
        assert glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_WIDTH) == (small ? 1 : target.width);
        assert glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_HEIGHT) == (small ? 1 : target.height);
        GlStateManager._bindTexture(0);
    }

    static void paint(TextureTarget target, float value) {
        target.bindWrite(true);
        glClearBufferfv(GL_COLOR, 0, new float[]{.25f,.5f,.75f,1f});
        glClearBufferfv(GL_DEPTH, 0, new float[]{value});
        float[] pixel = new float[4];
        glReadPixels(target.width-1, target.height-1, 1, 1, GL_DEPTH_COMPONENT, GL_FLOAT, pixel);
        assert Math.abs(pixel[0] - value) < .0001f : Arrays.toString(pixel);
        glFinish();
    }

    static int[] color(TextureTarget target) {
        int[] pixels = new int[target.width * target.height];
        GlStateManager._bindTexture(target.getColorTextureId());
        glGetTexImage(GL_TEXTURE_2D, 0, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
        GlStateManager._bindTexture(0);
        return pixels;
    }

    static long transition(boolean draw) {
        Minecraft.main.bindWrite(true);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, 0);
        int texture = Minecraft.main.getColorTextureId();
        GlStateManager._bindTexture(texture);
        int buffer = glGenBuffers();
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, buffer);
        glFinish();
        long start = System.nanoTime();
        SkyDepth.beforeSky(draw);
        glFinish();
        long time = System.nanoTime() - start;
        assert glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) == Minecraft.main.frameBufferId;
        assert glGetInteger(GL_READ_FRAMEBUFFER_BINDING) == 0;
        assert glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING) == buffer;
        assert glGetInteger(GL_TEXTURE_BINDING_2D) == texture;
        GlStateManager._bindTexture(0);
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
        glDeleteBuffers(buffer);
        assert glGetError() == GL_NO_ERROR;
        return time;
    }

    static void run(String mode, int w, int h) throws Exception {
        boolean optimized = mode.equals("auto");
        System.setProperty("exilecraft.optimize.caveSwap", String.valueOf(!mode.equals("off")));
        LoadingModList.installed = Map.of(
                "ars_nouveau", new ModFileInfo(List.of(CheckOptimizationOptions.mod("ars_nouveau",
                        mode.equals("mod") ? "5.13.6" : "5.13.5"))),
                "neoforge", new ModFileInfo(List.of(CheckOptimizationOptions.mod("neoforge",
                        mode.equals("loader") ? "21.1.268" : "21.1.267"))));
        Minecraft.main = new TextureTarget(64, 64, true, true);
        SkyTextureHandler.setupRenderTarget(64, 64);
        paint(ClientInfo.skyRenderTarget, .5f);
        transition(false);
        transition(true);
        ClientInfo.skyRenderTarget.destroyBuffers();
        ClientInfo.skyRenderTarget = null;
        if (measure) System.gc();
        sample("start");

        SkyTextureHandler.setupRenderTarget(w, h);
        TextureTarget target = ClientInfo.skyRenderTarget;
        int depth = target.getDepthTextureId(), color = target.getColorTextureId(), fbo = target.frameBufferId;
        paint(target, .625f);
        int[] reference = measure ? null : color(target);
        sample("active");
        long sleep = transition(false);
        for (int i = 0; i < 64; i++) SkyDepth.beforeSky(false);
        depthSize(target, optimized);
        if (!measure) assert Arrays.equals(reference, color(target));
        sample("idle");
        long wake = transition(true);
        SkyDepth.beforeSky(true);
        depthSize(target, false);
        assert depth == target.getDepthTextureId() && color == target.getColorTextureId() && fbo == target.frameBufferId;
        if (!measure) assert Arrays.equals(reference, color(target));
        paint(target, .375f);
        sample("wake");

        if (!measure) {
            transition(false);
            depthSize(target, false);
            paint(target, .25f);
            SkyTextureHandler.setupRenderTarget(w+1,h+2);
            assert target.frameBufferId == -1;
            target = ClientInfo.skyRenderTarget;
            transition(true);
            paint(target, .75f);
            transition(false);
            depthSize(target, optimized);
            var field = net.neoforged.neoforge.common.ModConfigSpec.ConfigValue.class.getDeclaredField("cachedValue");
            field.setAccessible(true);
            field.set(net.neoforged.neoforge.common.NeoForgeConfig.CLIENT.useCombinedDepthStencilAttachment, true);
            target.enableStencil();
            transition(true);
            transition(false);
            assert target.isStencilEnabled();
            depthSize(target, false);
            paint(target, .125f);
        }
        depth = target.getDepthTextureId();
        target.destroyBuffers();
        ClientInfo.skyRenderTarget = null;
        SkyDepth.beforeSky(false);
        assert !glIsTexture(depth) && target.frameBufferId == -1;
        sample("released");
        Minecraft.main.destroyBuffers();
        assert glGetError() == GL_NO_ERROR;
        System.out.printf("PASS sky optimized=%s mode=%s width=%d compact=%s sleepNs=%d wakeNs=%d%n",
                optimized, mode, w, Boolean.getBoolean("exilecraft.compact"), sleep, wake);
    }

    public static void main(String[] args) throws Exception {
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
            win = glfwCreateWindow(96,96,"Sky depth check",0,0);
            if (win == 0) throw new IllegalStateException("No GL context");
            glfwMakeContextCurrent(win);
            GL.createCapabilities();
            RenderSystem.initRenderThread();
            boolean high = Boolean.getBoolean("fixture.high");
            if (measure) run(args[0], high ? 3456 : 1920, high ? 2168 : 1080);
            else {
                for (String mode : List.of("auto","off","mod","loader")) run(mode,513,287);
                run("auto", 1920, 1080);
                run("auto", 3456, 2168);
            }
        } finally {
            if (win != 0) glfwDestroyWindow(win);
            glfwTerminate();
        }
    }
}
