package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.SpellStudy.Work;
import com.cybersicilian.exile_core.spellcraft.SpellPractice;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;

/** Local proofs, inspected by the installer. These flags are not portable, are not a source
 * of XP themselves, and do not grow with the number of machines, drops or harvests. */
final class RuneWorks {
    private final RuneEntity node;
    private final EnumSet<Work> proven=EnumSet.noneOf(Work.class);
    private boolean supplied;
    boolean harvested;
    RuneWorks(RuneEntity n){node=n;}
    void clear(){proven.clear();supplied=harvested=false;}
    void supply(){
        if(!supplied){supplied=true;node.setChanged();}
    }
    void witness(Work work){
        if(proven.contains(work) || !SpellPractice.player(node.operator()))return;
        proven.add(work);
        node.setChanged();
    }
    void inspect(ServerPlayer reader){
        SpellPractice.inspect(reader,node.owner,proven);
    }
    /** The path is only inspected after a physical effect. A lit loop, clock or dangling
     * connection alone cannot commission a branch or an automation milestone. */
    void worked(ServerLevel level,Set<BlockPos> visited){
        if(supplied)witness(Work.CONDUIT);
        for(var at:visited){
            if(!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof RuneEntity source)
                    || node.owner==null || !node.owner.equals(source.owner) || !source.clearSite())continue;
            switch(source.circuit.mark()){
                case FORK,CALL->{
                    if(source.circuit.closed(level))witness(Work.CLOSED_CIRCLE);
                }
                case RELAY->witness(Work.RELAY);
                case JOIN->witness(Work.JOIN);
                case BRANCH,MATCH,SEEK,REPEAT->witness(Work.CONDITION);
                default->{}
            }
        }
    }
    void save(CompoundTag tag){
        if(supplied)tag.putBoolean("WiredSupply",true);
        var list=new ListTag();
        for(var work:proven)list.add(StringTag.valueOf(work.name()));
        if(!list.isEmpty())tag.put("Commissioned",list);
    }
    void load(CompoundTag tag){
        clear();
        supplied=tag.getBoolean("WiredSupply");
        for(Tag entry:tag.getList("Commissioned",Tag.TAG_STRING))
            try{proven.add(Work.valueOf(entry.getAsString()));}catch(IllegalArgumentException ignored){}
    }
}
