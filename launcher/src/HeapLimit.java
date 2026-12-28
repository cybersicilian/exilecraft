package exile;

import java.util.List;
import java.util.regex.Pattern;

/** Heap size is independent of the renderer. Zero means use the selected profile's default. */
record HeapLimit(MemoryMode mode, int gib, Optimization.Flags tuning) {
    HeapLimit(MemoryMode mode,int gib) { this(mode,gib,Optimization.Flags.EMPTY); }
    static final int MIN=4, MAX=32;
    private static final String MARKER=" -Dexilecraft.heapGiB=";
    HeapLimit {
        if (gib!=0 && (gib<MIN || gib>MAX)) throw new IllegalArgumentException("Invalid heap size");
    }
    static int ceiling(long physicalMiB) {
        return physicalMiB<=0 ? 8 : (int)Math.clamp(physicalMiB/1024 - 2,MIN,MAX);
    }
    int size() { return gib==0 ? mode.maxMiB()/1024 : gib; }
    String jvm() { return mode.jvm() + (gib==0 ? "" : MARKER+gib) + tuning.args(); }
    String official() { return "-Xmx"+size()+"G "+jvm(); }
    String prismSettings() {
        return "OverrideMemory=true\nMinMemAlloc=" + mode.minMiB() + "\nMaxMemAlloc=" + size()*1024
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
        return List.of(new HeapLimit(MemoryMode.COMPACT,n,tuning),new HeapLimit(MemoryMode.STANDARD,n,tuning));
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
