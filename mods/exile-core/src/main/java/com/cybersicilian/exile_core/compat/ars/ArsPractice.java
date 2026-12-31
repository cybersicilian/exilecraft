package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile.rules.spellcraft.SpellStudy.*;
import com.cybersicilian.exile_core.spellcraft.SpellPractice;
import com.hollingsworth.arsnouveau.api.event.*;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.api.util.SpellUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One server receipt follows cloned Ars contexts. A tool or inscription cannot issue one.
 * Resolve events can precede mana expenditure (Touch), or trail it by many ticks (projectiles).
 * Check both, and cancellation, after resolution. Expire unresolved attempts without payment. */
final class ArsPractice {
    private ArsPractice(){}
    private static final String KEY="exilePractice";
    private record Link(Trial parent,Weave.Strand strand,int branch,int iteration){}
    private static final Map<SpellContext,Link> links=new WeakHashMap<>();
    private static final Map<UUID,Trial> live=new LinkedHashMap<>();
    private static final Map<SpellContext,Before> checks=new IdentityHashMap<>();
    static final class Trial {
        final ServerPlayer player;
        final ServerLevel level;
        final Attempt draw;
        final SpellCastEvent event;
        final int circle;
        final long ends;
        final Flight flight;
        final Link echo;
        boolean charged, pending;
        int successfulIterations;
        String effect;
        Result result=Result.NONE;
        Logic logic;
        Trial(ServerPlayer p,SpellCastEvent e,Link inherited){
            player=p;level=p.serverLevel();event=e;echo=inherited;
            draw=echo==null?SpellPractice.attempt(p):echo.parent.draw;
            flight=echo==null?FlightCast.match(e.context):Flight.DEFAULT;
            circle=flight.circle(ArsCards.circle(e.spell));
            ends=level.getGameTime()+400;
        }
    }
    static void init(){
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,(SpellCostCalcEvent.Post e)->{
            Trial trial=find(e.context);
            if(trial!=null && trial.event.context==e.context && e.currentCost>0)trial.charged=true;
        });
        bus.addListener(EventPriority.LOWEST,ArsPractice::before);
        bus.addListener(EventPriority.LOWEST,ArsPractice::after);
        bus.addListener(EventPriority.LOWEST,(ServerTickEvent.Post e)->settle());
        bus.addListener((ServerStoppedEvent e)->{checks.clear();links.clear();live.clear();});
    }
    static void begin(ServerPlayer p,SpellCastEvent event){
        var context=event.context;
        if(!SpellPractice.player(p) || event.isCanceled() || context==null || event.spell==null
                || event.spell.getCastMethod()==null || !(context.getCaster() instanceof PlayerCaster)
                || context.castingTile!=null || live.size()>=4096)return;
        var link=links.remove(context);
        if(link!=null && link.parent==null)return;
        UUID id=UUID.randomUUID();
        context.tag.putUUID(KEY,id);
        live.put(id,new Trial(p,event,link));
    }
    static Trial find(SpellContext context){
        if(context==null || !context.tag.hasUUID(KEY))return null;
        var t=live.get(context.tag.getUUID(KEY));
        return t!=null && t.player==context.getUnwrappedCaster()?t:null;
    }
    static void echo(Trial original,SpellContext context,Weave.Strand strand,int row,int iteration){
        links.put(context,new Link(original,strand,row,iteration));
    }
    static void frame(SpellContext context,FlightPath path){
        var t=find(context);
        if(t==null || t.logic!=null)return;
        t.logic=SpellStudy.flight(path).orElse(null);
        t.pending=t.logic==null && !path.done() && !t.flight.mods().isEmpty();
    }
    private record Before(LivingEntity target,float health,float shield,int fire,int frozen,boolean enemy,
                          Map<BlockPos,CropBlock> plants){
        Result outcome(ServerLevel level){
            if(target!=null && target.level()==level){
                if(enemy){
                    if(!target.isAlive() && target.getHealth()<=0)return Result.DEFEATED;
                    if(target.getHealth()+target.getAbsorptionAmount()<health+shield)return Result.FOUGHT;
                    if(target.getTicksFrozen()>frozen || target.getRemainingFireTicks()>Math.max(0,fire))return Result.DEFENDED;
                }else if(target.isAlive()){
                    if(target.getHealth()>health)return Result.HEALED;
                    if(target.getAbsorptionAmount()>shield || fire>0 && !target.isOnFire())return Result.DEFENDED;
                }
            }
            for(var e:plants.entrySet()){
                if(!level.hasChunkAt(e.getKey()))continue;
                var now=level.getBlockState(e.getKey());
                if(now.is(e.getValue()) && e.getValue().getAge(now)==1)return Result.HARVESTED;
            }
            return Result.NONE;
        }
    }
    private static void before(EffectResolveEvent.Pre e){
        Trial t=find(e.context);
        if(t==null || t.level!=e.world || t.result!=Result.NONE || t.event.isCanceled())return;
        checks.remove(e.context);
        if(e.rayTraceResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target){
            boolean foe=SpellPractice.opponent(t.player,target);
            if(foe || SpellPractice.ally(t.player,target))
                checks.put(e.context,new Before(target,target.getHealth(),target.getAbsorptionAmount(),
                        target.getRemainingFireTicks(),target.getTicksFrozen(),foe,Map.of()));
        }else if(e.rayTraceResult instanceof BlockHitResult b
                && "ars_nouveau:glyph_harvest".equals(e.resolveEffect.getRegistryName().toString())){
            var plants=new HashMap<BlockPos,CropBlock>();
            for(BlockPos pos:SpellUtil.calcAOEBlocks(e.shooter,b.getBlockPos(),b,e.spellStats)){
                if(plants.size()>=81)break;
                for(BlockPos at:List.of(pos,pos.above())){
                    if(!t.level.hasChunkAt(at) || !t.level.mayInteract(t.player,at))continue;
                    var state=t.level.getBlockState(at);
                    if(state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state))plants.put(at.immutable(),crop);
                }
            }
            if(!plants.isEmpty())checks.put(e.context,new Before(null,0,0,0,0,false,plants));
        }
    }
    private static void after(EffectResolveEvent.Post e){
        var snapshot=checks.remove(e.context);
        if(snapshot==null)return;
        Trial t=find(e.context);
        if(t==null || t.level!=e.world || t.event.isCanceled() || e.context.isCanceled())return;
        var result=snapshot.outcome(t.level);
        if(result==Result.NONE)return;
        t.effect=e.resolveEffect.getRegistryName().toString();
        t.result=result;
    }
    private static void settle(){
        checks.clear();
        for(var it=live.values().iterator();it.hasNext();){
            var t=it.next();
            if(t.level.getGameTime()>t.ends || !SpellPractice.player(t.player) || t.player.serverLevel()!=t.level
                    || t.event.isCanceled() || t.event.context.isCanceled()){
                it.remove();continue;
            }
            if(!t.charged || t.result==Result.NONE)continue;
            if(t.pending && t.level.getGameTime() < t.ends-400+FlightPath.LIFE+2)continue;
            it.remove();
            if(t.echo!=null){
                var parent=t.echo.parent;
                if(parent.event.isCanceled() || parent.event.context.isCanceled() || !parent.charged)continue;
                // A scheduled repeat with a failed first effect is only one demonstrated success.
                parent.successfulIterations |= 1 << (t.echo.iteration-1);
                t.logic=SpellStudy.weave(t.echo.strand,t.echo.branch,Integer.bitCount(parent.successfulIterations)).orElse(null);
            }
            var method=t.event.spell.getCastMethod().getRegistryName().toString();
            var gameplay=new Function(method,t.effect,t.flight.form(),t.logic);
            SpellPractice.finish(t.player,t.draw,new Evidence(t.circle,true,true,true,t.result,gameplay));
        }
    }
}
