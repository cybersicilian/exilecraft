import com.cybersicilian.exile_core.client.perf.TransitionStorage;
import com.minenash.seamless_loading_screen.ScreenshotLoader;
import com.minenash.seamless_loading_screen.ScreenshotLoader.BlurHelper;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryUtil;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL32C.*;

final class CheckTransition {
    private static final Path FILE=Path.of("synthetic.png");
    private static final boolean MEASURE=Boolean.getBoolean("fixture.measure");
    private static final boolean HIGH=Boolean.getBoolean("fixture.high");
    private static final ByteArrayOutputStream frames=new ByteArrayOutputStream();
    private static final BlurHelper helper=new BlurHelper();
    private static final List<RenderTarget> old=new ArrayList<>();
    private static boolean optimized;
    private static long now=1;

    private static ShaderInstance program() throws Exception {
        var source=(PackResources)Proxy.newProxyInstance(CheckTransition.class.getClassLoader(),
                new Class<?>[]{PackResources.class},(o,m,args)->"mod/seamless_loading_screen");
        return new ShaderInstance(id -> {
            var url=CheckTransition.class.getResource("/assets/"+id.getNamespace()+"/"+id.getPath());
            return url==null?Optional.empty():Optional.of(new Resource(source,url::openStream));
        }, ResourceLocation.parse("seamless_loading_screen:blur"), DefaultVertexFormat.POSITION);
    }

    private static RenderTarget input() throws Exception {
        Field field=BlurHelper.class.getDeclaredField("input");
        field.setAccessible(true);
        return (RenderTarget)field.get(helper);
    }

    private static void load(ShaderInstance shader) throws Exception {
        var last=input();
        helper.load(shader);
        assert helper.loaded;
        assert (input() instanceof TransitionStorage.Blur)==optimized;
        if (last!=null) {
            assert (input()==last)==optimized;
            if (!optimized) {
                assert glIsFramebuffer(last.frameBufferId) && glIsTexture(last.getColorTextureId());
                old.add(last);
            }
        }
    }

    private static void picture(int w,int h) throws Exception {
        try(var pixels=new NativeImage(w,h,false)) {
            pixels.fillRect(0,0,w,h,0xffdf934b);
            pixels.fillRect(0,0,w/3,h/2,0xff3240db);
            pixels.writeToFile(FILE);
        }
        var field=ScreenshotLoader.class.getDeclaredField("fileName");
        field.setAccessible(true);
        field.set(null,FILE.toString());
    }

    private static DynamicTexture join() throws Exception {
        var method=ScreenshotLoader.class.getDeclaredMethod("setScreenshot");
        method.setAccessible(true);
        method.invoke(null);
        var texture=(DynamicTexture)Minecraft.textures.getTexture(ScreenshotLoader.SCREENSHOT,null);
        assert ScreenshotLoader.loaded && ScreenshotLoader.replacebg;
        assert texture.getPixels().getPixelRGBA(0,0)==0xff3240db;
        assert texture.getPixels().getPixelRGBA(texture.getPixels().getWidth()-1,0)==0xffdf934b;
        assert ScreenshotLoader.imageRatio==(double)texture.getPixels().getWidth()/texture.getPixels().getHeight();
        return texture;
    }

