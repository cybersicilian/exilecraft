import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import static org.lwjgl.opengl.GL32C.*;

/** All nine private targets live together. Keep the main target outside the measured difference. */
final class CombinedEffects extends CheckCaveGL implements AutoCloseable {
    private final CaveRegistry caves;
    private final PostChain blur, outline;
    private final List<RenderTarget> targets=new ArrayList<>();
    private final boolean optimized;

    CombinedEffects(CaveRegistry caves, boolean optimized) throws Exception {
        this.caves=caves;
        this.optimized=optimized;
        Minecraft.resources=files("vanilla");
        blur=CheckScreenGL.load("blur",optimized);
        outline=CheckScreenGL.load("entity_outline",optimized);
        Minecraft.resources=files(false);
        caves.reload();
        targets.add(blur.getTempTarget("swap"));
        targets.add(outline.getTempTarget("swap"));
        targets.add(outline.getTempTarget("final"));
        for (var name:EFFECTS) {
            targets.add(caves.chain(name).getTempTarget("swap"));
            targets.add(caves.before(name));
        }
        assert targets.stream().map(t -> t.frameBufferId).distinct().count()==9;
    }

    private long storage() throws Exception {
        var swaps = new java.util.HashSet<Integer>();
        return CheckScreenGL.bytes(blur,optimized,swaps)+CheckScreenGL.bytes(outline,optimized,swaps)
                +bytes(caves,Set.of(EFFECTS),swaps);
    }

    private void resize() throws Exception {
        int w=Minecraft.main.width,h=Minecraft.main.height;
        blur.resize(w,h);
        outline.resize(w,h);
        for (var name:EFFECTS) caves.chain(name).resize(w,h);
    }

    private void draw(List<byte[]> result) throws Exception {
        for (var chain:List.of(blur,outline)) {
            CheckScreenGL.draw(chain,chain==blur ? 1 : 2,result!=null);
            if (result!=null) result.add(read(CheckScreenGL.output(chain)));
        }
        caves.clearEnabled();
        int index=0;
        for (var name:EFFECTS) {
            var target=caves.request(name);
            target.clear(true);
            verifyPattern(target,index++);
            caves.enable(name);
        }
        caves.process();
        if (result!=null) for (var name:EFFECTS) result.add(read(caves.before(name)));
        assert glGetError()==GL_NO_ERROR;
    }

    private void checkLayout() {
        var colors=new java.util.HashSet<Integer>();
        var masks=new java.util.HashSet<Integer>();
        for (var target : targets) {
            int id=target.getColorTextureId();
            assert glIsTexture(id);
            if (target.useDepth) assert colors.add(id);
            else {
                assert id==targets.get(0).getColorTextureId();
                colors.add(id);
                if (target.isStencilEnabled()) assert masks.add(mask(target));
            }
        }
        assert colors.size()==(optimized ? 5 : 9) : colors;
    }

