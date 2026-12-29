import com.mojang.blaze3d.pipeline.MainTarget;
import com.mojang.blaze3d.platform.Window;
import foundry.veil.api.client.render.*;
import foundry.veil.api.client.render.dynamicbuffer.DynamicBufferType;
import foundry.veil.api.client.render.light.renderer.*;
import java.lang.reflect.Proxy;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.profiling.InactiveProfiler;
import static org.lwjgl.opengl.GL32C.*;

final class CheckVeilLights {
    private static boolean draw() {
        return VeilRenderSystem.drawLights(InactiveProfiler.INSTANCE, null);
    }

    private static VeilRenderer install(CheckVeilStart manager, String source) {
        manager.load(source);
        return VeilRenderSystem.renderer = new VeilRenderer(manager);
    }

    private static void controls(CheckVeilStart manager) throws Exception {
        var custom = install(manager, "user");
        assert !draw() && custom.disables == 1;
        int previous = glGetInteger(GL_RENDERBUFFER_BINDING);
        glBindRenderbuffer(GL_RENDERBUFFER,manager.getFramebuffer(CheckVeilStart.LIGHT).getDepthRenderAttachment().getId());
        int format = glGetRenderbufferParameteri(GL_RENDERBUFFER,GL_RENDERBUFFER_INTERNAL_FORMAT);
        glBindRenderbuffer(GL_RENDERBUFFER,previous);
        if (Minecraft.ON_OSX) assert format==GL_DEPTH_COMPONENT32 || format==GL_DEPTH_COMPONENT;
        var active = install(manager, "mod/veil");
        active.active = DynamicBufferType.ALBEDO.getMask();
        assert !draw() && active.disables == 1 && active.active == 0;
        assert manager.allocated(CheckVeilStart.LIGHT);
        var published = install(manager, "mod/veil");
        var view = manager.getFramebuffers();
        assert !draw() && published.disables == 1;
        assert view.get(CheckVeilStart.LIGHT) == manager.getFramebuffer(CheckVeilStart.LIGHT);
        manager.free();
    }

    // Register a light type after the empty passes. Its first visible light must
    // still take Veil's enable/refresh path before any draw uses the target.
    @SuppressWarnings("unchecked")
    private static void register(VeilRenderer renderer) throws Exception {
        var field = LightRenderer.class.getDeclaredField("renderers");
        field.setAccessible(true);
        var types = (Map<Object,Object>) field.get(renderer.getLightRenderer());
        types.put(null, Proxy.newProxyInstance(CheckVeilLights.class.getClassLoader(),
                new Class<?>[]{LightTypeRenderer.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getVisibleLights" -> 1;
                    case "prepareLights" -> null;
                    case "renderLights" -> {
                        assert glGetError()==GL_NO_ERROR;
                        glClearBufferfv(GL_COLOR,0,new float[]{.75f,.5f,.25f,1f});
                        yield null;
                    }
                    default -> throw new AssertionError(method);
                }));
    }

    private static void litFrame(CheckVeilStart manager, int w, int h, boolean optimized) {
        Minecraft.main.bindWrite(true);
        glClearBufferfv(GL_DEPTH,0,new float[]{.375f});
        int bound = glGetInteger(GL_TEXTURE_BINDING_2D);
        glBindTexture(GL_TEXTURE_2D,Minecraft.main.getDepthTextureId());
        int mainFormat = glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_INTERNAL_FORMAT);
        glBindTexture(GL_TEXTURE_2D,bound);
        glBindRenderbuffer(GL_RENDERBUFFER,manager.getFramebuffer(CheckVeilStart.LIGHT).getDepthRenderAttachment().getId());
        int format = glGetRenderbufferParameteri(GL_RENDERBUFFER,GL_RENDERBUFFER_INTERNAL_FORMAT);
        glBindRenderbuffer(GL_RENDERBUFFER,0);
        assert glGetError()==GL_NO_ERROR;
        System.out.printf("depth main=%x Veil=%x%n",mainFormat,format);
        // The original Mac pair rejects depth blits. Do not issue an invalid call.
        if (!optimized && mainFormat==GL_DEPTH_COMPONENT32F && format==GL_DEPTH_COMPONENT32) return;
        assert draw();
        var light = manager.getFramebuffer(CheckVeilStart.LIGHT);
        assert glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) == light.getId();
        glBindFramebuffer(GL_READ_FRAMEBUFFER, light.getId());
        float[] pixel = new float[4], depth = new float[1];
        glReadPixels(w-1,h-1,1,1,GL_RGBA,GL_FLOAT,pixel);
        glReadPixels(w-1,h-1,1,1,GL_DEPTH_COMPONENT,GL_FLOAT,depth);
        assert glGetError() == GL_NO_ERROR;
        assert pixel[0]==.75f && pixel[1]==.5f && pixel[2]==.25f;
        assert Math.abs(depth[0]-.375f)<.0001f : depth[0];
        glBindFramebuffer(GL_FRAMEBUFFER,0);
    }

    static void run(boolean skip) throws Exception {
        boolean paired = Boolean.getBoolean("fixture.lights");
        int w = paired ? (Boolean.getBoolean("fixture.high") ? 3456 : 1920) : 128;
        int h = paired ? (Boolean.getBoolean("fixture.high") ? 2168 : 1080) : 96;
        Minecraft.window = new Window(w,h);
        Minecraft.main = new MainTarget(paired ? 96 : w,paired ? 80 : h);
        var manager = new CheckVeilStart();
        var renderer = install(manager, "mod/veil");
        if (paired) assert !manager.allocated(CheckVeilStart.LIGHT);
        CheckVeilGL.sample("loaded");
        for (int i=0; i<1000; i++) assert !draw();
        assert manager.allocated(CheckVeilStart.LIGHT) != skip;
        assert renderer.disables == (skip ? 0 : 1000);
        CheckVeilGL.sample("emptyPass");
        if (paired) {
            long[] rounds = new long[7];
            for (int r=0; r<rounds.length; r++) {
                long begin = System.nanoTime();
                for (int i=0; i<10000; i++) assert !draw();
                rounds[r] = System.nanoTime()-begin;
            }
            java.util.Arrays.sort(rounds);
            System.out.printf("PASS empty skip=%s nanosPerCall=%.2f%n",skip,rounds[3]/10000.0);
            assert renderer.disables == (skip ? 0 : 71000);
            assert manager.allocated(CheckVeilStart.LIGHT) != skip;
        }
        register(renderer);
        long start = System.nanoTime();
        assert !draw();
        long ns = System.nanoTime()-start;
        assert renderer.enables == 1 && renderer.active != 0;
        assert manager.allocated(CheckVeilStart.LIGHT);
        CheckVeilGL.sample("registered");
        manager.firstRead(CheckVeilStart.LIGHT,w,h);
        if (!paired) {
            litFrame(manager,w,h,skip);
            Minecraft.main.resize(w+8,h+8,true);
            manager.resizeFramebuffers(w+8,h+8);
            litFrame(manager,w+8,h+8,skip);
        }
        manager.free();
        if (!paired) controls(manager);
        Minecraft.main.destroyBuffers();
        VeilRenderSystem.renderer = null;
        assert glGetError() == GL_NO_ERROR;
        System.out.printf("PASS lights skip=%s width=%d activationNs=%d%n",skip,w,ns);
    }
}
