package com.cybersicilian.exile_core.compat.ars.runes;

import java.util.*;
import static com.cybersicilian.exile.rules.units.PhysicalUnits.duration;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;

/** Cumulative physical measurements on the current installation. No counters on portable
 * spell data. Taking a difference between two readings never counts a transfer as production. */
final class RuneMeters {
    private long ticks, idle, plots, incomplete, carrots, potatoes, poison;
    private long replants,lastAt,lastTick;
    void replanted(BlockPos at,long tick){
        replants++;lastAt=at.asLong();lastTick=tick;
    }
    private final Map<BlockPos,Long> harvests=new HashMap<>();

    enum Step { SOW, MEAL, BLUE_BATCH, CYAN_BATCH, WATER, BLUE, CYAN, SEED, BREWED, COMPOST, EXTRACT,
                PLANT, HYDRO, BOUND, REBIND }
    private final EnumMap<Step,Long> steps=new EnumMap<>(Step.class);
    void record(Step step){steps.merge(step,1L,Long::sum);}
    private long count(Step step){return steps.getOrDefault(step,0L);}
    void listen(int debit){ticks++;idle+=debit;}
    void gathered(ItemStack stack,int n){
        if(stack.is(Items.CARROT))carrots+=n;
        else if(stack.is(Items.POTATO))potatoes+=n;
        else if(stack.is(Items.POISONOUS_POTATO))poison+=n;
    }
    void harvested(ServerLevel level,RuneSites sites,BlockPos center){
        var registered=sites.of(RuneSites.Type.PLOT).stream().filter(s->s.pos().equals(center)).findFirst();
        if(registered.isEmpty()){incomplete++;return;}
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var at=center.offset(x,0,z);
            if(!level.hasChunkAt(at)){incomplete++;return;}
            var state=level.getBlockState(at);
            if(!registered.get().same(state) || !(state.getBlock() instanceof CropBlock crop)
                    || crop.getAge(state)!=1){incomplete++;return;}
        }
        plots++;
        harvests.merge(center,1L,Long::sum);
    }
    void forget(BlockPos at){harvests.remove(at);}
    void report(List<Component> rows,Mark mark,boolean batch){
        rows.add(Component.literal("Listening "+duration(ticks)+" · "+idle+" R"));
        if(!batch && replants>0)rows.add(Component.literal("Replanted "+replants));
        if(batch)rows.add(Component.literal("Plots "+plots+" · Incomplete "+incomplete));
        if(mark==Mark.NURSERY){
            rows.add(Component.literal("Tall flowers · Blue "+count(Step.BLUE_BATCH)+" · Cyan "+count(Step.CYAN_BATCH)));
            rows.add(Component.literal("Meal "+count(Step.MEAL)+" · Water "+count(Step.WATER)+" · Stocked "+count(Step.BREWED)));
        }
        if(mark==Mark.PLACE){
            rows.add(Component.literal("Planted "+count(Step.PLANT)+" · Hydroangeas "+count(Step.HYDRO)));
            if(count(Step.HYDRO)>0)rows.add(Component.literal("Bound "+count(Step.BOUND)+" · Restored "+count(Step.REBIND)));
        }
        if(mark==Mark.GATHER && carrots+potatoes+poison>0){
            rows.add(Component.literal("Carrots "+carrots+" · Potatoes "+potatoes));
            if(poison>0)rows.add(Component.literal("Poisonous potatoes "+poison));
        }
    }
    void save(CompoundTag t){
        if(!steps.isEmpty()){
            var garden=new CompoundTag();
            steps.forEach((k,v)->garden.putLong(k.name(),v));
            t.put("GardenWork",garden);
        }
        t.putLong("LiveTicks",ticks);t.putLong("IdleSpend",idle);
        if(replants>0){
            t.putLong("Replanted",replants);t.putLong("LastCrop",lastAt);t.putLong("HarvestTick",lastTick);
        }
        if(plots+incomplete>0){t.putLong("Plots",plots);t.putLong("IncompletePlots",incomplete);}
        if(carrots+potatoes+poison>0){
            t.putLong("Carrots",carrots);t.putLong("Potatoes",potatoes);t.putLong("Poisonous",poison);
        }
        var entries=t.getList("GardenSites",net.minecraft.nbt.Tag.TAG_COMPOUND);
        for(int i=0;i<entries.size();i++){
            var row=entries.getCompound(i);
            if("PLOT".equals(row.getString("Type")))
                row.putLong("Harvests",harvests.getOrDefault(BlockPos.of(row.getLong("At")),0L));
        }
    }
    void load(CompoundTag t,RuneSites sites){
        ticks=Math.max(0,t.getLong("LiveTicks"));idle=Math.max(0,t.getLong("IdleSpend"));
        replants=Math.max(0,t.getLong("Replanted"));
        lastAt=t.getLong("LastCrop");lastTick=t.getLong("HarvestTick");
        plots=Math.max(0,t.getLong("Plots"));incomplete=Math.max(0,t.getLong("IncompletePlots"));
        carrots=Math.max(0,t.getLong("Carrots"));potatoes=Math.max(0,t.getLong("Potatoes"));
        poison=Math.max(0,t.getLong("Poisonous"));
        harvests.clear();steps.clear();
        var garden=t.getCompound("GardenWork");
        for(Step step:Step.values()){
            long n=garden.getLong(step.name());
            if(n>0)steps.put(step,n);
        }
        var entries=t.getList("GardenSites",net.minecraft.nbt.Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(RuneSites.LIMIT,entries.size());i++){
            var row=entries.getCompound(i);
            var at=BlockPos.of(row.getLong("At"));
            if(sites.entries.stream().anyMatch(s->s.type()==RuneSites.Type.PLOT && s.pos().equals(at)))
                harvests.put(at,Math.max(0,row.getLong("Harvests")));
        }
    }
}
