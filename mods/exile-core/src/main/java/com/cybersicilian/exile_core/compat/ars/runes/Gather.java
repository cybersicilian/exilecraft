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
    private record Ticket(UUID id,long expires){}
    private final Map<UUID,Ticket> pending=new LinkedHashMap<>();
    void clear(){pending.clear();}
    int size(){return pending.size();}
    void save(CompoundTag tag){
        if(pending.isEmpty())return;
        var list=new ListTag();
        for(Ticket ticket:pending.values()){
            var entry=new CompoundTag();
            entry.putUUID("Drop",ticket.id);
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
                pending.put(id,new Ticket(id,entry.getLong("Until")));
            }
        }
    }
    private static Set<UUID> nearby(ServerLevel level,BlockPos crop){
        Set<UUID> ids=new LinkedHashSet<>();
        for(var e:level.getEntitiesOfClass(ItemEntity.class,new AABB(crop).inflate(1))){
            if(ids.size()>=LIMIT)break;
            if(e.isAlive()&&e.getOwner()==null)ids.add(e.getUUID());
        }
        return ids;
    }
    static boolean cast(ServerLevel level,RuneEntity rune,long now,UUID target,BlockPos crop,Set<UUID> drops){
        if(crop==null||target!=null||!level.hasChunkAt(crop)||!(level.getBlockState(crop).getBlock() instanceof CropBlock))
            return rune.receive(level,now,target,crop);
        var before=nearby(level,crop);
        if(!rune.receive(level,now,target,crop))return false;
        var after=nearby(level,crop);
        after.removeAll(before);
        for(var id:after)if(drops.size()<LIMIT)drops.add(id);
        return true;
    }
    void accept(RuneEntity rune,Set<UUID> ids,long now){
        for(var id:ids)if(pending.size()<LIMIT)pending.putIfAbsent(id,new Ticket(id,now+600));
        rune.setChanged();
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
        boolean moved=false;
        for(var iter=pending.values().iterator();iter.hasNext();){
            var ticket=iter.next();
            if(!(level.getEntity(ticket.id) instanceof ItemEntity item)||!item.isAlive()
                ||item.hasPickUpDelay()||item.getOwner()!=null||item.distanceToSqr(pos.getCenter())>36)continue;
            var stack=item.getItem();
            var remainder=ItemHandlerHelper.insertItemStacked(storage,stack.copy(),false);
            if(remainder.getCount()>=stack.getCount())continue;
            if(remainder.isEmpty()){item.discard();iter.remove();}
            else item.setItem(remainder);
            moved=true;
            rune.setChanged();
        }
        if(moved)level.sendParticles(ParticleTypes.HAPPY_VILLAGER,dest.getX()+.5,dest.getY()+1,dest.getZ()+.5,10,.24,.1,.24,0);
        return moved;
    }
}
