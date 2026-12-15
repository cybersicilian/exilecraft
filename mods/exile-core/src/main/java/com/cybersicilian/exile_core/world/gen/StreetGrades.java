package com.cybersicilian.exile_core.world.gen;

import java.util.Arrays;
import java.util.function.IntBinaryOperator;

/** Bounds on earth moving under rigid lots and on the last few blocks of a street.
 * Inputs and outputs are relative floor heights, in the plan's coordinates. */
final class StreetGrades {
    private StreetGrades() {}

    /** Intersect the permitted floor intervals with the slopes reachable from every other lot.
     * Equality with the high bound is legal. An impossible site gets no foundation. */
    static boolean fit(int width, int[] low, int[] high, int[] preferred) {
        int n = preferred.length;
        for (int pass = 0; pass < 2; pass++) {
            int d = pass == 0 ? 1 : -1;
            for (int k = 0; k < n; k++) {
                int i = pass == 0 ? k : n - k - 1;
                if (i % width != (pass == 0 ? 0 : width - 1)) constrain(i, i-d, low, high);
                if (i-d*width >= 0 && i-d*width < n) constrain(i, i-d*width, low, high);
                if (low[i] > high[i]) return false;
            }
        }
        for (int i=0; i<n; i++) {
            // Commit in row order, keeping every later interval reachable.
            if (i % width != 0) constrain(i,i-1,low,high);
            if (i >= width) constrain(i,i-width,low,high);
            if (low[i] > high[i]) return false;
            low[i] = high[i] = preferred[i] = Math.clamp(preferred[i],low[i],high[i]);
        }
        return true;
    }

    private static void constrain(int i, int j, int[] low, int[] high) {
        low[i] = Math.max(low[i], low[j]-3);
        high[i] = Math.min(high[i], high[j]+3);
    }

    /** Fit the apron inside the template. A road cell can move only within walking
     * distance of its fixed neighbours. The exterior itself is never overwritten.
     * Persist triples rather than resampling already modified terrain on reload. */
    static int[] approaches(int w, int h, boolean[] road, IntBinaryOperator grade, IntBinaryOperator outside) {
        int[] base = new int[w*h], target = new int[w*h], radius = new int[w*h];
        int[] active = new int[w*h];
        int count = 0;
        for (int z=0;z<h;z++) for (int x=0;x<w;x++) {
            int i = z*w+x;
            base[i] = target[i] = grade.applyAsInt(x,z);
            if (!road[i]) continue;
            int dx = x<4 ? -1 : x>=w-4 ? 1 : 0;
            int dz = z<4 ? -1 : z>=h-4 ? 1 : 0;
            if ((dx==0)==(dz==0)) continue;
            int distance = dx==0 ? Math.min(z,h-z-1) : Math.min(x,w-x-1);
            // Only the streaks running out of town. Leave lanes parallel to the edge alone.
            int step = dx + w*dz, end = i + distance*step;
            if (!road[end] || !road[end-step] || !road[end-2*step] || !road[end-3*step] || !road[end-4*step]) continue;
            active[count++] = i;
            radius[i] = 4-distance;
        }
        for (int j=0;j<count;j++) {
            int i=active[j], x=i%w, z=i/w;
            int dx = x<4 ? -1 : x>=w-4 ? 1 : 0, dz = z<4 ? -1 : z>=h-4 ? 1 : 0;
            if (radius[i]==4) target[i] = Math.clamp(outside.applyAsInt(x+dx,z+dz),base[i]-4,base[i]+4);
        }
        for (int j=0;j<count;j++) {
            int i=active[j], r=radius[i];
            if (r==4) continue;
            int step = i%w<4 ? -1 : i%w>=w-4 ? 1 : i/w<4 ? -w : w;
            int exit = i+(4-r)*step;
            target[i]=base[i]+(int)Math.round((target[exit]-base[i])*r/4.0);
        }
        // Project back toward the original walkable field. Each correction reduces
        // absolute displacement, and never moves a house or a neighbouring yard.
        boolean changed;
        do {
            changed = false;
            for (int j=0;j<count;j++) {
                int i=active[j], before=target[i];
                if (before==base[i]) continue;
                if (i%w>0) relax(i,i-1,base,target);
                if (i%w<w-1) relax(i,i+1,base,target);
                if (i>=w) relax(i,i-w,base,target);
                if (i<w*(h-1)) relax(i,i+w,base,target);
                changed |= target[i]!=before;
            }
        } while (changed);
        int[] out = new int[count*3];
        int used=0;
        for (int j=0;j<count;j++) {
            int i=active[j];
            if (target[i]==base[i]) continue;
            out[used++]=i%w;
            out[used++]=i/w;
            out[used++]=target[i];
        }
        return Arrays.copyOf(out, used);
    }

    private static void relax(int i, int j, int[] base, int[] target) {
        if (target[i]>base[i]) target[i]=Math.max(base[i], Math.min(target[i],target[j]+1));
        else if (target[i]<base[i]) target[i]=Math.min(base[i], Math.max(target[i],target[j]-1));
    }
}
