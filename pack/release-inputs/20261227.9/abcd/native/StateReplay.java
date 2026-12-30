package trial;
import decor.LeverData;
import net.minecraft.nbt.*;
import java.util.*;
import static trial.SaveReplay.disk;

final class StateReplay {
    static CompoundTag stack(String id,int amount,boolean fluid){
        var n=new CompoundTag();n.putString("id",id);n.putInt(fluid?"amount":"count",amount);
        var extra=new CompoundTag();extra.putString("minecraft:custom_name","\"Fixture ☀\"");n.put("components",extra);
        return n;
    }
    static void run()throws Exception{
        int total=0;
        for(boolean breaker:List.of(false,true))for(int state=0;state<=(breaker?2:15);state++)for(int delay=0;delay<=15;delay++){
            var n=new CompoundTag();n.putInt("State",state);n.putInt("ChangeTimer",delay);
            var a=LeverData.read(breaker,disk(n));
            assert a.power()==(breaker?new int[]{0,8,15}[state]:state);
            var out=new CompoundTag();a.write(out);assert disk(out).equals(n);
            for(int i=0;i<delay;i++)a=a.tick();
            assert a.delay()==0;
            if(state>0)assert a.adjust(true).tick().adjust(false).delay()==15;
            total++;
        }
        System.out.println("PASS "+total+" typed switch levels, delayed updates, rapid reversals");
        total=0;
        for(var w:Catalog.GUNS.values()){
            var parts=new ArrayList<>(w.seats().keySet());
            for(int mask=0;mask<1<<parts.size();mask++){
                var a=new CompoundTag();var order=new ListTag();var keys=new ArrayList<String>();
                boolean conflict=false;
                for(int i=0;i<parts.size();i++)if((mask&(1<<i))!=0){
                    String part=parts.get(i),slot=w.seats().get(part);
                    if(a.contains(slot)){conflict=true;break;}
                    keys.add(part);order.add(StringTag.valueOf(slot));a.put(slot,stack(part,1,false));
                }
                if(conflict)continue;
                var fit=Loadout.of(w,keys,true);
                for(var ammo:w.rounds())if(fit.payload(ammo.name())!=null)for(int count:new int[]{0,1,fit.capacity()}){
                    var tanks=new CompoundTag();tanks.putInt("cgs:water",2000);tanks.putInt("cgs:air",12);
                    tanks.putInt("cgs:burnable",700);tanks.putString("extra","unchanged");
                    var n=new CompoundTag();
                    n.put("ntgl:attachments",a);n.put("ntgl:fuel",tanks);n.putInt("ntgl:ammo_count",count);
                    n.putString("ntgl:ammo",ammo.name());n.putString("ntgl:fire_mode","ntgl:auto");n.putInt("ntgl:cock",3);
                    var custom=new CompoundTag();custom.put(Magazine.ORDER,order);n.put("minecraft:custom_data",custom);
                    var saved=disk(n);
                    var s=Magazine.read(w,new CompoundTag(),saved.getCompound("minecraft:custom_data").getList(Magazine.ORDER,Tag.TAG_STRING),
                        saved.getCompound("ntgl:attachments"),saved.getCompound("ntgl:fuel"),saved.getString("ntgl:ammo"),
                        saved.getInt("ntgl:ammo_count"),false,saved.getString("ntgl:fire_mode"));
                    assert !s.getBoolean("blocked")&&s.getInt("count")==count&&s.getString("ammo").equals(ammo.name());
                    var out=Magazine.write(w,s,tanks);
                    assert out.parts().equals(a)&&out.order().equals(order)&&out.tanks().equals(tanks);
                    s.putInt("air",7);
                    assert Magazine.write(w,s,tanks).tanks().getInt("cgs:air")==7&&disk(saved).equals(n);
                    assert Magazine.read(w,s,order,a,tanks,ammo.name(),fit.capacity()+1,false,"").getBoolean("blocked");
                    var wrong=a.copy();wrong.put("bad:unknown",stack("cgs:stock",1,false));
                    assert Magazine.read(w,s,order,wrong,tanks,ammo.name(),count,false,"").getBoolean("blocked");
                    total++;
                }
            }
        }
        System.out.println("PASS "+total+" typed weapon component cases, full stacks, fitting order, tanks, rejection");
        total=0;
        for(String key:List.of("falloutscrubber","chemicalextractor","radioactiveprocessor")){
            boolean wash=key.startsWith("fallout");
            for(int progress:new int[]{0,1,177,299}){
                if(wash&&progress!=0)continue;
                var n=new CompoundTag();n.putDouble("joules",2000);n.putString("extra","keep");
                n.put(MachineData.S+0,stack("minecraft:water",wash?95:4800,true));
                n.putInt(MachineData.C+0,wash?100:5000);
                if(wash){
                    n.put(MachineData.S+1,stack("nuclearscience:decontaminationfoam",56,true));
                    n.putBoolean("active",true);
                }else{
                    var inv=new CompoundTag();inv.putInt("size",6);
                    inv.put("0",stack("nuclearscience:"+(key.startsWith("chemical")?"cellempty":"irradiatedblocksoil"),3,false));
                    inv.put("1",new CompoundTag());n.put("machineinventory",inv);
                    var ticks=new CompoundTag();ticks.putInt("size",1);ticks.putDouble("0",progress);n.put("operatingTicks",ticks);
                }
                var m=MachineData.read(key,disk(n));
                assert m.energy()==2000&&m.work()==progress;
                assert disk(m.update(m.energy(),m.work(),m.input(),m.output(),m.fluid(),m.foam(),true)).equals(n);
                var after=MachineData.read(key,disk(m.update(1900,0,m.input(),m.output(),m.fluid(),m.foam(),false)));
                assert after.work()==0&&after.energy()==1900&&after.source().getString("extra").equals("keep");
                for(int fail=0;fail<3;fail++){
                    var bad=n.copy();
                    if(fail==0)bad.putDouble("joules",.1);
                    if(fail==1)bad.getCompound(MachineData.S+0).putInt("amount",9000);
                    if(fail==2){
                        if(wash)bad.getCompound(MachineData.S+1).putString("id","minecraft:lava");
                        else bad.getCompound("machineinventory").put("4",stack("electrodynamics:upgrade",1,false));
                    }
                    try{MachineData.read(key,bad);throw new AssertionError();}catch(IllegalArgumentException expected){}
                }
                total++;
            }
        }
        System.out.println("PASS "+total+" typed machine records, dual fluids, mid-batch resume, 27 rejected mutations");
    }
}
