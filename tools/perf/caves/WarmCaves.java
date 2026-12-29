import com.mojang.blaze3d.pipeline.TextureTarget;
import com.cybersicilian.exile_core.client.perf.CaveOutput;
import java.util.*;
import net.minecraft.client.Minecraft;
import static org.lwjgl.opengl.GL32C.*;

final class WarmCaves extends CheckCaveGL {
    static final String OPTION="exilecraft.experiment.warmCaves";

    static void set(boolean warm) {
        System.setProperty(OPTION, Boolean.toString(warm));
    }

    static List<byte[]> draw(CaveRegistry c, List<String> order, boolean warm) throws Exception {
        set(warm);
        c.resize(136,107);
        fullSize=tiny=0;
        c.reload();
        assert fullSize==(warm ? 2 : 4) : "load "+fullSize;
        c.resize(147,102);
        List<byte[]> result = new ArrayList<>();
        var seen = new HashSet<String>();
        for (String name:order) {
            c.clearEnabled();
            var old = c.before(name);
            assert (old instanceof CaveOutput)==warm;
            assert old.width==(warm ? 1 : 147);
            int count=fullSize;
            var t=activate(c,name);
            assert t==old && t.width==147 && t.height==102;
            assert fullSize-count==(warm && !seen.isEmpty() ? 1 : 0);
            seen.add(name);
            var ids=new HashSet<Integer>();
            for (String n:EFFECTS) {
                var out=c.before(n);
                assert ids.add(out.getColorTextureId()) && ids.add(out.getDepthTextureId());
                assert out.width==(!warm || seen.contains(n) ? 147 : 1);
                if(!seen.contains(n)) continue;
                assert Arrays.equals(read(out),new byte[out.width*out.height*4]);
                int i=List.of(EFFECTS).indexOf(n);
                verifyPattern(out,i);
                if (out.isStencilEnabled()) {
                    patternMask(out,i,true);
                    patternMask(c.chain(n).getTempTarget("swap"),i+3,true);
                }
                c.enable(n);
            }
            if (Minecraft.main.isStencilEnabled()) {
                glEnable(GL_STENCIL_TEST);
                glStencilFunc(GL_NOTEQUAL,0,255);
                glStencilOp(GL_KEEP,GL_KEEP,GL_KEEP);
            }
            c.process();
            glDisable(GL_STENCIL_TEST);
            for (String n:order) if (seen.contains(n)) {
                var out=c.before(n);
                if(out.isStencilEnabled()) {
                    int i=List.of(EFFECTS).indexOf(n);
                    patternMask(out,i,false);
                    patternMask(c.chain(n).getTempTarget("swap"),i+3,false);
                }
                byte[] actual=read(out);
                assert !Arrays.equals(actual,new byte[actual.length]);
                result.add(actual);
            }
            assert glGetError()==GL_NO_ERROR;
        }
        int count=fullSize;
        for(String key:EFFECTS) c.chain(key).resize(147,102);
        assert fullSize==count;
        c.resize(187,146);
        bytes(c,Set.of(EFFECTS));
        var old=c.before(order.get(0));
        int id=old.frameBufferId, color=old.getColorTextureId(),depth=old.getDepthTextureId();
        c.clear();
        assert old.frameBufferId==-1 && !glIsFramebuffer(id) && !glIsTexture(color) && !glIsTexture(depth);
        return result;
    }

