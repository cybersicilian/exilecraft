package trial;
import java.io.*;
import net.minecraft.nbt.*;
import static trial.Recovery.Action.*;

public final class SaveReplay {
    static byte[] write(CompoundTag n)throws IOException{
        var bytes=new ByteArrayOutputStream();
        NbtIo.write(n,new DataOutputStream(bytes));return bytes.toByteArray();
    }
    static CompoundTag disk(CompoundTag n)throws IOException{
        return NbtIo.read(new DataInputStream(new ByteArrayInputStream(write(n))));
    }
    public static void main(String[] args)throws Exception{
        StateReplay.run();
        for(int size=1;size<=24;size++)for(boolean replant:new boolean[]{true,false}){
            var r=new Recovery(-7643,"dynamictrees:birch","minecraft:dirt","dynamictrees:birch_branch",size,600,replant,false,false);
            var copy=Recovery.decode(disk(r.encode()));assert copy.equals(r);
            assert r.decide(599,true,true,true,false,false,true)==WAIT;
            assert r.decide(600,true,true,true,false,false,true)==(size>8?THIN:SCORCH);
            assert r.decide(600,false,true,true,false,false,true)==WAIT;
            assert r.decide(600,true,false,true,false,false,true)==RETIRE;
            assert r.decide(600,true,true,false,false,false,true)==RETIRE;
            assert r.decide(600,true,true,false,false,true,true)==RETIRE;
            var burnt=Recovery.decode(disk(copy.burned(600).encode()));
            assert burnt.decide(600,true,true,false,true,false,true)==(replant?PLANT:RETIRE);
            assert burnt.decide(600,true,true,true,false,false,true)==RETIRE;
            assert r.decide(600,true,true,false,true,false,true)==RETIRE;
            var broken=burnt.encode();broken.remove("pos");
            try{Recovery.decode(disk(broken));throw new AssertionError();}catch(IllegalArgumentException expected){}

            var gap=Recovery.decode(disk(burnt.reschedule(3100,Math.min(8,size),true).encode()));
            assert gap.decide(3100,true,true,false,false,true,true)==(replant?PLANT:RETIRE);
            assert gap.decide(3100,true,true,false,false,true,false)==(replant?WAIT:RETIRE);
        }
        System.out.println("PASS 48 root records through NbtIo, thick shell, protected, occupied and collapsed branches");
    }
}
