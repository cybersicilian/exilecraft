import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import foundry.veil.Veil;
import foundry.veil.api.client.render.dynamicbuffer.DynamicBufferType;
import foundry.veil.impl.client.render.dynamicbuffer.DynamicBufferManager;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL32C.*;

public final class CheckVeilGL {
    private static final boolean deferred = Boolean.getBoolean("fixture.deferred");
    private static final ResourceLocation A = Veil.veilPath("test_a"), B = Veil.veilPath("test_b");

    static void sample(String name) throws Exception {
        glFinish();
        assert glGetError() == GL_NO_ERROR : name;
        if (Boolean.getBoolean("fixture.measure")) {
            System.out.println("SNAP " + name);
            System.out.flush();
            if (System.in.read() != 'x') throw new IllegalStateException("missing acknowledgement");
        }
    }

    private static int[] textures(DynamicBufferManager manager) throws Exception {
        var field = DynamicBufferManager.class.getDeclaredField("dynamicBuffers");
        field.setAccessible(true);
        var map = (Map<?,?>) field.get(manager);
        assert map.size() == 5;
        int[] ids = new int[5];
        for (var type : DynamicBufferType.values()) {
            var entry = map.get(type);
            var id = entry.getClass().getDeclaredField("textureId");
            id.setAccessible(true);
            ids[type.ordinal()] = id.getInt(entry);
            assert type.getMask() == 1 << type.ordinal();
        }
        return ids;
    }

    private static long check(int[] ids, int w, int h, int resident) {
        long bytes = 0;
        for (var type : DynamicBufferType.values()) {
            int id = ids[type.ordinal()];
            boolean full = !deferred || (type.getMask() & resident) != 0;
            assert glIsTexture(id);
            GlStateManager._bindTexture(id);
            int width = glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_WIDTH);
            int height = glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_HEIGHT);
            assert width == (full ? w : 1) && height == (full ? h : 1) : type + " " + width+"x"+height;
            assert glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_INTERNAL_FORMAT) == type.getInternalFormat();
            assert glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER) == GL_NEAREST;
            assert glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T) == GL_CLAMP_TO_EDGE;
            int bits = 0;
            for (int property : new int[]{GL_TEXTURE_RED_SIZE,GL_TEXTURE_GREEN_SIZE,GL_TEXTURE_BLUE_SIZE,GL_TEXTURE_ALPHA_SIZE})
                bits += glGetTexLevelParameteri(GL_TEXTURE_2D, 0, property);
            assert bits > 0;
            bytes += (long)width * height * bits / 8;
        }
        GlStateManager._bindTexture(0);
        return bytes;
    }

    private static void pixel(int id, boolean write) {
        int fbo = glGenFramebuffers();
        glBindFramebuffer(GL_FRAMEBUFFER, fbo);
        try {
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, id, 0);
            assert glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE : id;
            if (write) glClearBufferfv(GL_COLOR, 0, new float[]{.25f,.75f,.5f,1f});
            float[] color = new float[4];
            glReadPixels(0,0,1,1,GL_RGBA,GL_FLOAT,color);
            assert Math.abs(color[0]-.25f)<.01f && Math.abs(color[1]-.75f)<.01f : id;
        } finally {
            glBindFramebuffer(GL_FRAMEBUFFER, 0);
            glDeleteFramebuffers(fbo);
        }
    }

    private static void activate(DynamicBufferManager manager, ResourceLocation key, int mask, int expected) {
        int saved = glGenTextures(), pbo = glGenBuffers();
        GlStateManager._bindTexture(saved);
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, pbo);
        int old = manager.getActiveBuffers();
        boolean changed = manager.setActiveBuffers(key, mask);
        assert changed == (old != expected);
        assert manager.getActiveBuffers() == expected;
        assert glGetInteger(GL_TEXTURE_BINDING_2D) == saved;
        assert glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING) == pbo;
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
        glDeleteBuffers(pbo);
        GlStateManager._bindTexture(0);
        glDeleteTextures(saved);
        assert glGetError() == GL_NO_ERROR;
    }

    private static void run() throws Exception {
        var warm = new DynamicBufferManager(32,32);
        activate(warm, A, 31, 31);
        for (int id : textures(warm)) pixel(id,true);
        GlStateManager._bindTexture(0);
        warm.free();
        sample("empty");
        var manager = new DynamicBufferManager(1920,1080);
        var ids = textures(manager);
        long hd = check(ids,1920,1080,0);
        sample("hd");
        manager.resizeFramebuffers(3456,2168);
        long high = check(ids,3456,2168,0);
        sample("high");
        Veil.IRIS = true;
        activate(manager,A,31,0);
        check(ids,3456,2168,0);
        Veil.IRIS = false;
        activate(manager,A,1,1);
        long one = check(ids,3456,2168,1);
        sample("one");
        pixel(ids[0],true);
        activate(manager,B,30,31);
        pixel(ids[0],false);
        long all = check(ids,3456,2168,31);
        sample("all");
        activate(manager,A,0,30);
        activate(manager,B,0,0);
        check(ids,3456,2168,31);
        for (int mask = 0; mask < 32; mask++) {
            activate(manager,A,mask,mask);
            manager.resizeFramebuffers(73+mask,41);
            check(ids,73+mask,41,mask);
            for (int i=0; i<5; i++) if ((mask & 1<<i)!=0) pixel(ids[i],true);
            activate(manager,B,31,31);
            check(ids,73+mask,41,31);
            for (int i=0; i<5; i++) pixel(ids[i],(mask & 1<<i)==0);
            activate(manager,B,0,mask);
        }
        assert java.util.Arrays.equals(ids,textures(manager));
        manager.free();
        for (int id : ids) assert !glIsTexture(id);
        sample("released");
        System.out.printf("PASS compact=%s deferred=%s hd=%d high=%d one=%d all=%d masks=32%n",
                Boolean.getBoolean("exilecraft.compact"),deferred,hd,high,one,all);
    }

    public static void main(String[] args) throws Exception {
        glfwInitHint(GLFW_COCOA_MENUBAR, GLFW_FALSE);
        if (!glfwInit()) throw new IllegalStateException("No GLFW");
        long win = 0;
        try {
            glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
            glfwWindowHint(GLFW_FOCUSED, GLFW_FALSE);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,4);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,1);
            glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT,GLFW_TRUE);
            win=glfwCreateWindow(96,96,"Veil buffer test",0,0);
            if (win==0) throw new IllegalStateException("No GL context");
            glfwMakeContextCurrent(win);
            GL.createCapabilities();
            RenderSystem.initRenderThread();
            if (Boolean.getBoolean("fixture.lights")) {
                CheckVeilLights.run(deferred);
                return;
            }
            if (!Boolean.getBoolean("fixture.start")) {
                run();
                CheckVeilReload.run(deferred);
            }
            if (Boolean.getBoolean("fixture.start") || !Boolean.getBoolean("fixture.measure")) {
                CheckVeilStart.run(deferred);
                if (!Boolean.getBoolean("fixture.measure")) CheckVeilLights.run(deferred);
            }
        } finally {
            if (win!=0) glfwDestroyWindow(win);
            glfwTerminate();
        }
    }
}