    static void checkWarm(CaveRegistry c) throws Exception {
        int comparisons=0;
        for (int stencil : new int[]{0,1,2}) {
            Minecraft.main=new TextureTarget(113,90,true,true);
            if(stencil>0) stencil(stencil==2);
            set(true);
            c.reload();
            var output=c.before(EFFECTS[0]);
            var group=CaveOutput.class.getDeclaredField("batch");
            var spare=CaveOutput.Batch.class.getDeclaredField("spare");
            group.setAccessible(true);
            spare.setAccessible(true);
            var reserve=(CaveOutput)spare.get(group.get(output));
            int fbo=reserve.frameBufferId, color=reserve.getColorTextureId(), depth=reserve.getDepthTextureId();
            assert glIsFramebuffer(fbo) && glIsTexture(color) && glIsTexture(depth);
            c.clear();
            assert !glIsFramebuffer(fbo) && !glIsTexture(color) && !glIsTexture(depth);
            for (int first=0;first<3;first++) {
                for(int step=1;step<=2;step++) {
                    var order=List.of(EFFECTS[first],EFFECTS[(first+step)%3],EFFECTS[(first+step*2)%3]);
                    var a=draw(c,order,false);
                    var b=draw(c,order,true);
                    assert a.size()==6 && b.size()==6;
                    for(int i=0;i<a.size();i++) {
                        assert Arrays.equals(a.get(i),b.get(i)) : "pixel diff "+order+" "+i;
                        comparisons++;
                    }
                }
                String name=EFFECTS[first];
                byte[] reference=null;
                for (boolean warm : new boolean[]{false,true}) {
                    set(warm);
                    c.reload();
                    c.reload();
                    int count=fullSize;
                    c.enable(name);
                    c.process();
                    assert fullSize==count && c.before(name).width==Minecraft.main.width;
                    byte[] processed=read(c.before(name));
                    if (!warm) reference=processed;
                    else {
                        assert Arrays.equals(processed,reference) : "queued "+name;
                        comparisons++;
                    }
                    c.clearEnabled();
                    assert Arrays.equals(read(c.before(name)),new byte[Minecraft.main.width*Minecraft.main.height*4]);
                    c.clear();
                }
            }
            Minecraft.resources=files(true);
            c.reload();
            for(String name:EFFECTS) assert c.before(name).getClass()==TextureTarget.class;
            c.clear();
            Minecraft.resources=files(false);
            System.setProperty(DEFER,"true");
            c.reload();
            for(String name:EFFECTS) assert c.before(name).getClass()==TextureTarget.class && c.before(name).width==1;
            c.clear();
            System.setProperty(DEFER,"false");
            Minecraft.main.destroyBuffers();
            assert glGetError()==GL_NO_ERROR;
        }
        System.out.println("PASS "+comparisons+" exact images, all orders, stencil, first allocation, queued first, reload, resize, custom and deferred paths");
    }

    static void run(String mode) throws Exception {
        Minecraft.resources=files(false);
        var c=new CaveRegistry(OfflineMixin.start("caves.json"));
        if(mode.equals("check")) {
            if (!Boolean.getBoolean("exilecraft.compact")) {
                set(true);
                Minecraft.main=new TextureTarget(96,80,true,true);
                c.reload();
                for(String name:EFFECTS) assert c.before(name).getClass()==TextureTarget.class;
                c.clear();
                Minecraft.main.destroyBuffers();
            }
            System.setProperty("exilecraft.experiment.shared","true");
            checkWarm(c);
            return;
        }
        System.setProperty("exilecraft.experiment.shared","true");
        boolean high=Boolean.getBoolean("fixture.high");
        boolean warm=mode.equals("auto");
        Minecraft.main=new TextureTarget(high?3456:1920,high?2168:1080,true,true);
        stencil(true);
        for(boolean test:new boolean[]{false,true}) {
            set(test);
            c.reload();
            for(String n:EFFECTS) c.request(n);
            c.clear();
        }
        glFinish();
        set(warm);
        mark("start");
        c.reload();
        for (String name:EFFECTS) {
            assert (c.before(name) instanceof CaveOutput)==warm;
            assert c.before(name).width==(warm ? 1 : Minecraft.main.width);
        }
        mark("idle");
        long[] times=new long[3];
        String[] stages={"one","two","three"};
        for (int i=0;i<3;i++) {
            long start=System.nanoTime();
            var t=c.request(EFFECTS[2-i]);
            glFinish();
            times[i]=System.nanoTime()-start;
            assert t.width==Minecraft.main.width && t.height==Minecraft.main.height;
            for (int j=0;j<3;j++)
                assert c.before(EFFECTS[2-j]).width==(warm && j>i ? 1 : Minecraft.main.width);
            mark(stages[i]);
        }
        c.clear();
        mark("released");
        System.out.println("PASS caveReserve optimized="+warm+" first="+times[0]+" second="+times[1]+" third="+times[2]);
        Minecraft.main.destroyBuffers();
    }
}
