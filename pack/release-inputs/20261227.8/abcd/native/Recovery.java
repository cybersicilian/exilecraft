package trial;
import net.minecraft.nbt.CompoundTag;

/** Only a fire-marked root or the gap it left is eligible. No reroll after reload. */
record Recovery(long pos,String species,String soil,String branch,int radius,long due,boolean germinate,boolean gap,boolean scorched) {
    enum Action { WAIT, RETIRE, PLANT, THIN, SCORCH }
    Recovery {
        if(gap&&!scorched||radius<1||radius>64||branch.isBlank()||species.isBlank()||soil.isBlank()||due<0)
            throw new IllegalArgumentException("invalid root record");
    }
    Action decide(long now,boolean allowed,boolean sameSoil,boolean original,boolean charred,boolean empty,boolean room){
        if(!allowed || now<due)return Action.WAIT;
        if(!sameSoil)return Action.RETIRE;
        if(original&&scorched)return Action.RETIRE;
        if(original)return radius>8?Action.THIN:Action.SCORCH;
        if(!scorched)return Action.RETIRE;
        if(!germinate || !(charred || gap && empty))return Action.RETIRE;
        return room?Action.PLANT:Action.WAIT;
    }
    Recovery reschedule(long at,int r,boolean cleared){return new Recovery(pos,species,soil,branch,r,at,germinate,cleared,scorched||cleared);}
    Recovery burned(long at){return new Recovery(pos,species,soil,branch,radius,at,germinate,false,true);}
    CompoundTag encode(){
        var n=new CompoundTag();n.putLong("pos",pos);n.putString("species",species);n.putString("soil",soil);
        n.putString("branch",branch);n.putInt("radius",radius);n.putLong("due",due);
        n.putBoolean("germinate",germinate);n.putBoolean("gap",gap);n.putBoolean("scorched",scorched);return n;
    }
    static Recovery decode(CompoundTag n){
        for(String key:new String[]{"pos","due"})if(!n.contains(key,4))throw new IllegalArgumentException("missing "+key);
        for(String key:new String[]{"germinate","gap","scorched"})if(!n.contains(key,1))throw new IllegalArgumentException("missing "+key);
        return new Recovery(n.getLong("pos"),n.getString("species"),n.getString("soil"),n.getString("branch"),
            n.getInt("radius"),n.getLong("due"),n.getBoolean("germinate"),n.getBoolean("gap"),n.getBoolean("scorched"));
    }
}
