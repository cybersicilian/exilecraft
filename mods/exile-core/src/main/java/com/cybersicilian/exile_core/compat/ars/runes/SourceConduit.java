package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneLogic;
import com.cybersicilian.exile.rules.units.ResonanceUnit;
import com.cybersicilian.exile_core.compat.resonance.ResonanceStore;
import com.cybersicilian.exile_core.wiring.Wiring;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * A Rune always accepts Liquid Resonance. A fitted binder extends that inlet over the
 * face-connected circle. The inlet has no tank of its own and never exposes private
 * reserves for extraction. External transports see the usual NeoForge fluid capability.
 */
final class SourceConduit implements ResonanceStore {
    static final int LIMIT=32;
    private final RuneEntity port;
    private long window=Long.MIN_VALUE;
    private int moved;
    private int remaining(){
        if(port.getLevel()==null)return 0;
        long period=Math.floorDiv(port.getLevel().getGameTime(),20);
        return Math.max(0,port.floor().intake()-(period==window?moved:0));
    }
    void save(net.minecraft.nbt.CompoundTag tag){
        tag.putLong("FeedWindow",window);
        tag.putInt("Delivered",moved);
    }
    void load(net.minecraft.nbt.CompoundTag tag){
        window=tag.getLong("FeedWindow");
        moved=Math.clamp(tag.getInt("Delivered"),0,36);
    }
    SourceConduit(RuneEntity port){this.port=port;}

    static ItemStack binder(){return new ItemStack(Wiring.BINDER.get());}
    static boolean fits(ItemStack stack){
        return stack.is(Wiring.BINDER.get()) && stack.getComponentsPatch().isEmpty();
    }
    boolean fitted(){return port.getBlockState().getValue(RuneBlock.CONDUIT);}

    /** Nearest first. Stop at the first unloaded face, uninscribed block or foreign owner on each path. */
    private Collection<RuneEntity> targets(){
        if(!(port.getLevel() instanceof ServerLevel level) || !port.connected())return List.of();
        if(!fitted())return List.of(port);
        var seen=new LinkedHashSet<RuneEntity>();
        var queue=new ArrayDeque<RuneEntity>();
        seen.add(port);
        queue.add(port);
        while(!queue.isEmpty()){
            var at=queue.remove().getBlockPos();
            for(Direction d:Direction.values()){
                var pos=at.relative(d);
                if(!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof RuneEntity next)
                    || seen.contains(next) || !port.owner.equals(next.owner) || !next.connected())continue;
                seen.add(next);
                if(seen.size()==LIMIT)return seen;
                queue.addLast(next);
            }
        }
        return seen;
    }
    @Override public ResonanceUnit unit(){return ResonanceUnit.LIQUID;}
    @Override public long stored(){return 0;}
    @Override public long capacity(){return RuneLogic.CAPACITY;}
    @Override public long maxOut(){return 0;}
    @Override public long maxIn(){
        int sum=0;
        for(var rune:targets())sum+=rune.demand();
        return Math.min(sum,remaining());
    }
    // Simulations call maxIn only. Execute rechecks the live route on the server thread.
    @Override public void add(long amount){
        if(amount<=0 || amount>capacity())return;
        var route=targets();
        if(remaining()<amount || route.stream().mapToInt(RuneEntity::demand).sum()<amount)return;
        long period=Math.floorDiv(port.getLevel().getGameTime(),20);
        if(period!=window){window=period;moved=0;}
        moved+=Math.toIntExact(amount);
        port.setChanged();
        for(var rune:route){
            int moved=Math.min((int)amount,rune.demand());
            if(moved==0)continue;
            rune.accept(moved);
            if(fitted() && port!=rune)rune.works.supply();
            amount-=moved;
            if(amount==0)break;
        }
    }
    void draw(ServerLevel level){
        for(Direction d:Direction.values()){
            var pos=port.getBlockPos().relative(d);
            if(!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof SourceJarTile jar)
                    || jar.getClass()!=SourceJarTile.class)continue;
            int room=(int)maxIn();
            if(room==0)return;
            var store=jar.getSourceStorage();
            if(store==null || !store.canExtract())continue;
            int received=store.extractSource(Math.min(room,store.getMaxExtract()),false);
            if(received>0){
                add(received);
                jar.setChanged();
            }
        }
    }
}
