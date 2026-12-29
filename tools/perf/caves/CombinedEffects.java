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
        return CheckScreenGL.bytes(blur,optimized)+CheckScreenGL.bytes(outline,optimized)
                +bytes(caves,Set.of(EFFECTS));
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
            assert fullSize==9 : "partial clear "+i;
            GlStateManager._disableScissorTest();
            GlStateManager._colorMask(true,true,true,true);
            GlStateManager._depthMask(true);
            glStencilMask(255);
        }
    }

    @Override public void close() {
        blur.close();
        outline.close();
        try { caves.clear(); }
        catch (Exception e) { throw new IllegalStateException(e); }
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
                    all.draw(pixels);
                    all.checkReset();
                    all.draw(pixels);
                    all.fallbacks();
                    Minecraft.main.resize(143,111,true);
                    fullSize=0;
                    all.resize();
                    assert fullSize==9;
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
        System.out.println("PASS combined "+matches+" comparisons, same size 9 -> 0, changed size 9, masked fallback 9");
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
                all.draw(null);
                glFinish();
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
