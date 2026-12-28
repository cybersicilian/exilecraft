package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.zip.Inflater;
import net.caffeinemc.mods.sodium.client.render.texture.SpriteContentsExtension;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteTicker;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;

/** Feed two adjacent frames to the real ticker. Sodium still controls visibility,
 * interpolation, active-frame allocation and upload. Render thread only. */
public final class StripTicker implements SpriteTicker {
    private final CompactSprites.AuditedStrip source;
    private final StripFrames packed;
    private final SpriteContents pair;
    private final SpriteTicker delegate;
    private final Inflater inflater;
    private int ticks;
    private boolean closed;

    public static SpriteTicker tryCreate(CompactSprites.AuditedStrip source) {
        if (!source.ready() || !RenderSystem.isOnRenderThread()
                || !((Object)source instanceof SpriteContentsExtension)) return null;
        try {
            if (PerfApplier.shadersOn()) return null;
            return prepare(source);
        } catch (RuntimeException | LinkageError unsupported) {
            return null;
        }
    }

    static StripTicker prepare(CompactSprites.AuditedStrip source) {
        var meta=source.metadata().getSection(AnimationMetadataSection.SERIALIZER).orElse(null);
        if (meta==null || !meta.isInterpolatedFrames() || meta.getDefaultFrameTime()!=8) return null;
        boolean[] explicit={false};
        meta.forEachFrame((i,t)->explicit[0]=true);
        if (explicit[0]) return null;
        var packed=StripFrames.pack(source.byMipLevel);
        if (packed==null) return null;
        var ticker=new StripTicker(source,packed);
        try {
            source.releaseAfterUpload(()->packed.restore(source));
            return ticker;
        } catch (RuntimeException | Error failure) {
            ticker.close();
            throw failure;
        }
    }

    private StripTicker(CompactSprites.AuditedStrip source, StripFrames packed) {
        this.source=source;
        this.packed=packed;
        int edge=packed.edge;
        var base=new NativeImage(edge,edge*2,false);
        try {
            pair=new SpriteContents(source.name(),new FrameSize(edge,edge),base,source.metadata());
        } catch (RuntimeException | Error failed) {
            base.close();
            throw failed;
        }
        inflater=new Inflater();
        try {
            pair.byMipLevel=packed.images(base,2);
            load(0);
            load(1);
            delegate=java.util.Objects.requireNonNull(pair.createTicker());
        } catch (RuntimeException | Error failed) {
            inflater.end();
            pair.close();
            throw failed;
        }
    }

    private void load(int index) {
        int row=index&1;
        int edge=packed.edge;
        source.getOriginalImage().copyRect(pair.byMipLevel[0],0,index*edge,0,row*edge,edge,edge,false,false);
        packed.fill(index,pair.byMipLevel,row,inflater);
    }

    @Override public void tickAndUpload(int x, int y) {
        if (closed) return;
        RenderSystem.assertOnRenderThread();
        var tracked=(SpriteContentsExtension)(Object)source;
        ((SpriteContentsExtension)pair).sodium$setActive(tracked.sodium$isActive());
        delegate.tickAndUpload(x,y);
        tracked.sodium$setActive(false);
        advance();
    }

    void advance() {
        ticks=(ticks+1)&511;
        if ((ticks&7)==0) load(((ticks>>3)+1)&63);
    }

    NativeImage[] activePair() { return pair.byMipLevel; }

    @Override public void close() {
        if (closed) return;
        closed=true;
        try { delegate.close(); }
        finally {
            inflater.end();
            pair.close();
        }
    }
}
