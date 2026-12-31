package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile_core.cue.*;
import com.cybersicilian.exile_core.compat.botania.GardenFlowers;
import net.neoforged.fml.ModList;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** A survey belongs to the installed node, never a portable inscription. Right-click with a feather
 * to start, toggle sites and finish. A player can only sign reachable loaded sites in the same level.
 * Persist enrolments, never an interaction or a partial transaction. */
final class RuneSites {
    static final int LIMIT=64,REACH=24;
    enum Type { EXACT, BED, PLOT, BARREL, SOIL, COMPOST, BASIN, FEED }
    record Site(Type type,BlockPos pos,String id,String state,BlockPos binding){
        boolean same(BlockState s){return id.equals(key(s));}
    }
    private record Session(WeakReference<RuneEntity> node,long end){}
    private static final Map<ServerPlayer,Session> OPEN=new WeakHashMap<>();
    final List<Site> entries=new ArrayList<>();
    int cursor;
    long next;
    private final RuneEntity node;
    RuneSites(RuneEntity n){node=n;}
    static String key(BlockState state){return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();}
    static boolean usable(ServerLevel world,ServerPlayer owner,BlockPos at){
        return owner!=null && owner.isAlive() && owner.mayBuild() && !owner.isSpectator()
                && world==owner.level() && !world.isOutsideBuildHeight(at) && world.hasChunkAt(at)
                && world.getWorldBorder().isWithinBounds(at) && world.mayInteract(owner,at);
    }
    static void init(){NeoForge.EVENT_BUS.addListener(RuneSites::select);}
    private static void select(PlayerInteractEvent.RightClickBlock e){
        if(e.getHand()!=InteractionHand.MAIN_HAND || !e.getItemStack().is(Items.FEATHER)
                || !(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer)return;
        var world=p.serverLevel();
        var pos=e.getPos();
        if(!usable(world,p,pos) || !p.canInteractWithBlock(pos,0))return;
        Session session=OPEN.get(p);
        var current=session!=null && session.end>=world.getGameTime()?session.node.get():null;
        if(current!=null && (current.isRemoved() || current.getLevel()!=world || !p.getUUID().equals(current.owner)
                || !current.canSurvey() || !world.hasChunkAt(current.getBlockPos())))current=null;
        if(current==null && !(world.getBlockEntity(pos) instanceof RuneEntity rune && rune.canSurvey()))return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        if(world.getBlockEntity(pos) instanceof RuneEntity socket){
            OPEN.remove(p);
            if(socket==current){Cue.mark(p,pos);return;}
            if(!socket.canSurvey() || !p.getUUID().equals(socket.owner)){Cue.no(p,pos,Why.OWNED);return;}
            OPEN.put(p,new Session(new WeakReference<>(socket),world.getGameTime()+2400));
            Cue.show(p,pos,new ItemStack(Items.FEATHER));return;
        }
        if(current==null)return;
        OPEN.put(p,new Session(new WeakReference<>(current),world.getGameTime()+2400));
        current.sites.toggle(world,p,pos,e.getFace());
    }
    private void toggle(ServerLevel world,ServerPlayer p,BlockPos pos,Direction face){
        if(!node.getBlockPos().closerThan(pos,REACH+0.01)){Cue.no(p,pos,Why.PLACE);return;}
        var state=world.getBlockState(pos);
        var mark=node.circuit.mark();
        var chosen=pos;
        if(mark==Mark.PLACE && face==Direction.UP && state.isCollisionShapeFullBlock(world,pos))chosen=pos.above();
        if(!usable(world,p,chosen) || !node.getBlockPos().closerThan(chosen,REACH+.01)){Cue.no(p,pos,Why.PLACE);return;}
        if(state.is(Blocks.BARREL))chosen=pos;
        for(int i=0;i<entries.size();i++)if(entries.get(i).pos.equals(chosen)){
            if(entries.get(i).type==Type.FEED)node.feeder.clear();
            node.meters.forget(chosen);
            if(entries.get(i).type==Type.PLOT)node.harvest.forget(chosen);
            entries.remove(i);cursor=0;node.setChanged();Cue.no(p,pos,Why.DONE);return;
        }
        if(entries.size()>=LIMIT){Cue.no(p,pos,Why.FULL);return;}
        Site site=describe(world,p,chosen,mark);
        if(site==null){Cue.no(p,pos,Why.WRONG_TOOL);return;}
        if(site.type==Type.BARREL && of(Type.BARREL).size()>=(mark==Mark.FEED?2:1)){
            Cue.no(p,pos,Why.FULL);return;
        }
        if((site.type==Type.FEED || site.type==Type.BASIN) && !of(site.type).isEmpty()){
            Cue.no(p,pos,Why.FULL);return;
        }
        if(site.type==Type.PLOT && of(Type.PLOT).stream().anyMatch(s->
                s.pos.getY()==site.pos.getY() && Math.abs(s.pos.getX()-site.pos.getX())<=2
                        && Math.abs(s.pos.getZ()-site.pos.getZ())<=2)){
            Cue.no(p,pos,Why.PLACE);return;
        }
        entries.add(site);
        if(site.type==Type.PLOT)node.harvest.detach();
        node.setChanged();
        Cue.mark(p,chosen);
    }
    private Site describe(ServerLevel w,ServerPlayer p,BlockPos at,Mark mark){
        BlockState state=w.getBlockState(at);
        String id=key(state);
        if(mark==Mark.MATCH)return new Site(Type.EXACT,at,id,state.toString(),null);
        if(mark==Mark.BOLT){
            if(!(state.getBlock() instanceof CropBlock) || RunePlots.launch(w,node.getBlockPos(),at)==null)return null;
            return new Site(Type.PLOT,at,id,"",null);
        }
        if(state.is(Blocks.BARREL))return new Site(Type.BARREL,at,id,"",null);
        if(mark==Mark.PLACE){
            if(id.equals("botania:hydroangeas") && ModList.get().isLoaded("botania")){
                BlockPos bound=GardenFlowers.spreader(w,at);
                if(bound==null)return null;
                return new Site(Type.BED,at,id,"",bound.immutable());
            }
            // For a vacant bed, hold the intended single-block plant in the other hand.
            if(state.isAir() && p.getOffhandItem().getItem() instanceof BlockItem seed)state=seed.getBlock().defaultBlockState();
            if(!(state.getBlock() instanceof BushBlock) || state.hasBlockEntity() ||
                    state.getBlock() instanceof DoublePlantBlock || state.is(Blocks.DEAD_BUSH))return null;
            return new Site(Type.BED,at,key(state),"",null);
        }
        if(mark==Mark.FEED && id.equals("botania:gourmaryllis"))return new Site(Type.FEED,at,id,"",null);
        if(mark==Mark.NURSERY){
            if(state.is(Blocks.COMPOSTER))return new Site(Type.COMPOST,at,id,"",null);
            if(id.startsWith("botania:") && id.endsWith("petal_apothecary"))return new Site(Type.BASIN,at,id,"",null);
            if(state.is(net.minecraft.tags.BlockTags.DIRT)){
                String petal=BuiltInRegistries.ITEM.getKey(p.getOffhandItem().getItem()).toString();
                if(petal.equals("botania:blue_mystical_petal") || petal.equals("botania:cyan_mystical_petal"))
                    return new Site(Type.SOIL,at,id,petal,null);
            }
        }
        return null;
    }
    List<Site> of(Type type){return entries.stream().filter(s->s.type==type).toList();}
    boolean exact(ServerLevel w,ServerPlayer p){
        var sites=of(Type.EXACT);
        return !sites.isEmpty() && sites.stream().allMatch(s->usable(w,p,s.pos)
                && s.same(w.getBlockState(s.pos)) && s.state.equals(w.getBlockState(s.pos).toString()));
    }
    void clear(){
        node.harvest.clear();
        entries.clear();cursor=0;next=0;
        OPEN.entrySet().removeIf(e->e.getValue().node.get()==node);
    }
    void save(CompoundTag tag){
        ListTag list=new ListTag();
        for(Site site:entries){
            var s=new CompoundTag();
            s.putString("Type",site.type.name());s.putLong("At",site.pos.asLong());
            s.putString("Block",site.id);s.putString("Value",site.state);
            if(site.binding!=null)s.putLong("Spreader",site.binding.asLong());
            list.add(s);
        }
        if(!list.isEmpty())tag.put("GardenSites",list);
        tag.putInt("SiteCursor",cursor);tag.putLong("SiteAfter",next);
    }
    void load(CompoundTag tag){
        entries.clear();
        var list=tag.getList("GardenSites",Tag.TAG_COMPOUND);
        Set<BlockPos> seen=new HashSet<>();
        for(int i=0;i<Math.min(list.size(),LIMIT);i++){
            var s=list.getCompound(i);
            BlockPos at=BlockPos.of(s.getLong("At"));
            String id=s.getString("Block"),value=s.getString("Value");
            if(!s.contains("At") || !node.getBlockPos().closerThan(at,REACH+.01) || id.length()>256
                    || ResourceLocation.tryParse(id)==null || value.length()>512 || !seen.add(at))continue;
            try{
                entries.add(new Site(Type.valueOf(s.getString("Type")),at,id,value,
                        s.contains("Spreader")?BlockPos.of(s.getLong("Spreader")):null));
            }catch(IllegalArgumentException ignored){}
        }
        cursor=Math.clamp(tag.getInt("SiteCursor"),0,LIMIT-1);
        next=Math.max(0,tag.getLong("SiteAfter"));
    }
}
