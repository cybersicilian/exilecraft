package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** Native structures remain individual blocks. Invalidate issued hatches on a
 * changed structural cell even when the next defence or building check is later.
 * Lookup is restricted to this chunk. No ticket or reference to a level is kept. */
@EventBusSubscriber(modid=ExileCore.MODID)
public final class SiteWatch {
    private SiteWatch() {}
    private static final Map<ServerLevel,Map<Long,Map<BlockPos,Map<Long,Block>>>> sites=new WeakHashMap<>();

    static Set<Long> track(ServerLevel level,BlockPos origin,
                           java.util.List<com.cybersicilian.exile.rules.multiblock.MultiblockPattern.Cell> cells) {
        var seen=new HashSet<Long>();
        var rows=sites.computeIfAbsent(level,k->new HashMap<>());
        for (var cell:cells) {
            var pos=origin.offset(cell.dx(),cell.dy(),cell.dz());
            var chunk=ChunkPos.asLong(pos);
            seen.add(chunk);
            rows.computeIfAbsent(chunk,k->new HashMap<>()).computeIfAbsent(origin,k->new HashMap<>())
                    .put(pos.asLong(),level.getBlockState(pos).getBlock());
        }
        return seen;
    }
    static void clear(ServerLevel level,BlockPos origin,Set<Long> chunks) {
        var rows=sites.get(level);
        if (rows==null) return;
        for (long chunk:chunks) {
            var owners=rows.get(chunk);
            if (owners!=null && owners.remove(origin)!=null && owners.isEmpty()) rows.remove(chunk);
        }
    }

    @SubscribeEvent public static void update(BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel() instanceof ServerLevel level)
            changed(level,event.getPos(),event.getState().getBlock());
    }

    static void changed(ServerLevel level,BlockPos pos,Block now) {
        var rows=sites.get(level);
        if (rows==null) return;
        var owners=rows.get(ChunkPos.asLong(pos));
        if (owners==null) return;
        for (var entry:owners.entrySet()) {
            var was=entry.getValue().get(pos.asLong());
            if (was!=null && was!=now) suspend(level,entry.getKey());
        }
    }

    @SubscribeEvent public static void unload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var rows=sites.get(level);
        if (rows==null) return;
        var owners=rows.get(event.getChunk().getPos().toLong());
        if (owners!=null) for (var origin:Set.copyOf(owners.keySet()))
            if (!event.getChunk().getPos().equals(new ChunkPos(origin))) suspend(level,origin);
    }

    private static void suspend(ServerLevel level,BlockPos origin) {
        if (level.isLoaded(origin) && level.getBlockEntity(origin) instanceof SiteFrames.Owner owner)
            owner.frameSite().suspend();
    }
}
