package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.*;
import java.nio.file.*;

/** Replay placement candidates alone. The game still owns all final checks. */
class StartProbe {
    record Rule(int id,int spacing,int separation,int salt,boolean triangular) implements StartIndex.Rule {
        public long candidate(int x,int z) {
            int a=Math.floorDiv(x,spacing), b=Math.floorDiv(z,spacing);
            var random=new Random(27L+341873128712L*a+132897987541L*b+salt);
            return StartIndex.key(a*spacing+offset(random), b*spacing+offset(random));
        }
        int offset(Random random) {
            int n=spacing-separation;
            return triangular ? (random.nextInt(n)+random.nextInt(n))/2 : random.nextInt(n);
        }
    }

    static List<Rule> all=new ArrayList<>();
    static StartIndex<Rule> make() {
        return new StartIndex<>(all, r->r.spacing()==0 ? null : r);
    }

    static long scan(StartIndex<Rule> index,boolean check) {
        long digest=0;
        for(int z=-64;z<64;z++) for(int x=-64;x<64;x++) {
            List<Rule> row = check ? index.at(x,z) : null;
            int i=0;
            for(Rule r : index==null || check ? all : index.at(x,z)) {
                if (r.spacing()>1 && r.candidate(x,z)!=StartIndex.key(x,z)) continue;
                if(check && row.get(i++)!=r) throw new AssertionError("candidate order");
                digest=31*digest+r.id();
            }
            if(check && row.size()!=i) throw new AssertionError("candidate count");
        }
        return digest;
    }

    public static void main(String[] args) throws Exception {
        for(String line:Files.readAllLines(Path.of(args[0]))) {
            String[] a=line.split(" ");
            all.add(new Rule(all.size(),Integer.parseInt(a[0]),Integer.parseInt(a[1]),(int)Long.parseLong(a[2]),Boolean.parseBoolean(a[3])));
        }
        var index=make();
        long expected=scan(index,true);
        // Same cache slot but outside the scan area. Recheck the evicted tile.
        index.at(2048,0);
        if(scan(index,true)!=expected)throw new AssertionError();
        long[] before=new long[5], after=new long[5];
        for(int t=-2;t<5;t++) for(int half=0;half<2;half++){
            boolean fast=(t+half)%2==0;
            long start=System.nanoTime();
            long actual=scan(fast ? make() : null,false);
            long elapsed=System.nanoTime()-start;
            if(actual!=expected)throw new AssertionError();
            if(t>=0) (fast?after:before)[t]=elapsed;
        }
        Arrays.sort(before);
        Arrays.sort(after);
        System.out.printf(Locale.ROOT,"%d rules, 16384 chunks, ordered matches. Median of 5, full %.2f ms, indexed %.2f ms%n",
                all.size(),before[2]/1e6,after[2]/1e6);
    }
}
