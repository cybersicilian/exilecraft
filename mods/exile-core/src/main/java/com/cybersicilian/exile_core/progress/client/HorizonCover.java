package com.cybersicilian.exile_core.progress.client;

import java.util.HashMap;
import java.util.Map;

/** A small forward fan of terrain samples. Only a confirmed missing column
 * contracts the far view. Unavailable data (e.g. a disconnected level) is unknown. */
final class HorizonCover {
    interface Probe {
        Boolean present(int x, int z);
    }

    private record Sample(boolean present, long until) {}
    private final Map<Long,Sample> samples = new HashMap<>();
    private int ray;

    /** Called by one worker. Check the nearer bands first, and rotate the
     * first ray so a stream of misses cannot starve the edges of the view. */
    int distance(int x, int z, double yaw, int view, int lod, long now, Probe probe) {
        int reads = 0, edge = lod;
        samples.values().removeIf(s -> now >= s.until);
        if (samples.size() > 512) samples.clear();
        int start = ray;
        ray = (ray+1)%5;
        for (int d=view+32; d<Math.min(lod,view+512) && d-48<edge; d+=64) {
            for (int i=0;i<5;i++) {
                double angle = Math.toRadians(yaw + (((i+start)%5)-2)*24);
                int bx=x-(int)Math.round(Math.sin(angle)*d);
                int bz=z+(int)Math.round(Math.cos(angle)*d);
                // Cache the actual chunk, not the entire DH section. Sections may
                // be partially populated just outside the vanilla view.
                long key = ((long)(bx >> 4)<<32) | ((bz >> 4)&0xffffffffL);
                Sample sample = samples.get(key);
                if (sample == null && reads<8) {
                    reads++;
                    Boolean present = probe.present(bx,bz);
                    if (present == null) continue;
                    sample = new Sample(present, now + (present ? 120_000 : 3_000));
                    samples.put(key,sample);
                }
                if (sample!=null && !sample.present) edge = Math.min(edge,Math.max(view,d-48));
            }
        }
        return edge;
    }
}
