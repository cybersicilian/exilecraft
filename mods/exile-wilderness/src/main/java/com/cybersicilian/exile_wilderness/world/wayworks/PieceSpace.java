package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.ArrayList;

/** Jigsaw boxes occupy whole blocks. A candidate inset by a quarter block
 * intersects a removed box iff their inclusive integer intervals overlap.
 * Interior connections use a separate space bounded by their parent. */
final class PieceSpace {
    record Box(int x0,int y0,int z0,int x1,int y1,int z1) {
        boolean overlaps(Box b) {
            return x1>=b.x0 && b.x1>=x0 && z1>=b.z0 && b.z1>=z0 && y1>=b.y0 && b.y1>=y0;
        }
    }

    private final Box limits;
    private final ArrayList<Box> used=new ArrayList<>();

    PieceSpace(Box limits) {
        this.limits=limits;
    }

    void exclude(Box root) {
        used.add(root);
    }

    boolean reserve(Box b) {
        if (b.x0<limits.x0 || b.y0<limits.y0 || b.z0<limits.z0
                || b.x1>limits.x1 || b.y1>limits.y1 || b.z1>limits.z1) return false;
        for (int i=used.size()-1;i>=0;i--) if (used.get(i).overlaps(b)) return false;
        used.add(b);
        return true;
    }
}
