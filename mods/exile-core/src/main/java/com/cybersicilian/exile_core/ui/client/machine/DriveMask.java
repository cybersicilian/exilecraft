package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.DETAIL;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.IntBinaryOperator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Small CPU-side silhouettes for the mounted dies. Sample the same atlas as
 * the extrusion pass, once on reload. No GPU readback or I/O while pointing. */
final class DriveMask {
    private final int width,height;
    private final BitSet opaque;

    private DriveMask(int width,int height,IntBinaryOperator alpha) {
        this.width=width;
        this.height=height;
        opaque=new BitSet(width*height);
        for(int y=0;y<height;y++)for(int x=0;x<width;x++)
            if(alpha.applyAsInt(x,y)>=96)opaque.set(y*width+x);
    }
    boolean contains(double u,double v) {
        return u>=0 && u<1 && v>=0 && v<1 && opaque.get((int)(v*height)*width+(int)(u*width));
    }

    static DriveMask atlas(InstrumentSprite s,int w,int h,IntBinaryOperator alpha) {
        return new DriveMask(s.width*DETAIL,s.height*DETAIL,(x,y)->alpha.applyAsInt(
                (int)((s.u+x+.5)*w/InstrumentSprite.SIZE),(int)((s.v+y+.5)*h/InstrumentSprite.SIZE)));
    }

    private record Cuts(Map<InstrumentSprite,DriveMask> dies,Map<String,DriveMask> art) {}
    private static volatile Cuts cuts=new Cuts(Map.of(),Map.of());

    static boolean contains(Layer l,double u,double v) {
        var mask=l.sprite()==null?cuts.art.get(l.art()):cuts.dies.get(l.sprite());
        return mask!=null && mask.contains(u,v);
    }

    static void install(Map<InstrumentSprite,DriveMask> dies,Map<String,DriveMask> art) {
        cuts=new Cuts(Map.copyOf(dies),Map.copyOf(art));
    }

    static void reload(ResourceManager resources,Set<Rig> plans,NativeImage sheet) {
        var stock=new EnumMap<InstrumentSprite,DriveMask>(InstrumentSprite.class);
        var art=new HashMap<String,DriveMask>();
        for(var plan:plans) for(var l:plan.layers()) {
            if(l.component().isEmpty()) continue;
            if(l.sprite()!=null) {
                stock.computeIfAbsent(l.sprite(),s->atlas(s,sheet.getWidth(),sheet.getHeight(),
                        (x,y)->sheet.getPixelRGBA(x,y)>>>24));
            } else if(!art.containsKey(l.art())) {
                // A high-resolution replacement still occupies at most the 160 x 112 bay.
                try(var in=resources.open(ResourceLocation.parse(l.art()));var im=NativeImage.read(in)) {
                    int w=min(160,im.getWidth()),h=min(112,im.getHeight());
                    art.put(l.art(),new DriveMask(w,h,(x,y)->im.getPixelRGBA(
                            (int)((x+.5)*im.getWidth()/w),(int)((y+.5)*im.getHeight()/h))>>>24));
                } catch(IOException | RuntimeException ex) {
                    ExileCore.LOGGER.warn("Cannot trace machine fitting {}",l.art(),ex);
                    art.put(l.art(),new DriveMask(1,1,(x,y)->0));
                }
            }
        }
        install(stock,art);
    }
}
