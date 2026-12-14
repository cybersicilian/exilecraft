package com.cybersicilian.exile_core.progress.client;
import java.util.concurrent.atomic.AtomicInteger;

class HorizonProbe {
    public static void main(String[] args){
        var surface=new HorizonCover();
        var reads=new AtomicInteger();
        for(int i=0;i<8;i++) {
            int edge=surface.distance(0,0,0,112,2048,i*1500L,(x,z)->{
                reads.incrementAndGet();
                return iPresent(x,z);
            });
            if(edge!=112 || reads.getAndSet(0)>8) throw new AssertionError();
        }
        int filled=surface.distance(0,0,0,112,2048,14000,(x,z)->true);
        if(filled!=2048) throw new AssertionError();
        int unknown=surface.distance(-5000,1600,45,112,2048,15500,(x,z)->null);
        if(unknown!=2048) throw new AssertionError();
    }

    private static boolean iPresent(int x, int z) {
        return x!=0 || z!=144;
    }
}
