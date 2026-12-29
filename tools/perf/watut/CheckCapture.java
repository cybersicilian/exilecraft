package com.cybersicilian.exile_core.client.perf;

import com.corosus.watut.client.screen.ScreenParticleRenderer;
import com.corosus.watut.config.ConfigServerControlledSyncedToClient;
import com.corosus.watut.mixin.client.PostChainResize;
import com.mojang.blaze3d.pipeline.MainTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL32C.*;

public final class CheckCapture {
    private static final boolean measure = Boolean.getBoolean("fixture.measure");
    private static final ByteArrayOutputStream images = new ByteArrayOutputStream();
    private static ScreenParticleRenderer renderer;
    private static int program;
    private static final java.lang.management.ThreadMXBean timer =
            java.lang.management.ManagementFactory.getThreadMXBean();
    private static long submitNs, cpuNs;

    private static long cpuTime() {
        return timer.isCurrentThreadCpuTimeSupported() ? timer.getCurrentThreadCpuTime() : -1;
    }

    private static void shader(int kind, String text) {
        int shader = glCreateShader(kind);
        glShaderSource(shader, text);
        glCompileShader(shader);
        assert glGetShaderi(shader, GL_COMPILE_STATUS) != 0 : glGetShaderInfoLog(shader);
        glAttachShader(program, shader);
        glDeleteShader(shader);
    }

