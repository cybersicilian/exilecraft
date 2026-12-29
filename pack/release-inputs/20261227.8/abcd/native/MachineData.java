package trial;
import net.minecraft.nbt.*;

/** Original Voltaic input records. Unknown properties stay in the source compound.
 * No conversion of inventory upgrades, fractional counters or unknown configuration. */
record MachineData(CompoundTag source,int energy,int work,CompoundTag input,CompoundTag output,
                   CompoundTag fluid,CompoundTag foam) {
    static final String S="propertyfluidtankstackinput",C="propertyfluidtankcapacityinput";
    static void require(boolean ok){if(!ok)throw new IllegalArgumentException("requires original machine");}
    static int whole(CompoundTag n,String key,int limit){
        double d=n.getDouble(key);
        require(n.contains(key,Tag.TAG_ANY_NUMERIC)&&d>=0&&d<=limit&&d==Math.rint(d));
        return (int)d;
    }
    static CompoundTag stack(CompoundTag n,String key,int limit,boolean fluid){
        require(!n.contains(key)||n.contains(key,Tag.TAG_COMPOUND));
        var s=n.getCompound(key).copy();
        if(!s.isEmpty()){
            require(!s.getString("id").isBlank());
            if(fluid||s.contains("count"))require(whole(s,fluid?"amount":"count",limit)>0);
        }
        return s;
    }
    static int capacity(String station){
        return switch(station){
            case "chemicalextractor" -> 7500;
            case "radioactiveprocessor" -> 4800;
            case "falloutscrubber" -> 2000;
            default -> throw new IllegalArgumentException("unknown station");
        };
    }
    static MachineData read(String key,CompoundTag raw){
        var n=raw.copy();boolean washer=key.equals("falloutscrubber");
        require(washer||key.equals("chemicalextractor")||key.equals("radioactiveprocessor"));
        int energy=whole(n,"joules",capacity(key));
        var inv=n.getCompound("machineinventory");int work=0;
        if(!washer){
            require(whole(inv,"size",6)==6);
            for(int i=2;i<6;i++)require(stack(inv,""+i,64,false).isEmpty());
            var ticks=n.getCompound("operatingTicks");
            require(whole(ticks,"size",1)==1);
            work=whole(ticks,"0",key.equals("chemicalextractor")?399:299);
        }else require(inv.isEmpty());
        int cap=washer?100:5000;
        for(int i=0;i<(washer?2:1);i++)require(!n.contains(C+i)||whole(n,C+i,cap)==cap);
        var fluid=stack(n,S+0,cap,true);var foam=stack(n,S+1,100,true);
        require(washer||foam.isEmpty());
        if(washer){
            require(fluid.isEmpty()||fluid.getString("id").equals("minecraft:water"));
            require(foam.isEmpty()||foam.getString("id").equals("nuclearscience:decontaminationfoam"));
        }
        var input=stack(inv,"0",64,false);
        require(work==0||!input.isEmpty());
        return new MachineData(n,energy,work,input,stack(inv,"1",64,false),fluid,foam);
    }
    CompoundTag update(int fe,int progress,CompoundTag in,CompoundTag out,CompoundTag liquid,CompoundTag second,boolean active){
        var n=source.copy();
        n.putDouble("joules",fe);n.put(S+0,liquid.copy());
        if(n.contains("operatingTicks")){
            var inv=n.getCompound("machineinventory");
            inv.put("0",in.copy());inv.put("1",out.copy());
            n.getCompound("operatingTicks").putDouble("0",progress);
            if(n.contains("isprocactive",Tag.TAG_COMPOUND))n.getCompound("isprocactive").putBoolean("0",active);
        }else{n.put(S+1,second.copy());n.putBoolean("active",active);}
        return n;
    }
}
