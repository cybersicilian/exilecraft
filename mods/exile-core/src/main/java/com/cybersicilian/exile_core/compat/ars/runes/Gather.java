package com.cybersicilian.exile_core.compat.ars.runes;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Follow only the item entities born during this circuit's synchronous crop cast.
 * Storage holds the sole inserted copy. The queue holds UUIDs, never stacks. */
final class Gather {
    private static final int LIMIT=64;
    private record Ticket(UUID id,long due,long expires){}
    private final Map<UUID,Ticket> pending=new LinkedHashMap<>();
    void clear(){pending.clear();}
    int size(){return pending.size();}
    boolean due(long now){
        if(pending.isEmpty())return false;
        for(var t:pending.values())if(t.due<=now && (t.due==now || now%20==0))return true;
        return false;
    }
    void save(CompoundTag tag){
        if(pending.isEmpty())return;
        var list=new ListTag();
        for(Ticket ticket:pending.values()){
            var entry=new CompoundTag();
            entry.putUUID("Drop",ticket.id);
            entry.putLong("Due",ticket.due);
            entry.putLong("Until",ticket.expires);
            list.add(entry);
        }
        tag.put("Gather",list);
    }
    void load(CompoundTag tag){
        clear();
        var list=tag.getList("Gather",Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(LIMIT,list.size());i++){
            var entry=list.getCompound(i);
            if(entry.hasUUID("Drop")){
                UUID id=entry.getUUID("Drop");
                long until=entry.getLong("Until");
                long due=Math.max(0,entry.getLong("Due")); // existing tickets are already due
                if(due<until)pending.putIfAbsent(id,new Ticket(id,due,until));
            }
        }
    }
    record Capture(BlockPos crop,Set<UUID> before){
        private static Set<UUID> nearby(ServerLevel level,BlockPos crop){
            Set<UUID> ids=new LinkedHashSet<>();
            for(var e:level.getEntitiesOfClass(ItemEntity.class,new AABB(crop).inflate(1)))
                if(e.isAlive() && e.getOwner()==null)ids.add(e.getUUID());
            return ids;
        }
        void add(ServerLevel level,Set<UUID> drops){
            if(crop==null)return;
            for(var id:nearby(level,crop))if(!before.contains(id) && drops.size()<LIMIT)drops.add(id);
        }
    }
    static Capture watch(ServerLevel level,BlockPos crop){
        if(crop==null || !level.hasChunkAt(crop) || !(level.getBlockState(crop).getBlock() instanceof CropBlock))
            return new Capture(null,Set.of());
        return new Capture(crop,Capture.nearby(level,crop));
    }
    boolean ready(ServerLevel level,RuneEntity rune){
        if(!pending.isEmpty())return false;
        var dest=rune.getBlockPos().relative(rune.face).above();
        if(!level.hasChunkAt(dest) || !(level.getBlockState(dest).getBlock() instanceof ChestBlock))return false;
        var storage=level.getCapability(Capabilities.ItemHandler.BLOCK,dest,rune.face.getOpposite());
        if(storage==null)return false;
        // Reserve separate room for the crop and any poisonous potatoes.
        int empty=0;
        for(int i=0;i<storage.getSlots();i++)
            if(storage.getStackInSlot(i).isEmpty() && storage.getSlotLimit(i)>=64 && ++empty==2)return true;
        return false;
    }
    /** The crop has already left the ground. Persist the identity while the final signal
     * travels. A save cannot create new items or silently forget that paid harvest. */
    void accept(RuneEntity rune,Set<UUID> ids,long due){
        if(reserve(ids,due))rune.setChanged();
    }
    boolean reserve(Set<UUID> ids,long due){
        int before=pending.size();
        for(var id:ids)if(pending.size()<LIMIT)pending.putIfAbsent(id,new Ticket(id,due,due+600));
        return pending.size()!=before;
    }
    boolean deliver(ServerLevel level,RuneEntity rune,long now){
        if(pending.isEmpty())return false;
        var pos=rune.getBlockPos();
        var dest=pos.relative(rune.face).above();
        int initial=pending.size();
        pending.values().removeIf(t->now>=t.expires);
        if(initial!=pending.size())rune.setChanged();
        if(!level.hasChunkAt(dest)||!(level.getBlockState(dest).getBlock() instanceof ChestBlock))return false;
        var storage=level.getCapability(Capabilities.ItemHandler.BLOCK,dest,rune.face.getOpposite());
        if(storage==null)return false;
        double reach=rune.floor().range(6);
        boolean moved=false;
        for(var iter=pending.values().iterator();iter.hasNext();){
            var ticket=iter.next();
            if(ticket.due>now || !(level.getEntity(ticket.id) instanceof ItemEntity item)||!item.isAlive()
                ||item.hasPickUpDelay()||item.getOwner()!=null||item.distanceToSqr(pos.getCenter())>reach*reach)continue;
            var stack=item.getItem();
            var remainder=ItemHandlerHelper.insertItemStacked(storage,stack.copy(),false);
            if(remainder.getCount()>=stack.getCount())continue;
            rune.meters.gathered(stack,stack.getCount()-remainder.getCount());
            if(remainder.isEmpty()){item.discard();iter.remove();}
            else item.setItem(remainder);
            moved=true;
            rune.setChanged();
        }
        if(moved)rune.works.witness(com.cybersicilian.exile.rules.spellcraft.SpellStudy.Work.GATHER);
        if(moved)level.sendParticles(ParticleTypes.HAPPY_VILLAGER,dest.getX()+.5,dest.getY()+1,dest.getZ()+.5,10,.24,.1,.24,0);
        return moved;
    }
}
