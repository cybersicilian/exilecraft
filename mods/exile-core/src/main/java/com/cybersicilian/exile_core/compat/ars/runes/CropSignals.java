package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneRipeness;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** Crop writes may precede block callbacks or be rolled back. Never charge, load chunks,
 * inspect the world or invoke a spell here. This hook has no optional mod dependencies. */
public final class CropSignals {
    private CropSignals(){}
    private static final Map<ServerLevel,RuneRipeness.Index> LEVELS=new WeakHashMap<>();
    static void init(){
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e)->boundary(e));
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload e)->boundary(e));
    }
    static RuneRipeness.Index index(ServerLevel world){
        return LEVELS.computeIfAbsent(world,k->new RuneRipeness.Index());
    }
    private static boolean mature(BlockState state){
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }
    public static void changed(LevelChunk chunk,BlockPos at,BlockState before,BlockState after){
        if(!(chunk.getLevel() instanceof ServerLevel world) || !mature(before) && !mature(after))return;
        long cell=at.asLong(),key=chunk.getPos().toLong();
        if(!world.getServer().isSameThread()){
            // Generation workers do not touch the level map. Reconciliation also runs at chunk load.
            world.getServer().execute(()->invalidate(world,key,cell));
        }else invalidate(world,key,cell);
    }
    private static void invalidate(ServerLevel world,long key,long cell){
        var index=LEVELS.get(world);
        if(index!=null)index.changed(key,cell);
    }
    private static void boundary(ChunkEvent event){
        if(!(event.getLevel() instanceof ServerLevel world))return;
        long key=event.getChunk().getPos().toLong();
        world.getServer().execute(()->{
            var index=LEVELS.get(world);
            if(index!=null)index.boundary(key);
        });
    }
}