    private void isolation() {
        var first = targets.get(0);
        var second = targets.get(1);
        int w = first.width, h = first.height, id = first.getColorTextureId();
        var a = (com.cybersicilian.exile_core.client.perf.CavePostChain.Scratch)first;
        var b = (com.cybersicilian.exile_core.client.perf.CavePostChain.Scratch)second;
        first.bindWrite(false);
        glClearBufferfv(GL_COLOR,0,new float[]{1,0,1,1});
        first.unbindWrite();
        byte[] marker = read(first);
        try (var outer = a.beginPasses()) {
            // A full nested invocation has its own color. A second explicit
            // borrow lets us check the temporary texture and stencil lifetime.
            CheckScreenGL.draw(outline,2,false);
            assert Arrays.equals(marker,read(first));
            int privateMask = second.isStencilEnabled() ? mask(second) : 0;
            int scratch;
            try (var inner = b.beginPasses()) {
                scratch = second.getColorTextureId();
                assert scratch != id && glIsTexture(scratch);
                assert privateMask==0 || mask(second)==privateMask;
                second.clear(true);
                int sub;
                try (var recursive = b.beginPasses()) {
                    sub = second.getColorTextureId();
                    assert sub!=scratch && sub!=id && glIsTexture(sub);
                }
                assert !glIsTexture(sub) && second.getColorTextureId()==scratch;
            }
            assert !glIsTexture(scratch) && second.getColorTextureId()==id;
            assert Arrays.equals(marker,read(first));
        }

        // Partial clears must never expose another chain's colors. Both
        // masks must be restored for the actual draw.
        GlStateManager._enableScissorTest();
        glScissor(1,2,5,6);
        GlStateManager._colorMask(true,false,false,true);
        second.clear(true);
        int[] channels = new int[4];
        glGetIntegerv(GL_COLOR_WRITEMASK, channels);
        assert glIsEnabled(GL_SCISSOR_TEST) && Arrays.equals(channels,new int[]{1,0,0,1});
        GlStateManager._disableScissorTest();
        GlStateManager._colorMask(true,true,true,true);
        assert Arrays.equals(read(second),new byte[w*h*4]);

        // A holder can leave and rejoin without disturbing remaining users.
        first.setFilterMode(GL_LINEAR);
        try (var pass = b.beginPasses()) {
            GlStateManager._bindTexture(id);
            assert glGetTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER)==GL_NEAREST;
            GlStateManager._bindTexture(0);
        }
        blur.resize(w+3,h+5);
        int moved = first.getColorTextureId();
        assert moved!=id && glIsTexture(id);
        blur.resize(w,h);
        assert !glIsTexture(moved) && first.getColorTextureId()==id;
        checkLayout();
        assert glGetError()==GL_NO_ERROR;
    }

    private void checkReset() throws Exception {
        for (var t:targets) {
            t.setFilterMode(GL_LINEAR);
            t.bindWrite(true);
            glClearBufferfv(GL_COLOR,0,new float[]{1,1,1,1});
            if (t.useDepth) glClearBufferfv(GL_DEPTH,0,new float[4]);
            if (t.isStencilEnabled()) glClearBufferiv(GL_STENCIL,0,new int[]{77,0,0,0});
            t.unbindWrite();
        }
        fullSize=0;
        resize();
        assert fullSize==(optimized ? 0 : 9) : fullSize;
        assert glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)==0 && glGetInteger(GL_READ_FRAMEBUFFER_BINDING)==0;
        assert glGetInteger(GL_TEXTURE_BINDING_2D)==0 && glIsEnabled(GL_DEPTH_TEST);
        for (var t:targets) {
            assert Arrays.equals(read(t),new byte[t.width*t.height*4]) : "old color";
            GlStateManager._bindTexture(t.getColorTextureId());
            assert glGetTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER)==GL_NEAREST;
            GlStateManager._bindTexture(0);
            t.bindWrite(false);
            if (t.useDepth) {
                float[] value=new float[1];
                glReadPixels(0,0,1,1,GL_DEPTH_COMPONENT,GL_FLOAT,value);
                assert value[0]==1 : "old depth";
            }
            if (optimized && t.isStencilEnabled()) {
                int[] value=new int[1];
                glReadPixels(0,0,1,1,GL_STENCIL_INDEX,GL_UNSIGNED_INT,value);
                assert value[0]==0 : "old stencil";
            }
            t.unbindWrite();
        }
        assert glGetError()==GL_NO_ERROR;
    }

    private void fallbacks() throws Exception {
        for (int i=0;i<4;i++) {
            if (i==3 && !Minecraft.main.isStencilEnabled()) continue;
            switch (i) {
                case 0 -> GlStateManager._enableScissorTest();
                case 1 -> GlStateManager._colorMask(true,false,true,true);
                case 2 -> GlStateManager._depthMask(false);
                case 3 -> glStencilMask(7);
            }
            fullSize=0;
            resize();
            assert fullSize==(optimized ? 4 : 9) : "partial clear "+i+" count "+fullSize;
            GlStateManager._disableScissorTest();
            GlStateManager._colorMask(true,true,true,true);
            GlStateManager._depthMask(true);
            glStencilMask(255);
        }
    }

    @Override public void close() {
        int first = targets.get(0).getColorTextureId();
        boolean shared = first==targets.get(1).getColorTextureId();
        blur.close();
        assert glIsTexture(first)==shared;
        outline.close();
        assert glIsTexture(first)==shared;
        try { caves.clear(); }
        catch (Exception e) { throw new IllegalStateException(e); }
        assert !glIsTexture(first);
        for (var t:targets) assert t.frameBufferId==-1;
    }

    static void compare(CaveRegistry off,CaveRegistry on) throws Exception {
        System.setProperty(DEFER,"false");
        int matches=0;
        for (int mode=0;mode<3;mode++) {
            List<byte[]> reference=new ArrayList<>();
            for (boolean optimize : new boolean[]{false,true}) {
                Minecraft.main=new TextureTarget(117,97,true,true);
                if (mode>0) stencil(mode==2);
                var pixels=optimize ? new ArrayList<byte[]>() : reference;
                try (var all=new CombinedEffects(optimize ? on : off,optimize)) {
                    all.checkLayout();
                    all.draw(pixels);
                    if (optimize) all.isolation();
                    all.checkReset();
                    all.draw(pixels);
                    all.fallbacks();
                    Minecraft.main.resize(143,111,true);
                    fullSize=0;
                    all.resize();
                    assert fullSize==(optimize ? 5 : 9) : fullSize;
                    all.checkLayout();
                    all.storage();
                    all.draw(pixels);
                }
                Minecraft.main.destroyBuffers();
                if (optimize) {
                    assert pixels.size()==15 && reference.size()==15;
                    for (int i=0;i<pixels.size();i++) {
                        assert Arrays.equals(reference.get(i),pixels.get(i)) : "combined "+mode+"/"+i;
                        matches++;
                    }
                }
            }
        }
        System.out.println("PASS combined "+matches+" comparisons, same size 9 -> 0, changed size 9 -> 5, masked fallback 9 -> 4, nested and clipped swaps, last owner release");
    }

    static void measure(String mode) throws Exception {
        boolean optimize=switch (mode) {
            case "original" -> false;
            case "color" -> true;
            default -> throw new IllegalArgumentException(mode);
        };
        boolean hd=Boolean.getBoolean("fixture.hd");
        Minecraft.main=new TextureTarget(hd ? 1920 : 3456,hd ? 1080 : 2168,true,true);
        stencil(true);
        System.setProperty(DEFER,"false");
        var off=new CaveRegistry(null);
        var on=new CaveRegistry(OfflineMixin.start("caves.json"));
        for (boolean warm:new boolean[]{false,true}) {
            try (var all=new CombinedEffects(warm ? on : off,warm)) {
                all.draw(null);
                all.resize();
            }
        }
        glFinish();
        Thread.sleep(5000);
        mark("empty");
        try (var all=new CombinedEffects(optimize ? on : off,optimize)) {
            System.out.println("combined attachment bytes "+all.storage());
            mark("idle");
            Thread.sleep(2000);
            mark("settled");
            all.draw(null);
            glFinish();
            Thread.sleep(2000);
            mark("hot");
            for (int n=0;n<3;n++) {
                long start=System.nanoTime();
                all.resize();
                glFinish();
                System.out.println("REQUEST resize"+n+" "+(System.nanoTime()-start));
                mark("resize"+n);
                start=System.nanoTime();
                all.draw(null);
                glFinish();
                System.out.println("combined draw ns "+(System.nanoTime()-start));
                Thread.sleep(2000);
            }
            mark("redrawn");
        }
        glFinish();
        Thread.sleep(2000);
        mark("released");
        Minecraft.main.destroyBuffers();
    }
}
