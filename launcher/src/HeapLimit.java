package exile;

import java.util.List;
import java.util.regex.Pattern;

/** Heap size is independent of the renderer. Zero means use the selected profile's default. */
record HeapLimit(MemoryMode mode, int gib, Optimization.Flags tuning, int trialMiB, boolean trackNative) {
    private static final String NMT=" -Dexilecraft.benchmarkNmt=summary -XX:NativeMemoryTracking=summary";
    HeapLimit(MemoryMode mode,int gib,Optimization.Flags tuning,int trialMiB) {
        this(mode,gib,tuning,trialMiB,false);
    }
    HeapLimit diagnostics(String request) {
        if(request==null || request.equals("off")) return this;
        if(!request.equals("summary")) throw new IllegalArgumentException("Native memory tracking expects summary or off");
        return new HeapLimit(mode,gib,tuning,trialMiB,true);
    }
    HeapLimit(MemoryMode mode,int gib,Optimization.Flags tuning) { this(mode,gib,tuning,0); }
    private static final String TRIAL=" -Dexilecraft.trialHeapMiB=";
    HeapLimit(MemoryMode mode,int gib) { this(mode,gib,Optimization.Flags.EMPTY); }
    static final int MIN=4, MAX=32;
    private static final String MARKER=" -Dexilecraft.heapGiB=";
    // Only an explicit benchmark invocation on a capable build may request a smaller heap.
    // A marked trial remains recognizable after the launcher JVM option has been removed.
    HeapLimit benchmark(String value) {
        if(value==null || gib!=0) return this;
        if(!value.matches("3[0-9]{3}")) throw new IllegalArgumentException("Invalid trial heap in MiB");
        return new HeapLimit(mode,0,tuning,Integer.parseInt(value),trackNative);
    }
    HeapLimit {
        if(trialMiB!=0 && (gib!=0 || (trialMiB!=3840 && trialMiB!=3584)))
            throw new IllegalArgumentException("Trial heap must be 3840 or 3584 MiB");
        if (gib!=0 && (gib<MIN || gib>MAX)) throw new IllegalArgumentException("Invalid heap size");
    }
    static int ceiling(long physicalMiB) {
        return physicalMiB<=0 ? 8 : (int)Math.clamp(physicalMiB/1024 - 2,MIN,MAX);
    }
    int size() { return gib==0 ? mode.maxMiB()/1024 : gib; }
    int maxMiB() { return trialMiB==0 ? size()*1024 : trialMiB; }
    String jvm() { return mode.jvm(tuning) + (trialMiB!=0 ? TRIAL+trialMiB : gib==0 ? "" : MARKER+gib) + tuning.args() + (trackNative ? NMT : ""); }
    String official() { return "-Xmx"+(trialMiB==0 ? size()+"G" : trialMiB+"M")+" "+jvm(); }
    String prismSettings() {
        return "OverrideMemory=true\nMinMemAlloc=" + mode.minMiB() + "\nMaxMemAlloc=" + maxMiB()
                + "\nOverrideJavaArgs=true\nJvmArgs=" + jvm() + "\n";
    }
    // Match the entire managed value, including the size marker. Preserve edits even to -Xmx alone.
    private static List<HeapLimit> candidates(String value) {
        int n=0;
        int index=value.indexOf(MARKER);
        if(index>=0) {
            String raw=value.substring(index+MARKER.length()).split("\\s",2)[0];
            if(!raw.matches("[0-9]{1,2}")) return List.of();
            n=Integer.parseInt(raw);
            if(n<MIN || n>MAX) return List.of();
        }
        var tuning=Optimization.Flags.parse(value);
        int trial=value.contains(TRIAL+"3840") ? 3840 : value.contains(TRIAL+"3584") ? 3584 : 0;
        if(n!=0 && trial!=0) return List.of();
        boolean tracked=value.contains(NMT);
        return List.of(new HeapLimit(MemoryMode.COMPACT,n,tuning,trial,tracked),
                new HeapLimit(MemoryMode.STANDARD,n,tuning,trial,tracked));
    }
    static boolean generated(String args) {
        return args!=null && candidates(args).stream().anyMatch(candidate->candidate.official().equals(args));
    }
    boolean matchesPrism(String before) {
        var lines=before.lines().toList();
        for(String line:prismSettings().lines().toList()) {
            String key=line.substring(0,line.indexOf('=')+1);
            if(!lines.contains(line) || lines.stream().filter(s->s.startsWith(key)).count()!=1) return false;
        }
        return true;
    }
    static HeapLimit managedPrism(String before) {
        return candidates(before).stream().filter(p->p.matchesPrism(before)).findFirst().orElse(null);
    }
    String updatePrism(String before) {
        var from=managedPrism(before);
        if(from==null || from.equals(this)) return before;
        var keys=from.prismSettings().lines().toList();
        var replacement=prismSettings().lines().toList();
        for(int i=0;i<keys.size();i++)
            before=before.replaceFirst("(?m)^"+Pattern.quote(keys.get(i))+"$",replacement.get(i));
        return before;
    }
}
