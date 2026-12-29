package trial;
import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.soil.SoilBlock;
import com.dtteam.dynamictrees.tree.species.Species;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.*;
import static trial.Catalog.FIRE;

/** Per-dimension queue. No chunk tickets, neighbourhood search, or global cross-world state. */
final class RootRecovery extends SavedData {
    private final Map<Long,Recovery> roots=new LinkedHashMap<>();
    private static RootRecovery load(CompoundTag tag,HolderLookup.Provider registries){
        var store=new RootRecovery();
        for(var entry:tag.getList("roots",Tag.TAG_COMPOUND)){
            var r=Recovery.decode((CompoundTag)entry);store.roots.put(r.pos(),r);
        }
        return store;
    }
    public CompoundTag save(CompoundTag n,HolderLookup.Provider p){
        var list=new ListTag();roots.values().forEach(r->list.add(r.encode()));n.put("roots",list);return n;
    }
    static RootRecovery get(ServerLevel l){
        return l.getDataStorage().computeIfAbsent(new Factory<>(RootRecovery::new,RootRecovery::load),"exile_trial_tree_recovery");
    }
    boolean pending(BlockPos pos){return roots.containsKey(pos.asLong());}
    static String id(BlockState state){return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();}
    static String soil(BlockState s){return id(s.getBlock() instanceof SoilBlock root?root.getPrimitiveSoilState(s):s);}
    static boolean begin(ServerLevel l,BlockPos pos,BlockState branch,int radius){
        if(!(branch.getBlock() instanceof BranchBlock))return false;
        var beneath=l.getBlockState(pos.below());
        if(!(beneath.getBlock() instanceof SoilBlock root))return false;
        if(Char.protectedArea.test(l,pos.below()))return true;
        var type=root.getSpecies(beneath,l,pos.below());
        if(type==null||!type.isValid())return true;
        var store=get(l);
        if(store.roots.containsKey(pos.asLong()))return true;
        var r=new Recovery(pos.asLong(),type.getRegistryName().toString(),soil(beneath),id(branch),radius,
            l.getGameTime(),l.random.nextInt(100)<FIRE.replant(),false,false);
        store.roots.put(r.pos(),r);store.setDirty();
        return true;
    }
    static void collapsed(ServerLevel l,BlockPos pos){
        var store=get(l);var r=store.roots.get(pos.asLong());
        if(r!=null){store.roots.put(r.pos(),r.reschedule(l.getGameTime()+2400,r.radius(),true));store.setDirty();}
    }
    static void tick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel l)||l.getGameTime()%20!=0 ||
            !l.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)||FIRE.disabled().contains(l.dimension().location().toString()))return;
        var store=get(l);int budget=Math.min(16,store.roots.size());
        while(budget-->0 && !store.roots.isEmpty()){
            var it=store.roots.entrySet().iterator();var r=it.next().getValue();it.remove();
            var next=step(l,r);
            if(next!=null)store.roots.put(next.pos(),next);
            if(r!=next)store.setDirty();
        }
    }
    static Recovery step(ServerLevel l,Recovery r){
        var p=BlockPos.of(r.pos());long now=l.getGameTime();
        if(now<r.due()||!l.hasChunkAt(p)||Char.protectedArea.test(l,p)||Char.protectedArea.test(l,p.below()))return r;
        if(l.getNearestPlayer(p.getX()+.5,p.getY()+.5,p.getZ()+.5,FIRE.distance(),true)==null)return r;
        var s=l.getBlockState(p);var ground=l.getBlockState(p.below());
        boolean original=s.getBlock() instanceof BranchBlock b && id(s).equals(r.branch()) && b.getRadius(s)==r.radius();
        boolean charred=s.getBlock() instanceof Char.Branch mark && mark.phase==Mechanics.Phase.CHAR&&s.getValue(Char.WIDTH)==r.radius()&&!r.gap();
        if(s.getBlock() instanceof Char.Branch mark && mark.phase==Mechanics.Phase.SMOLDER)return r.scorched()&&!r.gap()?r:null;
        if(ground.getBlock() instanceof SoilBlock live){
            var existing=live.getSpecies(ground,l,p.below());
            if(existing!=null&&existing.isValid()&&!existing.getRegistryName().toString().equals(r.species()))return null;
        }
        if(original && l.isRainingAt(p.above()))return null;
        var what=r.decide(now,true,r.soil().equals(soil(ground)),original,charred,s.isAir(),l.isEmptyBlock(p.above()));
        switch(what){
            case WAIT:return r;
            case RETIRE:return null;
            case THIN:{
                Forest.thin(l,p,s,r.radius(),Direction.DOWN);
                var current=l.getBlockState(p);
                if(current.getBlock()!=s.getBlock())return null;
                int size=((BranchBlock)current.getBlock()).getRadius(current);
                return size<1?null:r.reschedule(now+60,size,false);
            }
            case SCORCH:{
                if(!l.setBlockAndUpdate(p,Char.state("smoldering_branch",r.radius())))return null;
                return r.burned(now+2460);
            }
            case PLANT:{
                var species=Species.REGISTRY.get(ResourceLocation.parse(r.species()));
                if(species==null||!species.isValid()||!species.getRegistryName().toString().equals(r.species()))return r;
                if(charred&&!l.removeBlock(p,false))return r;
                if(species.canSaplingGrow(l,p)&&species.plantSapling(l,p,false))return null;
                if(charred&&l.isEmptyBlock(p))l.setBlockAndUpdate(p,s);
                return r.reschedule(now+1200,r.radius(),r.gap());
            }
        }
        throw new IllegalStateException();
    }
}
