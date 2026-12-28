package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** Independent lossless records for each frame of the actual generated mip chain.
 * The original sheet stays available for item models, CPU sampling and transparency. */
final class StripFrames {
    final int levels;
    final int edge;
    private final byte[][] records = new byte[64][];
    private final byte[] scratch;
    private int bytes;

    private StripFrames(int edge, int levels) {
        this.edge = edge;
        this.levels = levels;
        int length = 0;
        for (int i=1; i<levels; i++) length += (edge >> i)*(edge >> i)*4;
        scratch = new byte[length];
    }

    // Delta against the four pixels already resident at the previous level.
    // The predictor can differ from the active renderer's gamma and alpha rules.
    // Keep the full modular residual for every channel including alpha.
    private static int predict(NativeImage prior,int x,int y) {
        int a=prior.getPixelRGBA(x,y), b=prior.getPixelRGBA(x+1,y);
        int c=prior.getPixelRGBA(x,y+1), d=prior.getPixelRGBA(x+1,y+1);
        int color=0;
        for(int k=0;k<32;k+=8) {
            int sum=((a>>>k)&255)+((b>>>k)&255)+((c>>>k)&255)+((d>>>k)&255);
            color |= (sum>>2)<<k;
        }
        return color;
    }

    static StripFrames pack(NativeImage[] images) {
        if (images.length < 2 || images.length > 5) return null;
        for (int i=0; i<images.length; i++) {
            var image=images[i];
            if (image==null || image.format()!=NativeImage.Format.RGBA || image.getWidth()!=(64>>i)
                    || image.getHeight()!=(4096>>i)) return null;
        }
        var frames=new StripFrames(64,images.length);
        var deflater=new Deflater(Deflater.BEST_SPEED);
        var inflater=new Inflater();
        byte[] packed=new byte[frames.scratch.length+128];
        byte[] verify=new byte[frames.scratch.length];
        try {
            for (int index=0; index<64; index++) {
                int at=0;
                for (int i=1; i<images.length; i++) {
                    int side=64>>i;
                    for (int y=0; y<side; y++) for (int x=0; x<side; x++) {
                        int color=images[i].getPixelRGBA(x,index*side+y);
                        int prior=predict(images[i-1],x*2,(index*side+y)*2);
                        for (int k=0; k<32; k+=8) frames.scratch[at++]=(byte)((color>>>k)-(prior>>>k));
                    }
                }
                deflater.reset();
                deflater.setInput(frames.scratch);
                deflater.finish();
                int n=deflater.deflate(packed);
                if (!deflater.finished()) return null;
                frames.records[index]=java.util.Arrays.copyOf(packed,n);
                frames.bytes+=n;
                frames.decode(index,inflater,verify);
                if (!java.util.Arrays.equals(verify,frames.scratch)) return null;
            }
        } finally {
            inflater.end();
            deflater.end();
        }
        // Leave room for object headers, zlib state and the second pair of full-sized frames.
        return frames.residentBytes()+65536 < frames.rawBytes() ? frames : null;
    }

    int rawBytes() { return 64*scratch.length; }
    int residentBytes() { return bytes+3*scratch.length+2*edge*edge*4; }

    private void decode(int index, Inflater in, byte[] out) {
        in.reset();
        in.setInput(records[index]);
        try {
            if (in.inflate(out)!=out.length || !in.finished()) throw new IllegalStateException("Incomplete frame");
        } catch (DataFormatException e) {
            throw new IllegalStateException("Damaged frame",e);
        }
    }

    void fill(int index, NativeImage[] target, int row, Inflater in) {
        decode(index,in,scratch);
        int at=0;
        for (int i=1;i<levels;i++) {
            int side=edge>>i;
            for (int y=0;y<side;y++) for (int x=0;x<side;x++) {
                int prior=predict(target[i-1],x*2,(row*side+y)*2);
                int pixel=0;
                for(int k=0;k<32;k+=8) pixel |= (((prior>>>k)+scratch[at++])&255)<<k;
                target[i].setPixelRGBA(x,row*side+y,pixel);
            }
        }
    }

    NativeImage[] images(NativeImage base, int rows) {
        NativeImage[] chain=new NativeImage[levels];
        chain[0]=base;
        try {
            for (int i=1;i<levels;i++) chain[i]=new NativeImage(edge>>i,(edge>>i)*rows,false);
            return chain;
        } catch (RuntimeException | Error e) {
            for (int i=1;i<levels;i++) if (chain[i]!=null) chain[i].close();
            throw e;
        }
    }

    void restore(CompactSprites.AuditedStrip sprite) {
        var in=new Inflater();
        try {
            var chain=images(sprite.getOriginalImage(),64);
            try {
                for (int i=0;i<64;i++) fill(i,chain,i,in);
                sprite.byMipLevel=chain;
            } finally {
                if (sprite.byMipLevel!=chain) for (int i=1;i<levels;i++) chain[i].close();
            }
        } finally { in.end(); }
    }
}
