package com.cybersicilian.exile_command.client;

import java.util.function.BiPredicate;
import net.minecraft.world.phys.Vec3;

/** A head that the post knows about might still be hidden behind a roof from this angle.
 * Never traverse an unloaded chunk to infer that the space it contains is empty. */
final class CameraSight {
    private CameraSight() {}
    @FunctionalInterface interface Loaded { boolean at(int cx,int cz); }

    static boolean visible(Vec3 from, Vec3 to, Loaded loaded, BiPredicate<Vec3,Vec3> clear) {
        if (!Double.isFinite(from.distanceToSqr(to))) return false;
        int x=chunk(from.x),z=chunk(from.z),endX=chunk(to.x),endZ=chunk(to.z);
        int stepX=Integer.compare(endX,x),stepZ=Integer.compare(endZ,z);
        double dx=to.x-from.x,dz=to.z-from.z;
        double nextX=edge(from.x,x,stepX,dx),nextZ=edge(from.z,z,stepZ,dz);
        while (loaded.at(x,z)) {
            if (x==endX && z==endZ) return clear.test(from,to);
            if (z==endZ || x!=endX && nextX<nextZ) {
                x+=stepX;
                nextX+=16/Math.abs(dx);
            } else {
                z+=stepZ;
                nextZ+=16/Math.abs(dz);
            }
        }
        return false;
    }

    private static int chunk(double c) { return (int)Math.floor(c/16); }
    private static double edge(double c,int chunk,int sign,double delta) {
        return sign==0 ? Double.POSITIVE_INFINITY : ((chunk+(sign>0?1:0))*16.0-c)/delta;
    }
}
