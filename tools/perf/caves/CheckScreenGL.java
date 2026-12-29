import com.cybersicilian.exile_core.client.perf.CavePostChain.Eager;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import static org.lwjgl.opengl.GL32C.*;

/** Exercise both private screen effects using the real packaged shader programs. */
final class CheckScreenGL extends CheckCaveGL {
    static final List<String> NAMES=List.of("blur","entity_outline");

    static ResourceLocation id(String name) {
        return ResourceLocation.withDefaultNamespace("shaders/post/"+name+".json");
    }

    static PostChain load(String name, boolean optimize) throws Exception {
        var main=Minecraft.main;
        PostChain chain=optimize ? Eager.screenEffect(null,Minecraft.resources,main,id(name))
                : new PostChain(null,Minecraft.resources,main,id(name));
        assert chain!=null;
        chain.resize(main.width,main.height);
        return chain;
    }

    static RenderTarget output(PostChain chain) {
        var target=chain.getTempTarget("final");
        return target!=null ? target : Minecraft.main;
    }

    static long bytes(PostChain chain, boolean optimize) {
        return bytes(chain,optimize,new java.util.HashSet<>());
    }

    static long bytes(PostChain chain, boolean optimize, java.util.Set<Integer> swaps) {
        var swap=chain.getTempTarget("swap");
        var main=Minecraft.main;
        int w=main.width, h=main.height;
        assert swap.width==w && swap.height==h && swap.isStencilEnabled()==main.isStencilEnabled();
        assert swap.useDepth!=optimize && (swap.getDepthTextureId()==-1)==optimize;
        long total=imageBytes(swap.getColorTextureId(),w,h);
        if (!swaps.add(swap.getColorTextureId())) total=0;
        if (!optimize) total+=imageBytes(swap.getDepthTextureId(),w,h);
        else if (swap.isStencilEnabled()) total+=maskBytes(swap);
        var out=output(chain);
        assert out.useDepth && out.isStencilEnabled()==main.isStencilEnabled();
        assert out.width==w && out.height==h && glIsTexture(out.getDepthTextureId());
        if (out!=main) total+=imageBytes(out.getColorTextureId(),w,h)+imageBytes(out.getDepthTextureId(),w,h);
        return total;
    }

    static void draw(PostChain chain, int index, boolean masks) {
        var out=output(chain);
        var swap=chain.getTempTarget("swap");
        out.setClearColor(0,0,0,0);
        out.clear(true);
        if(out==Minecraft.main) chain.setUniform("Radius",3f);
        verifyPattern(out,index);
        if (masks && out.isStencilEnabled()) {
            patternMask(out,index,true);
            patternMask(swap,index+4,true);
            glEnable(GL_STENCIL_TEST);
            glStencilFunc(GL_NOTEQUAL,0,255);
            glStencilOp(GL_KEEP,GL_KEEP,GL_KEEP);
        }
        chain.process(.5f);
        glDisable(GL_STENCIL_TEST);
        if (masks && out.isStencilEnabled()) {
            patternMask(out,index,false);
            patternMask(swap,index+4,false);
        }
        assert glGetError()==GL_NO_ERROR;
    }

    static void measure(String mode) throws Exception {
        boolean optimize=switch (mode) {
            case "original" -> false;
            case "color" -> true;
            default -> throw new IllegalArgumentException(mode);
        };
        Minecraft.resources=files("vanilla");
        Minecraft.main=new TextureTarget(3456,2168,true,true);
        stencil(true);
        for (boolean warm:new boolean[]{false,true}) {
            try (var blur=load("blur",warm); var outline=load("entity_outline",warm)) {
                draw(blur,1,false);
                draw(outline,2,false);
            }
        }
        glFinish();
        Thread.sleep(5000);
        mark("empty");
        try (var blur=load("blur",optimize); var outline=load("entity_outline",optimize)) {
            System.out.println("screen attachment bytes "+(bytes(blur,optimize)+bytes(outline,optimize)));
            mark("idle");
            Thread.sleep(2000);
            mark("settled");
            draw(blur,1,false);
            draw(outline,2,false);
            glFinish();
            Thread.sleep(2000);
            mark("hot");
        }
        glFinish();
        Thread.sleep(2000);
        mark("released");
        Minecraft.main.destroyBuffers();
    }

    // Sharing is valid only for complete write/read pairs with no extra inputs.
    private static void checkPasses(String name) throws Exception {
        try (var reader=Minecraft.resources.getResourceOrThrow(id(name)).openAsReader()) {
            var root=com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            var passes=root.getAsJsonArray("passes");
            boolean blur=name.equals("blur");
            String output=blur ? "minecraft:main" : "final";
            assert passes.size()==(blur ? 6 : 4);
            for (int i=0;i<passes.size();i++) {
                var pass=passes.get(i).getAsJsonObject();
                assert !pass.has("auxtargets");
                assert pass.get("intarget").getAsString().equals(i%2==0 ? output : "swap");
                assert pass.get("outtarget").getAsString().equals(i%2==0 ? "swap" : output);
            }
        }
    }

    static void screenCheck() throws Exception {
        Minecraft.resources=files("vanilla");
        for (var name:NAMES) checkPasses(name);
        int comparisons=0;
        for (int mode=0;mode<3;mode++) {
            Minecraft.main=new TextureTarget(103,87,true,true);
            if (mode>0) stencil(mode==2);
            assert Eager.screenEffect(null,Minecraft.resources,Minecraft.main,id("invert"))==null;
            for (String name:NAMES) {
                assert Eager.screenEffect(null,files("user"),Minecraft.main,id(name))==null;
                int maskId;
                fullSize=tiny=0;
                try (var stock=load(name,false); var optimized=load(name,true)) {
                    int targets=name.equals("blur") ? 1 : 2;
                    // Stock allocates at construction, optionally for stencil, then at resize.
                    // The optimized chain allocates at full resolution only during resize.
                    assert fullSize==targets*(mode==0 ? 3 : 4) : fullSize;
                    assert tiny==targets+(mode>0 ? targets-1 : 0) : tiny;
                    for (int i=0;i<3;i++) {
                        int w=113+4*i,h=91+7*i;
                        if(i!=0) {
                            Minecraft.main.resize(w,h,true);
                            stock.resize(w,h);
                            optimized.resize(w,h);
                        }
                        assert bytes(optimized,true)<bytes(stock,false);
                        draw(stock,i,true);
                        byte[] original=read(output(stock));
                        assert !Arrays.equals(original,new byte[original.length]) : name+" blank";
                        draw(optimized,i,true);
                        assert Arrays.equals(original,read(output(optimized))) : name+" pixel mismatch "+mode;
                        comparisons++;
                    }
                    maskId=mode==0 ? 0 : mask(optimized.getTempTarget("swap"));
                }
                assert maskId==0 || !glIsRenderbuffer(maskId);
                assert glGetError()==GL_NO_ERROR;
            }
            Minecraft.main.destroyBuffers();
        }
        System.out.println("PASS blur and outline "+comparisons+" comparisons, masks, resize, custom packs and release");
    }
}