    private static void paint() throws Exception {
        var main=Minecraft.main;
        main.setClearColor(.8f,.25f,.45f,1);
        main.clear(true);
        main.bindWrite(true);
        GlStateManager._enableScissorTest();
        glScissor(0,0,main.width/2,main.height);
        GlStateManager._clearColor(.1f,.7f,.9f,1);
        glClear(GL_COLOR_BUFFER_BIT);
        GlStateManager._disableScissorTest();
        helper.setParameters(16,5,6);
        helper.use();
        assert input().width==main.width && input().height==main.height;
        assert glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)==main.frameBufferId;
        assert glGetError()==GL_NO_ERROR;
        if (MEASURE) return;
        GlStateManager._disableDepthTest();
        GlStateManager._disableCull();
        RenderSystem.setProjectionMatrix(new org.joml.Matrix4f(),VertexSorting.ORTHOGRAPHIC_Z);
        var buf=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION);
        buf.addVertex(-1,-1,0);
        buf.addVertex(-1,1,0);
        buf.addVertex(1,1,0);
        buf.addVertex(1,-1,0);
        BufferUploader.drawWithShader(buf.buildOrThrow());
        var data=MemoryUtil.memAlloc(main.width*main.height*4);
        try {
            glReadPixels(0,0,main.width,main.height,GL_RGBA,GL_UNSIGNED_BYTE,data);
            byte[] bytes=new byte[data.remaining()];
            data.get(bytes);
            int w=main.width;
            assert bytes[0]!=bytes[(w-1)*4];
            assert bytes[4*(w/2)]!=bytes[0] && bytes[4*(w/2)]!=bytes[(w-1)*4] : "blur missing";
            frames.write(bytes);
        } finally { MemoryUtil.memFree(data); }
        assert glGetError()==GL_NO_ERROR;
    }

    private static void tick(boolean playing) {
        TransitionStorage.endFrame(now,playing);
        now+=3_100_000_000L;
    }

    private static void mark(String name) throws Exception {
        glFinish();
        assert glGetError()==GL_NO_ERROR;
        if (MEASURE) {
            System.out.println("SNAP "+name);
            System.out.flush();
            if (System.in.read()!='x') throw new IllegalStateException("sample");
        }
    }

    private static void run() throws Exception {
        int w=MEASURE ? HIGH?3456:1920 : 128;
        int h=MEASURE ? HIGH?2168:1080 : 96;
        Minecraft.main=new TextureTarget(w,h,true,true);
        Minecraft.textures=new TextureManager(null);
        MissingTextureAtlasSprite.getTexture();
        if (MEASURE) picture(4000,1600);
        else picture(w,h);
        byte[] file=Files.readAllBytes(FILE);
        var key=ScreenshotLoader.SCREENSHOT;
        try(var shader=program()) {
            mark("start");
            load(shader);
            if (!MEASURE) {
                // No saved screenshot on the first visit. Release the eager input
                // and exercise direct blur use before any screenshot is registered.
                GlStateManager._bindTexture(0);
                Minecraft.main.bindWrite(true);
                tick(true);
                tick(true);
                assert (input().frameBufferId<0)==optimized;
                paint();
                assert input().frameBufferId>0 && glIsFramebuffer(input().frameBufferId);
            }
            var image=join();
            int id=image.getId();
            paint();
            mark("loaded");
            tick(false);
            tick(true);
            tick(true);
            assert image.getPixels()!=null && glIsTexture(id);
            ScreenshotLoader.inFade=true;
            ScreenshotLoader.endBackgroundReplacment();
            tick(true);
            assert image.getPixels()!=null && glIsTexture(input().getColorTextureId());
            ScreenshotLoader.inFade=false;
            tick(false);
            tick(true);
            TransitionStorage.endFrame(now-200_000_000L,true);
            assert image.getPixels()!=null;
            var target=input();
            int fbo=target.frameBufferId, color=target.getColorTextureId();
            GlStateManager._bindTexture(0);
            Minecraft.main.bindWrite(true);
            glFinish();
            long start=System.nanoTime();
            tick(true);
            glFinish();
            long cleanup=System.nanoTime()-start;
            assert glIsTexture(id)!=optimized && glIsTexture(color);
            assert glIsFramebuffer(fbo);
            if (!MEASURE && optimized) {
                Thread queue=new Thread(() -> target.resize(173,115,true));
                queue.start();
                queue.join();
            }
            start=System.nanoTime();
            tick(true);
            glFinish();
            long blur=System.nanoTime()-start;
            if (!MEASURE && optimized) RenderSystem.replayQueue();
            assert (target.frameBufferId < 0)==optimized;
            assert glIsTexture(color)!=optimized;
            assert glIsFramebuffer(fbo)!=optimized && (image.getPixels()==null)==optimized;
            assert ScreenshotLoader.loaded!=optimized && (Minecraft.textures.getTexture(key,null)==null)==optimized;
            assert glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)==Minecraft.main.frameBufferId;
            mark("play");
            load(shader);
            load(shader);
            load(shader);
            assert old.size()==(optimized?0:3);
            mark("reload");
            if (!MEASURE) {
                CheckLeave.verify(optimized);
                picture(w,h);
                Minecraft.main.resize(191,117,true);
                helper.onWindowResize(Minecraft.getInstance(),Minecraft.getInstance().getWindow());
                assert (input().frameBufferId<0)==optimized;
            }
            glFinish();
            start=System.nanoTime();
            join();
            glFinish();
            long reload=System.nanoTime()-start;
            int ready=input().frameBufferId;
            assert ready>0 && glIsFramebuffer(ready) && input().width==Minecraft.main.width;
            start=System.nanoTime();
            paint();
            assert input().frameBufferId==ready;
            glFinish();
            long resume=System.nanoTime()-start;
            if (!MEASURE) {
                ScreenshotLoader.endBackgroundReplacment();
                var foreign=new DynamicTexture(4,4,true);
                Minecraft.textures.register(key,foreign);
                input().bindWrite(false);
                tick(true);
                tick(true);
                assert glIsFramebuffer(input().frameBufferId);
                Minecraft.main.bindWrite(true);
                GlStateManager._bindTexture(0);
                tick(true);
                assert (input().frameBufferId<0)==optimized;
                assert Minecraft.textures.getTexture(key,null)==foreign && foreign.getPixels()!=null;
                assert ScreenshotLoader.loaded;
                join();
                paint();
                GlStateManager._enableScissorTest();
                glScissor(3,4,5,6);
                GlStateManager._colorMask(true,false,false,true);
                load(shader);
                assert glIsEnabled(GL_SCISSOR_TEST);
                GlStateManager._disableScissorTest();
                GlStateManager._colorMask(true,true,true,true);
                paint();
            }
            assert Arrays.equals(file,Files.readAllBytes(FILE));
            input().destroyBuffers();
            for (var t:old) t.destroyBuffers();
            Minecraft.textures.release(key);
            mark("released");
            System.out.println("PASS loading optimized="+optimized+" cleanup="+cleanup+" blur="+blur+" resume="+resume+" upload="+reload+" old="+old.size());
        }
        Minecraft.textures.close();
        Minecraft.main.destroyBuffers();
    }

    public static void main(String[] args) throws Exception {
        optimized=args[0].equals("auto");
        glfwInitHint(GLFW_COCOA_MENUBAR,GLFW_FALSE);
        if(!glfwInit()) throw new IllegalStateException("GLFW unavailable");
        long win=0;
        try {
            glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);
            glfwWindowHint(GLFW_FOCUSED,GLFW_FALSE);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,4);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,1);
            glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT,GLFW_TRUE);
            win=glfwCreateWindow(96,96,"Transition test",0,0);
            if(win==0) throw new IllegalStateException("No GL context");
            glfwMakeContextCurrent(win);
            GL.createCapabilities();
            RenderSystem.initRenderThread();
            Tesselator.init();
            run();
            if (!MEASURE) Files.write(Path.of(args[0]+".rgba"),frames.toByteArray());
        } finally {
            if(win!=0) glfwDestroyWindow(win);
            glfwTerminate();
        }
    }
}
