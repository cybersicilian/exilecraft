package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Project a provider's ordered pieces onto chunks, including starts reloaded
 * from disk. Unknown or moving footprints are always visited in their original
 * position. Keep the complete list for the pivot, save, and afterPlace. */
public final class PiecePlan<T> {
    public record Footprint(int x0,int z0,int x1,int z1) {
        boolean covers(int x,int z) {
            return x>=x0 && x<=x1 && z>=z0 && z<=z1;
        }
    }

    private final List<T> all;
    private final List<T> dynamic;
    private final List<List<T>> cells;
    private final int left,top,width,height;

    public PiecePlan(List<T> pieces, Function<T,Footprint> stable) {
        all=pieces;
        var boxes=new ArrayList<Footprint>(pieces.size());
        var moving=new ArrayList<T>();
        int x0=Integer.MAX_VALUE,z0=Integer.MAX_VALUE,x1=Integer.MIN_VALUE,z1=Integer.MIN_VALUE;
        for (T piece : pieces) {
            var box=stable.apply(piece);
            boxes.add(box);
            if (box==null) {
                moving.add(piece);
            } else {
                x0=Math.min(x0,box.x0);
                z0=Math.min(z0,box.z0);
                x1=Math.max(x1,box.x1);
                z1=Math.max(z1,box.z1);
            }
        }
        left=x0;
        top=z0;
        width=x1-x0+1;
        height=z1-z0+1;
        dynamic=List.copyOf(moving);
        // A datapack can describe an arbitrarily wide bridge. Bound memory
        // and fall back to the original ordered scan for pathological graphs.
        if (moving.size()==pieces.size() || width<=0 || height<=0 || width>32 || height>32
                || (long)width*height*pieces.size()>32768) {
            cells=null;
            return;
        }
        cells=new ArrayList<>(width*height);
        for (int z=0;z<height;z++) for (int x=0;x<width;x++) {
            var local=new ArrayList<T>();
            for (int i=0;i<boxes.size();i++) {
                var b=boxes.get(i);
                if (b==null || b.covers(left+x,top+z)) local.add(pieces.get(i));
            }
            cells.add(List.copyOf(local));
        }
    }

    public List<T> at(int x,int z) {
        if (cells==null) return all;
        int a=x-left, b=z-top;
        return a<0 || a>=width || b<0 || b>=height ? dynamic : cells.get(b*width+a);
    }
}