    private static void loadShader() throws Exception {
        program = glCreateProgram();
        shader(GL_VERTEX_SHADER, """
            #version 150
            out vec2 texCoord0;
            uniform vec2 crop;
            void main() {
                vec2 uv = vec2(gl_VertexID == 1 ? 2.0 : 0.0, gl_VertexID == 2 ? 2.0 : 0.0);
                texCoord0 = (uv - 0.5) * crop + 0.5;
                gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
            }
            """);
        try (var in = CheckCapture.class.getResourceAsStream("/assets/watut/shaders/core/position_tex_blur_horizontal.fsh")) {
            shader(GL_FRAGMENT_SHADER, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        glLinkProgram(program);
        assert glGetProgrami(program, GL_LINK_STATUS) != 0 : glGetProgramInfoLog(program);
    }

    // A synthetic two-color screen. Only the input to the scaled preview changes.
    private static long draw(int w, int h) {
        var src = renderer.getMainRenderTarget();
        var dst = renderer.getMainRenderTargetScaledDown();
        Minecraft.main.unbindWrite();
        glFinish();
        long cpu = cpuTime(), begin = System.nanoTime();
        renderer.bind();
        submitNs = System.nanoTime()-begin;
        cpuNs = cpu < 0 ? -1 : cpuTime()-cpu;
        glFinish();
        long elapsed = System.nanoTime() - begin;
        assert glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) == src.frameBufferId;
        assert src.width == w && src.height == h && src.useDepth;
        assert dst.width == renderer.widthScaledDown && dst.height == renderer.heightScaledDown;
        glClearBufferfv(GL_COLOR,0,new float[]{1,0,0,1});
        glClearBufferfv(GL_DEPTH,0,new float[]{.375f});
        GlStateManager._enableScissorTest();
        glScissor(w/2,0,w,h);
        glClearBufferfv(GL_COLOR,0,new float[]{0,1,0,1});
        GlStateManager._disableScissorTest();
        float[] pixel = new float[4];
        glReadPixels(w-1,h-1,1,1,GL_DEPTH_COMPONENT,GL_FLOAT,pixel);
        assert Math.abs(pixel[0]-.375f) < .0001f;
        renderer.unbind();
        renderer.bindScaledDown();
        glClearBufferfv(GL_COLOR,0,new float[]{0,0,0,0});
        glClearBufferfv(GL_DEPTH,0,new float[]{1});
        glUseProgram(program);
        glUniform1i(glGetUniformLocation(program,"Sampler0"),0);
        glUniform1f(glGetUniformLocation(program,"blurLevel"),1);
        glUniform2f(glGetUniformLocation(program,"crop"),(float)dst.width/w,(float)dst.height/h);
        GlStateManager._bindTexture(src.getColorTextureId());
        glDrawArrays(GL_TRIANGLES,0,3);
        GlStateManager._bindTexture(0);
        glUseProgram(0);
        int[] pixels = new int[dst.width*dst.height];
        glReadPixels(0,0,dst.width,dst.height,GL_RGBA,GL_UNSIGNED_INT_8_8_8_8_REV,pixels);
        assert (pixels[0]&255)>230 && ((pixels[pixels.length-1]>>>8)&255)>230;
        assert (pixels[dst.width/2]&255)>0 && ((pixels[dst.width/2]>>>8)&255)>0;
        for (int p : pixels) for (int i=0;i<32;i+=8) images.write(p>>>i);
        renderer.unbindScaledDown();
        Minecraft.main.bindWrite(true);
        assert glGetError() == GL_NO_ERROR;
        return elapsed;
    }

    private static void sample(String stage) throws Exception {
        if (!measure) return;
        Minecraft.main.bindWrite(true);
        for (int i=0;i<12;i++) {
            glClearBufferfv(GL_COLOR,0,new float[]{.25f,.5f,.75f,1});
            glFinish();
        }
        assert glGetError()==GL_NO_ERROR;
        System.out.println("SNAP " + stage);
        System.out.flush();
        if (System.in.read() != 'x') throw new IllegalStateException("missing acknowledgement");
    }

    private static void run(boolean auto, int w, int h) throws Exception {
        Minecraft.main = new MainTarget(w,h);
        renderer = ScreenParticleRenderer.getInstance();
        var hook = new PostChainResize() {};
        Method resize = PostChainResize.class.getDeclaredMethod("resize", int.class, int.class, CallbackInfo.class);
        resize.setAccessible(true);
        ConfigServerControlledSyncedToClient.dynamicGuiShowClientsEntireScreen = false;
        Minecraft.main.bindWrite(true);
        System.gc();
        sample("start");
        glFinish();
        long begin = System.nanoTime();
        for (int n=0;n<5;n++) resize.invoke(hook,w,h,null);
        glFinish();
        long resizeNs = System.nanoTime()-begin;
        var src = renderer.getMainRenderTarget();
        var dst = renderer.getMainRenderTargetScaledDown();
        assert (src instanceof CaptureTarget)==auto && !(dst instanceof CaptureTarget);
        assert src.width==(auto?1:w) && src.height==(auto?1:h);
        assert renderer.width == w && renderer.height == h;
        assert dst.width==256 && dst.height==256;
        int[] viewport = new int[4];
        glGetIntegerv(GL_VIEWPORT,viewport);
        assert viewport[2]==w && viewport[3]==h;
        sample("idle");
        long first = draw(w,h), firstSubmit = submitNs, firstCpu = cpuNs;
        int texture = src.getColorTextureId();
        resize.invoke(hook,w,h,null);
        if (auto) assert texture==src.getColorTextureId();
        long warm = draw(w,h);
        sample("active");
        long later = System.nanoTime()+12_000_000_000L;
        assert CaptureTarget.mayRelease(true,false,3_999_999L);
        assert !CaptureTarget.mayRelease(true,false,4_000_000L);
        assert !CaptureTarget.mayRelease(true,true,1L);
        assert CaptureTarget.mayRelease(false,true,99_000_000L);
        CaptureTarget.releaseIdle(System.nanoTime(),false,true);
        CaptureTarget.releaseIdle(later,true,true);
        assert src.width==w;
        renderer.bind();
        CaptureTarget.releaseIdle(later,false,true);
        assert src.width==w;
        renderer.unbind();
        Minecraft.main.bindWrite(true);
        GlStateManager._bindTexture(src.getColorTextureId());
        CaptureTarget.releaseIdle(later,false,true);
        assert src.width==w;
        GlStateManager._bindTexture(Minecraft.main.getColorTextureId());
        long cpu = cpuTime();
        begin=System.nanoTime();
        CaptureTarget.releaseIdle(later,false,true);
        long trimSubmit = System.nanoTime()-begin, trimCpu = cpu < 0 ? -1 : cpuTime()-cpu;
        glFinish();
        long trim = System.nanoTime()-begin;
        assert src.width==(auto?1:w);
        assert glGetInteger(GL_TEXTURE_BINDING_2D)==Minecraft.main.getColorTextureId();
        assert glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)==Minecraft.main.frameBufferId;
        GlStateManager._bindTexture(0);
        sample("trimmed");
        long resume = draw(w,h), resumeSubmit = submitNs, resumeCpu = cpuNs;
        if (!measure) {
            // Clipping or a write mask would let old pixels survive a partial reset.
            for (int mode=0;mode<3;mode++) {
                if (mode==0) GlStateManager._enableScissorTest();
                if (mode==1) GlStateManager._depthMask(false);
                if (mode==2) GlStateManager._colorMask(true,false,true,true);
                assert !TargetBindings.resetIfUnchanged(src,w,h,true);
                resize.invoke(hook,w,h,null);
                GlStateManager._disableScissorTest();
                GlStateManager._depthMask(true);
                GlStateManager._colorMask(true,true,true,true);
                draw(w,h);
            }
            ConfigServerControlledSyncedToClient.dynamicGuiShowClientsEntireScreen=true;
            resize.invoke(hook,w+12,h+8,null);
            assert dst.width==w+12 && dst.height==h+8;
            draw(w+12,h+8);
            CaptureTarget.releaseIdle(System.nanoTime()+12_000_000_000L,false,true);
            ConfigServerControlledSyncedToClient.dynamicGuiShowClientsEntireScreen=false;
            resize.invoke(hook,w+24,h+16,null);
            assert dst.width==256 && src.width==(auto?1:w+24);
            draw(w+24,h+16);
            var borrowed = new MainTarget(44,41);
            renderer.setMainRenderTarget(borrowed);
            renderer.bind();
            assert glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)==borrowed.frameBufferId;
            renderer.unbind();
            renderer.setMainRenderTarget(src);
            borrowed.destroyBuffers();
        }
        int input = src.getColorTextureId(), output = dst.getColorTextureId();
        src.destroyBuffers();
        dst.destroyBuffers();
        CaptureTarget.releaseIdle(System.nanoTime()+12_000_000_000L,false,true);
        assert !glIsTexture(input) && !glIsTexture(output);
        sample("released");
        Minecraft.main.destroyBuffers();
        assert glGetError()==GL_NO_ERROR;
        System.out.printf("PASS capture optimized=%s resizeNs=%d firstNs=%d warmNs=%d trimNs=%d resumeNs=%d "
                        + "firstSubmit=%d firstCpu=%d trimSubmit=%d trimCpu=%d resumeSubmit=%d resumeCpu=%d%n",
                auto,resizeNs,first,warm,trim,resume,firstSubmit,firstCpu,trimSubmit,trimCpu,resumeSubmit,resumeCpu);
    }

    public static void main(String[] args) throws Exception {
        glfwInitHint(GLFW_COCOA_MENUBAR,GLFW_FALSE);
        if (!glfwInit()) throw new IllegalStateException("GLFW unavailable");
        long window = 0;
        try {
            glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);
            glfwWindowHint(GLFW_FOCUSED,GLFW_FALSE);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,4);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,1);
            glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT,GLFW_TRUE);
            window = glfwCreateWindow(96,96,"WATUT",0,0);
            if (window==0) throw new IllegalStateException("No GL context");
            glfwMakeContextCurrent(window);
            GL.createCapabilities();
            RenderSystem.initRenderThread();
            int vao = glGenVertexArrays();
            glBindVertexArray(vao);
            loadShader();
            boolean high = Boolean.getBoolean("fixture.high");
            run(args[0].equals("auto"),measure ? high?3456:1920 : 490,measure ? high?2168:1080 : 322);
            glDeleteProgram(program);
            glDeleteVertexArrays(vao);
            if (!measure) Files.write(Path.of(args[0]+".rgba"),images.toByteArray());
        } finally {
            if (window!=0) glfwDestroyWindow(window);
            glfwTerminate();
        }
    }
}
