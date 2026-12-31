package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneRipeness;
import com.cybersicilian.exile.rules.spellcraft.RuneRipeness.Stage;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Only the surveyed Ripe spell uses this controller. The single crop ward still watches its face.
 * Store paid claims by position, never a pending command or a cached crop state. */
final class RuneHarvest {
    private final RuneEntity node;
    private final Set<BlockPos> paid=new HashSet<>();
    private List<RuneSites.Site> plots=List.of();
    private RuneRipeness.Index index;
    private RuneRipeness survey;
    private long retry,wakes,lastReady,checks;
    private boolean active;
    RuneHarvest(RuneEntity node){this.node=node;}
    private void subscriptions(boolean add){
        for(int i=0;i<plots.size();i++){
            var center=plots.get(i).pos();
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
                var p=center.offset(x,0,z);
                long chunk=ChunkPos.asLong(p.getX()>>4,p.getZ()>>4);
                if(add)index.watch(chunk,p.asLong(),survey,i);
                else index.unwatch(chunk,p.asLong(),survey,i);
            }
        }
    }
    void detach(){
        if(index!=null)subscriptions(false);
        index=null;
        survey=null;
        plots=List.of();
        retry=0;active=false;
    }
    void clear(){detach();paid.clear();checks=wakes=lastReady=0;}
    void forget(BlockPos pos){detach();paid.remove(pos);}
    private void attach(ServerLevel world){
        plots=node.sites.of(RuneSites.Type.PLOT);
        long claims=0;
        for(int i=0;i<plots.size();i++)if(paid.contains(plots.get(i).pos()))claims|=1L<<i;
        survey=new RuneRipeness(plots.size(),claims);
        index=CropSignals.index(world);
        subscriptions(true);
    }
    /** No plot reads on idle ticks. Events only qualify requests, never authorize a cast. */
    boolean update(ServerLevel world){
        if(survey==null)attach(world);
        if(survey.needsCheck()){
            survey.reconcile(i->{
                var plot=plots.get(i);
                checks++;
                Stage stage=RunePlots.stage(world,plot);
                if(stage==Stage.GROWING)paid.remove(plot.pos());
                return stage;
            });
            if(!active && survey.pending()){wakes++;lastReady=world.getGameTime();}
            active=survey.pending();
            world.blockEntityChanged(node.getBlockPos());
            retry=0;
        }
        return pending();
    }
    boolean pending(){return survey!=null && survey.pending();}
    String reading(){return "Plot wakes "+wakes+" · Checks "+checks;}
    int count(){return survey==null?0:survey.count();}
    boolean eligible(int i){return survey!=null && survey.eligible(i);}
    /** Bounded retry for an already ripe request, e.g. after a full chest. No idle watchdog. */
    boolean attempt(long now){return pending() && now>=retry;}
    void blocked(long now){retry=now+20;}
    void harvested(int i,boolean replanted){
        var pos=plots.get(i).pos();
        if(replanted)paid.remove(pos);
        else paid.add(pos);
        survey.harvested(i,replanted);
        active=survey.pending();
    }
    void save(CompoundTag tag){
        if(checks>0){
            tag.putInt("ReadyPlots",count()); // Diagnostic only, always rebuilt on load.
            tag.putLong("PlotChecks",checks);
            tag.putLong("PlotWakes",wakes);
            tag.putLong("LastPlotReady",lastReady);
        }
        if(!paid.isEmpty())tag.putLongArray("ClaimedPlots",paid.stream().mapToLong(BlockPos::asLong).sorted().toArray());
    }
    void load(CompoundTag tag){
        clear();
        checks=Math.max(0,tag.getLong("PlotChecks"));
        wakes=Math.clamp(tag.getLong("PlotWakes"),0,checks);
        lastReady=Math.max(0,tag.getLong("LastPlotReady"));
        long[] keys=tag.getLongArray("ClaimedPlots");
        if(keys.length>RuneSites.LIMIT)return;
        var plots=node.sites.of(RuneSites.Type.PLOT);
        for(long key:keys)if(plots.stream().anyMatch(s->s.pos().asLong()==key))paid.add(BlockPos.of(key));
    }
}
