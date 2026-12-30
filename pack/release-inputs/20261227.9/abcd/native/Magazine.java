package trial;

import net.minecraft.nbt.*;
import java.util.*;
import static trial.Mechanics.Weapon;

/** Translate at the component boundary. Keep serialized fittings whole, including custom names and damage. */
final class Magazine {
    static final String ORDER="exile_tinkers_seated";
    static final Map<String,String> FUEL=Map.of("air","cgs:air","water","cgs:water","heat","cgs:burnable");
    static CompoundTag read(Weapon w,CompoundTag trial,ListTag order,CompoundTag parts,CompoundTag tanks,
                            String ammo,int count,boolean free,String mode){
        var data=trial.copy();
        data.remove("blocked");
        ListTag list=new ListTag();
        var keys=new LinkedHashSet<String>();
        for(var t:order)if(parts.contains(t.getAsString()))keys.add(t.getAsString());
        keys.addAll(new TreeSet<>(parts.getAllKeys()));
        List<String> fit=new ArrayList<>();
        for(String slot:keys){
            var stack=parts.getCompound(slot);
            String name=stack.getString("id");
            if(!slot.equals(w.seats().get(name))||stack.contains("count")&&stack.getInt("count")!=1)return blocked();
            fit.add(name);list.add(stack.copy());
        }
        data.put("seated",list);
        for(var entry:FUEL.entrySet()){
            String key=entry.getValue();
            if(tanks.contains(key)&&!tanks.contains(key,Tag.TAG_INT))return blocked();
            int value=tanks.getInt(key);
            int limit=switch(entry.getKey()){case "water"->2000;case "air"->900;default->20000;};
            if(value<0||value>limit)return blocked();
            data.putInt(entry.getKey(),value);
        }
        var profile=Loadout.of(w,fit,data.getInt("air")>0);
        if(count<0||count>profile.capacity()||count>0&&profile.payload(ammo)==null)return blocked();
        data.putInt("count",count);data.putString("ammo",ammo);
        data.putString("mode",mode);data.putBoolean("free",free);
        return data;
    }
    static CompoundTag blocked(){
        var n=new CompoundTag();n.putBoolean("blocked",true);return n;
    }
    record Output(CompoundTag parts,ListTag order,CompoundTag tanks){}
    static Output write(Weapon w,CompoundTag state,CompoundTag before){
        if(state.getBoolean("blocked"))throw new IllegalArgumentException("unrecognized magazine");
        var parts=new CompoundTag();var order=new ListTag();var tanks=before.copy();
        for(var tag:state.getList("seated",Tag.TAG_COMPOUND)){
            var stack=(CompoundTag)tag;
            String key=w.seats().get(stack.getString("id"));
            if(key==null||parts.contains(key))throw new IllegalArgumentException("invalid fitting");
            order.add(StringTag.valueOf(key));parts.put(key,stack.copy());
        }
        FUEL.forEach((k,id)->{if(state.getInt(k)!=0||before.contains(id))tanks.putInt(id,state.getInt(k));});
        return new Output(parts,order,tanks);
    }
}
