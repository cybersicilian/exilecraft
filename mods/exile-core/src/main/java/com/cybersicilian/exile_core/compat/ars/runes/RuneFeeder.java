package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneFeeding;
import com.cybersicilian.exile.rules.spellcraft.RuneFeeding.Food;
import com.cybersicilian.exile_core.compat.botania.GardenFlowers;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;

/** Resolve one controller per physical flower. Register only loaded sites, with no chunk tickets.
 * A deactivation wakes the next serve after the flower has finished its own tick. */
final class RuneFeeder {
    private static final Map<ServerLevel,Map<BlockPos,WeakReference<RuneFeeder>>> LIVE=new WeakHashMap<>();
    private final RuneEntity node;
    private BlockPos bound;
    private RuneFeeding flow=new RuneFeeding();

    RuneFeeder(RuneEntity node){this.node=node;}
    static void init(){NeoForge.EVENT_BUS.addListener(RuneFeeder::observe);}
    private static RuneFeeder lookup(ServerLevel w,BlockPos pos){
        var table=LIVE.get(w);
        if(table==null)return null;
        var ref=table.get(pos);
        var worker=ref==null?null:ref.get();
        if(worker!=null && !worker.node.isRemoved() && pos.equals(worker.bound))return worker;
        table.remove(pos);
        return null;
    }
    private static void observe(VanillaGameEvent e){
        boolean start=e.getVanillaEvent().is(GameEvent.BLOCK_ACTIVATE);
        if(!start && !e.getVanillaEvent().is(GameEvent.BLOCK_DEACTIVATE))return;
        if(!(e.getLevel() instanceof ServerLevel world) || e.getCause()!=null)return;
        var pos=BlockPos.containing(e.getEventPosition());
        var found=lookup(world,pos);
        if(found==null || !world.hasChunkAt(pos) || !RuneTending.botania() || !GardenFlowers.mouth(world,pos))return;
        if(start){
            var id=found.flow.pending();
            if(id==null || !(world.getEntity(id) instanceof ItemEntity bite) || !bite.isAlive()
                    || !new AABB(pos).inflate(1).contains(bite.position()) || bite.getItem().getCount()!=1)return;
            Food actual=bite.getItem().is(Items.CARROT)?Food.CARROT:bite.getItem().is(Items.BAKED_POTATO)?Food.POTATO:null;
            if(actual==null || GardenFlowers.last(world,pos)!=actual || !found.flow.accept(id,actual,world.getGameTime(),GardenFlowers.digestion(world,pos)))return;
        }else{
            if(!found.flow.finish(world.getGameTime(),GardenFlowers.available(world,pos))){
                found.node.setChanged();
                return;
            }
            found.node.works.witness(com.cybersicilian.exile.rules.spellcraft.SpellStudy.Work.FEEDING);
        }
        found.node.setChanged();
    }
    void detach(){
        if(bound!=null && node.getLevel() instanceof ServerLevel w && lookup(w,bound)==this)LIVE.get(w).remove(bound);
        bound=null;
    }
    void clear(){detach();flow=new RuneFeeding();}
    private BlockPos target(ServerLevel w){
        var sites=node.sites.of(RuneSites.Type.FEED);
        if(sites.size()!=1 || !RuneTending.botania())return null;
        var at=sites.getFirst().pos();
        if(!w.hasChunkAt(at) || !sites.getFirst().same(w.getBlockState(at)) || !GardenFlowers.mouth(w,at))return null;
        return at;
    }
    boolean poll(ServerLevel w,long now){
        var at=target(w);
        if(!Objects.equals(at,bound))detach();
        if(at==null)return false;
        if(bound==null){
            if(lookup(w,at)!=null)return false;
            LIVE.computeIfAbsent(w,k->new HashMap<>()).put(at,new WeakReference<>(this));
            bound=at;
        }
        if(!node.live() || !flow.awake(now))return false;
        boolean inFlight=flow.pending()!=null && w.getEntity(flow.pending())!=null;
        var before=flow.save();
        boolean ready=flow.retry(now,inFlight,GardenFlowers.busy(w,at),GardenFlowers.last(w,at));
        if(before.gaps()!=flow.save().gaps() || before.next()!=flow.next())node.setChanged();
        return ready;
    }
    boolean canServe(BlockPos at){return at.equals(bound) && flow.free();}
    boolean potato(){return flow.next()==Food.POTATO;}
    void sent(ItemEntity item,long now){flow.offer(item.getUUID(),now);}
    String reading(){
        var s=flow.save();
        return "Sent "+s.offers()+" · Ate "+s.accepts()+" · Done "+s.finishes()+(s.gaps()>0?" · ? "+s.gaps():"");
    }
    void save(CompoundTag tag){
        var s=flow.save();
        if(s.pending()!=null)tag.putUUID("Serving",s.pending());
        tag.putBoolean("Digesting",s.digesting());tag.putBoolean("PotatoNext",potato());
        tag.putLong("ServeAfter",s.wake());tag.putLong("Served",s.offers());
        tag.putInt("PendingMana",s.promised());tag.putLong("MealMana",s.mana());
        tag.putLong("CarrotMeals",s.carrots());tag.putLong("PotatoMeals",s.potatoes());
        tag.putLong("LastBite",s.started());tag.putLong("LastFinish",s.finished());
        tag.putLong("Accepted",s.accepts());tag.putLong("Digested",s.finishes());tag.putLong("FeedGaps",s.gaps());
    }
    void load(CompoundTag tag){
        detach();
        flow=new RuneFeeding(new RuneFeeding.Saved(tag.hasUUID("Serving")?tag.getUUID("Serving"):null,
                tag.getBoolean("Digesting"),tag.getBoolean("PotatoNext")?Food.POTATO:Food.CARROT,
                tag.getLong("ServeAfter"),tag.getLong("Served"),tag.getLong("Accepted"),
                tag.getLong("Digested"),tag.getLong("FeedGaps"),tag.getInt("PendingMana"),tag.getLong("MealMana"),
                tag.getLong("CarrotMeals"),tag.getLong("PotatoMeals"),tag.getLong("LastBite"),tag.getLong("LastFinish")));
    }
}
