import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.Tesselator;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL32C.*;

public class CheckCaveGL {
    static final boolean SWAP = Boolean.getBoolean("fixture.swap");
    static final String DEFER = "exilecraft.optimize.caveEffects";
    static final String[] EFFECTS = {"irradiated","hologram","purple_witch"};

    @SuppressWarnings("unchecked")
    static <T> T stub(Class<T> type, InvocationHandler call) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class[]{type}, call);
    }

    static ResourceManager files(boolean custom) {
        return files(custom ? "user" : "mod/alexscaves");
    }

    static ResourceManager files(String packId) {
        var source = stub(PackResources.class, (o, m, args) -> {
            if ("packId".equals(m.getName())) return packId;
            throw new UnsupportedOperationException(m.toString());
        });
        return stub(ResourceManager.class, (o, m, args) -> {
            if (m.isDefault()) return InvocationHandler.invokeDefault(o,m,args);
            if (!"getResource".equals(m.getName())) throw new UnsupportedOperationException(m.toString());
            var id=(ResourceLocation)args[0];
            var url=CheckCaveGL.class.getResource("/assets/"+id.getNamespace()+"/"+id.getPath());
            return url == null ? Optional.empty() : Optional.of(new Resource(source,url::openStream));
        });
    }

    static long imageBytes(int tex, int w, int h) {
        GlStateManager._bindTexture(tex);
        assert glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_WIDTH)==w;
        assert glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_HEIGHT)==h;
        int bits=0;
        for (int property : new int[]{GL_TEXTURE_RED_SIZE, GL_TEXTURE_GREEN_SIZE, GL_TEXTURE_BLUE_SIZE,
                                     GL_TEXTURE_ALPHA_SIZE, GL_TEXTURE_DEPTH_SIZE, GL_TEXTURE_STENCIL_SIZE})
            bits+=glGetTexLevelParameteri(GL_TEXTURE_2D,0,property);
        GlStateManager._bindTexture(0);
        assert bits>=24 : bits;
        return (long)w*h*bits/8;
    }

    static int mask(RenderTarget t) {
        int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,t.frameBufferId);
        try {
            assert glCheckFramebufferStatus(GL_READ_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE;
            assert glGetFramebufferAttachmentParameteri(GL_READ_FRAMEBUFFER,GL_STENCIL_ATTACHMENT,
                    GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE)==GL_RENDERBUFFER;
            return glGetFramebufferAttachmentParameteri(GL_READ_FRAMEBUFFER,GL_STENCIL_ATTACHMENT,
                    GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
        } finally {
            glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        }
    }

    static long maskBytes(RenderTarget t) {
        int old=glGetInteger(GL_RENDERBUFFER_BINDING);
        glBindRenderbuffer(GL_RENDERBUFFER,mask(t));
        try {
            assert glGetRenderbufferParameteri(GL_RENDERBUFFER,GL_RENDERBUFFER_WIDTH)==t.width;
            assert glGetRenderbufferParameteri(GL_RENDERBUFFER,GL_RENDERBUFFER_HEIGHT)==t.height;
            int bits=glGetRenderbufferParameteri(GL_RENDERBUFFER,GL_RENDERBUFFER_STENCIL_SIZE);
            assert bits==8;
            bits+=glGetRenderbufferParameteri(GL_RENDERBUFFER,GL_RENDERBUFFER_DEPTH_SIZE);
            return (long)t.width*t.height*bits/8;
        } finally {
            glBindRenderbuffer(GL_RENDERBUFFER,old);
        }
    }

    static void patternMask(RenderTarget t, int i, boolean write) {
        int mark=0xa0+i;
        if (write) {
            t.bindWrite(true);
            glStencilMask(255);
            glClearStencil(mark);
            glClear(GL_STENCIL_BUFFER_BIT);
            GlStateManager._enableScissorTest();
            glScissor(4,4,5,7);
            glClearStencil(0);
            glClear(GL_STENCIL_BUFFER_BIT);
            GlStateManager._disableScissorTest();
            t.unbindWrite();
        }
        glBindFramebuffer(GL_READ_FRAMEBUFFER,t.frameBufferId);
        int align=glGetInteger(GL_PACK_ALIGNMENT);
        glPixelStorei(GL_PACK_ALIGNMENT,1);
        var data=org.lwjgl.system.MemoryUtil.memAlloc(t.width*t.height);
        try {
            glReadPixels(0,0,t.width,t.height,GL_STENCIL_INDEX,GL_UNSIGNED_BYTE,data);
            for (int y=0;y<t.height;y++) for (int x=0;x<t.width;x++)
                assert (data.get(y*t.width+x)&255)==(x>=4 && x<9 && y>=4 && y<11 ? 0 : mark);
        } finally {
            org.lwjgl.system.MemoryUtil.memFree(data);
            glPixelStorei(GL_PACK_ALIGNMENT,align);
            glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
        }
    }

    static long bytes(CaveRegistry c, Set<String> hot) throws Exception {
        return bytes(c,hot,new HashSet<>());
    }

    static long bytes(CaveRegistry c, Set<String> hot, Set<Integer> swaps) throws Exception {
        long result=0;
        for (var name : EFFECTS) {
            var chain=c.chain(name);
            int w=hot.contains(name)?Minecraft.main.width:1;
            int h=hot.contains(name)?Minecraft.main.height:1;
            for (var key : List.of("swap","final")) {
                var t=chain.getTempTarget(key);
                assert t.width==w && t.height==h && t.viewWidth==w && t.viewHeight==h;
                boolean slim=SWAP && chain.getClass()!=PostChain.class && key.equals("swap");
                assert t.useDepth != slim && t.isStencilEnabled()==Minecraft.main.isStencilEnabled();
                assert glIsFramebuffer(t.frameBufferId);
                long color=imageBytes(t.getColorTextureId(),w,h);
                if (!slim || swaps.add(t.getColorTextureId())) result+=color;
                if (slim) {
                    assert t.getDepthTextureId()==-1;
                    if (t.isStencilEnabled()) result+=maskBytes(t);
                }
                else result+=imageBytes(t.getDepthTextureId(),w,h);
            }
        }
        assert glGetError()==GL_NO_ERROR;
        return result;
    }

    static String state() {
        int[] viewport=new int[4],mask=new int[4];
        float[] color=new float[4];
        glGetIntegerv(GL_VIEWPORT,viewport);
        glGetIntegerv(GL_COLOR_WRITEMASK,mask);
        glGetFloatv(GL_COLOR_CLEAR_VALUE,color);
        return List.of(Arrays.toString(viewport),Arrays.toString(mask),Arrays.toString(color),
            glGetDouble(GL_DEPTH_CLEAR_VALUE),glIsEnabled(GL_DEPTH_TEST),glGetBoolean(GL_DEPTH_WRITEMASK),
            glIsEnabled(GL_SCISSOR_TEST),glGetInteger(GL_READ_FRAMEBUFFER_BINDING),
            glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING),glGetInteger(GL_ACTIVE_TEXTURE),
            glGetInteger(GL_TEXTURE_BINDING_2D),glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING)).toString();
    }

    static RenderTarget activate(CaveRegistry c,String name) throws Exception {
        int unpack=glGenBuffers();
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER,unpack);
        GlStateManager._activeTexture(GL_TEXTURE3);
        GlStateManager._bindTexture(Minecraft.main.getColorTextureId());
        GlStateManager._glBindFramebuffer(GL_READ_FRAMEBUFFER,Minecraft.main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL_DRAW_FRAMEBUFFER,0);
        GlStateManager._disableDepthTest();
        GlStateManager._depthMask(false);
        GlStateManager._colorMask(false,true,false,true);
        GlStateManager._viewport(2,3,48,39);
        GlStateManager._clearColor(.125f,.5f,.75f,.875f);
        GlStateManager._clearDepth(.5);
        GlStateManager._enableScissorTest();
        glScissor(2,4,1,1);
        String before=state();
        RenderTarget t=c.request(name);
        assert state().equals(before) : before+" vs "+state();
        assert t==c.before(name) && t==c.request(name);
        assert glGetError()==GL_NO_ERROR;
        GlStateManager._disableScissorTest();
        GlStateManager._depthMask(true);
        GlStateManager._colorMask(true,true,true,true);
        GlStateManager._clearDepth(1);
        GlStateManager._enableDepthTest();
        GlStateManager._bindTexture(0);
        GlStateManager._activeTexture(GL_TEXTURE0);
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER,0);
        glDeleteBuffers(unpack);
        return t;
    }

    static byte[] read(RenderTarget target) {
        GlStateManager._glBindFramebuffer(GL_READ_FRAMEBUFFER,target.frameBufferId);
        assert glCheckFramebufferStatus(GL_READ_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE;
        var pixels=org.lwjgl.system.MemoryUtil.memAlloc(target.width*target.height*4);
        try {
            glReadPixels(0,0,target.width,target.height,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
            var bytes=new byte[pixels.remaining()];
            pixels.get(bytes);
            return bytes;
        } finally {
            org.lwjgl.system.MemoryUtil.memFree(pixels);
            GlStateManager._glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
        }
    }

    static void verifyPattern(RenderTarget t, int index) {
        if (t!=Minecraft.main) t.copyDepthFrom(Minecraft.main);
        t.bindWrite(true);
        GlStateManager._enableScissorTest();
        for (int n=0;n<5;n++) {
            glScissor(9+n*13,11+index*5,7,19+n);
            GlStateManager._clearColor(.7f,.13f*n,.1f*index,1f);
            glClear(GL_COLOR_BUFFER_BIT);
        }
        GlStateManager._disableScissorTest();
        t.unbindWrite();
    }

    static List<byte[]> pixels(CaveRegistry c, boolean deferred) throws Exception {
        c.resize(113,89);
        c.reload();
        c.resize(114,98);
        assert c.request("unknown")==null;
        if (deferred) assert c.chain(EFFECTS[0]) instanceof com.cybersicilian.exile_core.client.perf.CavePostChain;
        Set<String> hot = new HashSet<>();
        if (!deferred) hot.addAll(List.of(EFFECTS));
        bytes(c,hot);
        // Run an enabled effect before requesting its final target. Its blank input stays transparent.
        c.enable(EFFECTS[0]);
        c.process();
        hot.add(EFFECTS[0]);
        bytes(c,hot);
        c.clearEnabled();
        c.reload();
        if (deferred) hot.clear();
        List<byte[]> results=new ArrayList<>();
        for (int step=0;step<4;step++) {
            if (step==2) c.resize(157,111);
            c.clearEnabled();
            for (int i=0;i<Math.min(step+1,3);i++) {
                String name=EFFECTS[i];
                var t=activate(c,name);
                hot.add(name);
                bytes(c,hot);
                assert Arrays.equals(read(t),new byte[t.width*t.height*4]) : "incomplete clear";
                verifyPattern(t,i);
                if (t.isStencilEnabled()) {
                    patternMask(t,i,true);
                    patternMask(c.chain(name).getTempTarget("swap"),i+3,true);
                }
                c.enable(name);
            }
            if (Minecraft.main.isStencilEnabled()) {
                glEnable(GL_STENCIL_TEST);
                glStencilFunc(GL_NOTEQUAL,0,255);
                glStencilOp(GL_KEEP,GL_KEEP,GL_KEEP);
            }
            c.process();
            glDisable(GL_STENCIL_TEST);
            for (int i=0;i<Math.min(step+1,3);i++) {
                if (Minecraft.main.isStencilEnabled()) {
                    patternMask(c.before(EFFECTS[i]),i,false);
                    patternMask(c.chain(EFFECTS[i]).getTempTarget("swap"),i+3,false);
                }
                var out=read(c.before(EFFECTS[i]));
                assert !Arrays.equals(out,new byte[out.length]) : EFFECTS[i]+" blank";
                results.add(out);
            }
            assert glGetError()==GL_NO_ERROR;
        }
        var target=c.before(EFFECTS[0]);
        var swap=c.chain(EFFECTS[0]).getTempTarget("swap");
        int oldMask=swap.isStencilEnabled() && !swap.useDepth ? mask(swap) : 0;
        c.clear();
        if (oldMask!=0) assert !glIsRenderbuffer(oldMask);
        assert swap.frameBufferId==-1 && swap.getColorTextureId()==-1 && swap.getDepthTextureId()==-1;
        assert target.frameBufferId==-1 && target.getColorTextureId()==-1 && target.getDepthTextureId()==-1;
        return results;
    }

    static int fullSize, tiny;

    public static void allocation(int w, int h) {
        if (w == 1 && h == 1) tiny++;
        else fullSize++;
    }

    static void footprint(CaveRegistry c,boolean deferred) throws Exception {
        c.resize(1708,960);
        fullSize=tiny=0;
        c.reload();
        boolean optimized=SWAP && c.chain(EFFECTS[0]).getClass()!=PostChain.class;
        int setup=Minecraft.main.isStencilEnabled() ? (optimized ? 9 : 12) : 6;
        int expected=deferred ? 0 : optimized ? 4 : setup+6;
        assert fullSize==expected : fullSize+" full-size allocations, expected "+expected;
        assert tiny==(deferred || optimized ? setup : 0) : tiny;
        System.out.println("registry load full-size="+fullSize+" tiny="+tiny);
        Set<String> hot = new HashSet<>();
        if (!deferred) hot.addAll(List.of(EFFECTS));
        var retained=new ArrayList<Long>();
        var firstUse=new ArrayList<Long>();
        retained.add(bytes(c,hot));
        for (String name : EFFECTS) {
            glFinish();
            long before=System.nanoTime();
            c.request(name);
            glFinish();
            firstUse.add((System.nanoTime()-before)/1000);
            hot.add(name);
            retained.add(bytes(c,hot));
        }
        assert fullSize==(deferred ? (SWAP ? 4 : 6) : expected) : "unexpected first-use allocation";
        boolean eager=c.chain(EFFECTS[0]).getClass()!=PostChain.class;
        c.clear();
        System.out.println((deferred?"deferred":eager?"eager":"original")+" attachment bytes "+retained+" first-use us "+firstUse);
    }

    // Window and main target can disagree during a fullscreen transition. The registry
    // publishes window-sized targets, without waiting for another resize or a draw.
    static void windowChange(CaveRegistry c) throws Exception {
        Minecraft.window=new com.mojang.blaze3d.platform.Window(151,97);
        try {
            c.reload();
            for (String name : EFFECTS) {
                var chain=c.chain(name);
                assert c.before(name)==chain.getTempTarget("final");
                for (var key:List.of("swap","final")) {
                    var target=chain.getTempTarget(key);
                    assert target.width==151 && target.height==97;
                    assert target.isStencilEnabled()==Minecraft.main.isStencilEnabled();
                    assert glIsFramebuffer(target.frameBufferId);
                }
            }
        } finally {
            Minecraft.window=null;
            c.clear();
        }
    }

    static void stencil(boolean combined) throws Exception {
        var field=net.neoforged.neoforge.common.ModConfigSpec.ConfigValue.class.getDeclaredField("cachedValue");
        field.setAccessible(true);
        field.set(net.neoforged.neoforge.common.NeoForgeConfig.CLIENT.useCombinedDepthStencilAttachment,combined);
        Minecraft.main.enableStencil();
    }

    static void check() throws Exception {
        Minecraft.resources=files(false);
        var off=new CaveRegistry(null);
        var on=new CaveRegistry(OfflineMixin.start("caves.json"));
        for (int stencil : new int[]{0,1,2}) {
            Minecraft.main=new TextureTarget(96,80,true,true);
            if(stencil>0) stencil(stencil==2);
            var a=pixels(off,false);
            System.setProperty(DEFER,"false");
            windowChange(off);
            windowChange(on);
            var eager=pixels(on,false);
            assert eager.size()==a.size();
            for(int i=0;i<a.size();i++) assert Arrays.equals(a.get(i),eager.get(i)) : "eager pixel diff "+i;
            System.setProperty(DEFER,"true");
            var b=pixels(on,true);
            assert a.size()==9 && b.size()==a.size();
            for(int i=0;i<a.size();i++) assert Arrays.equals(a.get(i),b.get(i)) : "pixel diff "+i;
            System.out.println("pixel matches "+a.size()+" stencil mode "+stencil);
            if(stencil==0 || stencil==2) {
                footprint(off,false);
                System.setProperty(DEFER,"false");
                footprint(on,false);
                System.setProperty(DEFER,"true");
                footprint(on,true);
            }
            Minecraft.resources=files(true);
            on.reload();
            for(String name:EFFECTS)assert on.chain(name).getClass()==PostChain.class;
            bytes(on,Set.of(EFFECTS));
            on.clear();
            Minecraft.resources=files(false);
            on.reload();
            var old=on.before(EFFECTS[1]);
            assert old.width==1;
            on.reload();
            assert old.frameBufferId==-1;
            on.clear();
            Minecraft.main.destroyBuffers();
            assert glGetError()==GL_NO_ERROR;
        }
        if (SWAP) CombinedEffects.compare(off,on);
        System.out.println("PASS swap="+SWAP+" three chains, 54 comparisons, reload, override, resize, masks, scissor, depth and cleanup");
    }

    static void mark(String label) throws Exception {
        glFinish();
        assert glGetError()==GL_NO_ERROR;
        System.out.println("SNAP "+label);
        System.out.flush();
        if (System.in.read()!='x') throw new IllegalStateException("No sample acknowledgement");
    }

    // An idle GL context may acquire transient driver allocations on its first command.
    // Warm the renderer on both sides before requesting any targets in the measured sequence.
    private static void background() {
        for (int i=0;i<3;i++) {
            Minecraft.main.setClearColor(.25f,.5f,.25f*i,1);
            Minecraft.main.clear(true);
        }
    }

    static void sample(String mode,boolean draw) throws Exception {
        Minecraft.resources=files(false);
        System.setProperty(DEFER,Boolean.toString(!SWAP));
        Minecraft.main=SWAP ? new TextureTarget(3456,2168,true,true) : new TextureTarget(1708,960,true,true);
        if (Boolean.getBoolean("fixture.stencil")) stencil(true);
        var off=new CaveRegistry(null);
        var on=new CaveRegistry(OfflineMixin.start("caves.json"));
        for (var c:List.of(off,on)) {
            c.reload();
            for (String name:EFFECTS) {
                var target=c.request(name);
                if (draw) {
                    verifyPattern(target,1);
                    c.enable(name);
                }
            }
            if (draw) c.process();
            c.clear();
        }
        var c=switch (mode) {
            case "original" -> off;
            case "deferred", "color" -> on;
            default -> throw new IllegalArgumentException(mode);
        };
        glFinish();
        // Time for transient high-resolution attachments to retire on the Mac driver.
        Thread.sleep(SWAP ? 5000 : 2100);
        mark("empty");
        c.reload();
        bytes(c,c==off || SWAP ? Set.of(EFFECTS) : Set.of());
        mark("idle");
        Thread.sleep(2000);
        mark("settled");
        if (draw) {
            background();
            mark("background");
        }
        int index=0;
        for (String name:EFFECTS) {
            if (draw) {
                background();
                c.clearEnabled();
                glFinish();
                long start=System.nanoTime();
                var target=c.request(name);
                glFinish();
                System.out.println("REQUEST "+name+" "+(System.nanoTime()-start));
                verifyPattern(target,index++);
                c.enable(name);
                c.process();
            } else {
                c.request(name);
            }
            mark(name);
        }
        Thread.sleep(2000);
        mark("hot");
        c.clear();
        glFinish();
        Thread.sleep(2000);
        mark("released");
        Minecraft.main.destroyBuffers();
    }

    public static void main(String[] args) throws Exception {
        glfwInitHint(GLFW_COCOA_MENUBAR,GLFW_FALSE);
        if (!glfwInit()) throw new IllegalStateException("GLFW unavailable");
        long win=0;
        try {
            glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);
            glfwWindowHint(GLFW_FOCUSED,GLFW_FALSE);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,4);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,1);
            glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT,GLFW_TRUE);
            win=glfwCreateWindow(96,96,"Post effect test",0,0);
            if(win==0) throw new IllegalStateException("No GL context");
            glfwMakeContextCurrent(win);
            GL.createCapabilities();
            RenderSystem.initRenderThread();
            Tesselator.init();
            System.out.println("GL "+glGetString(GL_VERSION));
            if (args.length==1) WarmCaves.run(args[0]);
            else if (args.length==0) {
                check();
                if (SWAP) CheckScreenGL.screenCheck();
            }
            else if (args.length==2 && args[1].equals("--mac-combined")) CombinedEffects.measure(args[0]);
            else if (args.length==2 && args[1].equals("--mac-screen")) CheckScreenGL.measure(args[0]);
            else if (args.length==2) sample(args[0],switch (args[1]) {
                case "--mac-footprint", "--mac-swap" -> true;
                case "--mac-idle-control" -> false;
                default -> throw new IllegalArgumentException(args[1]);
            });
            else throw new IllegalArgumentException("Expected mode and workload");
        } finally {
            if(win!=0)glfwDestroyWindow(win);
            glfwTerminate();
        }
    }
}
