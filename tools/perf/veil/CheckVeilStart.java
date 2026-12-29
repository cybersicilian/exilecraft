import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import foundry.veil.Veil;
import foundry.veil.api.client.render.framebuffer.*;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import static org.lwjgl.opengl.GL32C.*;

/** Call the actual protected reload entry point, with a small stand-in main render target. */
final class CheckVeilStart extends FramebufferManager {
    private static final ResourceLocation LIGHT = Veil.veilPath("light"), POST = Veil.veilPath("post");
    private static final ResourceLocation SHADOW = ResourceLocation.fromNamespaceAndPath("simulated", "end_sea_shadows");
    private final Map<ResourceLocation, FramebufferDefinition> definitions;

    CheckVeilStart() throws Exception {
        definitions = Map.of(LIGHT, CheckVeilReload.read(LIGHT), POST, CheckVeilReload.read(POST),
                SHADOW, CheckVeilReload.read(SHADOW));
    }

    private void load(String source) {
        var pack = InstalledAssets.pack(source);
        ResourceManager resources = (ResourceManager) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (o, method, args) -> {
                    if (!method.getName().equals("getResource")) throw new AssertionError(method);
                    ResourceLocation file = (ResourceLocation) args[0];
                    var url = getClass().getResource("/assets/" + file.getNamespace() + "/" + file.getPath());
                    return url == null ? Optional.empty() : Optional.of(new Resource(pack, url::openStream));
                });
        apply(definitions, resources, null);
    }

    // A public getFramebuffers call must make every entry readable.
    private boolean allocated(ResourceLocation id) throws Exception {
        var field = FramebufferManager.class.getDeclaredField("framebuffers");
        field.setAccessible(true);
        return ((Map<?,?>) field.get(this)).containsKey(id);
    }

    private AdvancedFbo firstRead(ResourceLocation id, int width, int height) {
        int tex = glGenTextures(), rb = glGenRenderbuffers(), pbo = glGenBuffers();
        int draw = glGenFramebuffers(), read = glGenFramebuffers();
        GlStateManager._bindTexture(tex);
        glBindRenderbuffer(GL_RENDERBUFFER, rb);
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, pbo);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
        GlStateManager._viewport(2, 1, 17, 19);
        GlStateManager._enableScissorTest();
        glScissor(0,0,1,1);
        GlStateManager._depthMask(false);
        GlStateManager._colorMask(false,true,false,false);
        AdvancedFbo fbo;
        try {
            fbo = getFramebuffer(id);
            assert fbo != null && getFramebuffer(id) == fbo;
            assert fbo.getWidth() == width && fbo.getHeight() == height;
            assert glGetInteger(GL_TEXTURE_BINDING_2D) == tex;
            assert glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING) == pbo;
            assert glGetInteger(GL_RENDERBUFFER_BINDING) == rb;
            assert glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) == draw;
            assert glGetInteger(GL_READ_FRAMEBUFFER_BINDING) == read;
            assert glIsEnabled(GL_SCISSOR_TEST) && !glGetBoolean(GL_DEPTH_WRITEMASK);
            int[] mask = new int[4], vp = new int[4];
            glGetIntegerv(GL_COLOR_WRITEMASK, mask);
            glGetIntegerv(GL_VIEWPORT, vp);
            assert java.util.Arrays.equals(mask, new int[]{0,1,0,0});
            assert java.util.Arrays.equals(vp, new int[]{2,1,17,19});
        } finally {
            glBindFramebuffer(GL_FRAMEBUFFER,0);
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER,0);
            glBindRenderbuffer(GL_RENDERBUFFER,0);
            GlStateManager._bindTexture(0);
            GlStateManager._disableScissorTest();
            GlStateManager._depthMask(true);
            GlStateManager._colorMask(true,true,true,true);
            glDeleteFramebuffers(draw);
            glDeleteFramebuffers(read);
            glDeleteRenderbuffers(rb);
            glDeleteTextures(tex);
            glDeleteBuffers(pbo);
        }
        glBindFramebuffer(GL_FRAMEBUFFER,fbo.getId());
        assert glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE;
        float[] color = new float[4];
        glReadPixels(width-1,height-1,1,1,GL_RGBA,GL_FLOAT,color);
        assert color[0]==0 && color[1]==0 && color[2]==0;
        if (id.equals(LIGHT)) {
            float[] depth = new float[1];
            glReadPixels(width-1,height-1,1,1,GL_DEPTH_COMPONENT,GL_FLOAT,depth);
            assert depth[0]==1 : depth[0];
        }
        glClearBufferfv(GL_COLOR,0,new float[]{.25f,.5f,.75f,1f});
        clear();
        assert getFramebuffer(id)==fbo;
        glReadPixels(2,2,1,1,GL_RGBA,GL_FLOAT,color);
        assert color[0]==.25f && color[1]==.5f && color[2]==.75f;
        glBindFramebuffer(GL_FRAMEBUFFER,0);
        return fbo;
    }

    private void controls(boolean lazy) throws Exception {
        Minecraft.window = new Window(64,48);
        load("user");
        assert allocated(LIGHT) && allocated(POST);
        load("mod/veil");
        resizeFramebuffers(71,53);
        resizeFramebuffers(102,64);
        assert allocated(LIGHT)!=lazy && allocated(POST)!=lazy;
        assert allocated(SHADOW) && getFramebufferDefinition(POST)==definitions.get(POST);
        assert getFramebuffer(Veil.veilPath("absent"))==null;
        var light = firstRead(LIGHT,102,64);
        assert allocated(POST)!=lazy;
        resizeFramebuffers(90,70);
        assert light.getId()==-1;
        firstRead(LIGHT,90,70);
        firstRead(POST,90,70);
        load("mod/veil");
        var detached = removeFramebuffer(POST);
        assert detached!=null && getFramebuffer(POST)==null;
        setFramebuffer(LIGHT,detached);
        assert getFramebuffer(LIGHT)==detached;
        int id = detached.getId();
        free();
        assert glIsFramebuffer(id);
        detached.free();
        load("mod/veil");
        setDefinition(POST,definitions.get(POST));
        assert allocated(POST) && allocated(LIGHT)!=lazy;
        var view = getFramebuffers();
        assert view.get(LIGHT)==getFramebuffer(LIGHT);
        load("mod/veil");
        assert view.get(LIGHT)!=null && view.get(POST)!=null;
        free();
        assert view.isEmpty();
        assert glGetError()==GL_NO_ERROR;
    }

    static void run(boolean lazy) throws Exception {
        Minecraft.main = new TextureTarget(96,80,true,true);
        // Both first-load arms retain the same reload fix. Change only the source
        // pack label on identical definitions to exercise the eager control.
        boolean paired = Boolean.getBoolean("fixture.start");
        if (!paired) new CheckVeilStart().controls(lazy);
        int w = Boolean.getBoolean("fixture.high") ? 3456 : 1920;
        int h = Boolean.getBoolean("fixture.high") ? 2168 : 1080;
        Minecraft.window = new Window(w,h);
        var manager = new CheckVeilStart();
        CheckVeilGL.sample("start");
        manager.load(paired && !lazy ? "user" : "mod/veil");
        assert manager.allocated(LIGHT)!=lazy && manager.allocated(POST)!=lazy;
        CheckVeilGL.sample("idle");
        long t = System.nanoTime();
        var light = manager.getFramebuffer(LIGHT);
        long lighting = System.nanoTime()-t;
        assert light.getWidth()==w && manager.allocated(POST)!=lazy;
        CheckVeilGL.sample("lighting");
        t = System.nanoTime();
        var post = manager.getFramebuffer(POST);
        long effects = System.nanoTime()-t;
        assert post.getHeight()==h;
        CheckVeilGL.sample("effects");
        manager.free();
        if (paired || lazy) assert light.getId()==-1 && post.getId()==-1;
        CheckVeilGL.sample("end");
        Minecraft.main.destroyBuffers();
        System.out.printf("PASS start lazy=%s width=%d lightNs=%d postNs=%d%n",lazy,w,lighting,effects);
    }
}
