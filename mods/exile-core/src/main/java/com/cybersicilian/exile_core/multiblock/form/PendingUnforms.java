package com.cybersicilian.exile_core.multiblock.form;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** A disassembled controller need not bring a distant chunk into memory. Record only origins.
 * Items stay exclusively with the part, so a second load or a later break cannot mint copies. */
final class PendingUnforms extends SavedData {
    private final Map<Long,Long> targets=new HashMap<>();

    static PendingUnforms get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(PendingUnforms::new, PendingUnforms::read, null),"exile_unformed_parts");
    }

    void defer(BlockPos part,BlockPos controller) {
        targets.put(part.asLong(),controller.asLong());
        setDirty();
    }

    void loaded(ServerLevel level,FormedPartBlockEntity part) {
        var pos=part.getBlockPos();
        if (!targets.containsKey(pos.asLong())) return;
        var server=level.getServer();
        server.tell(new TickTask(server.getTickCount(),()->{
            if (!level.isLoaded(pos) || part.isRemoved() || level.getBlockEntity(pos)!=part) return;
            release(level,part);
        }));
    }

    void release(ServerLevel level,FormedPartBlockEntity part) {
        var pos=part.getBlockPos();
        var controller=targets.remove(pos.asLong());
        if (controller==null) return;
        setDirty();
        if (controller!=part.masterPos().asLong() || !FormedParts.isFormed(part.getBlockState())) return;
        FormUnform.releasePart(level,part);
    }

    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registry) {
        var pairs=new long[2*targets.size()];
        int cursor=0;
        for (var e:targets.entrySet()) {
            pairs[cursor++]=e.getKey();
            pairs[cursor++]=e.getValue();
        }
        tag.putLongArray("cells",pairs);
        return tag;
    }

    static PendingUnforms read(CompoundTag data,HolderLookup.Provider registry) {
        var result=new PendingUnforms();
        var pairs=data.getLongArray("cells");
        for (int i=0;i+1<pairs.length;i+=2) result.targets.put(pairs[i],pairs[i+1]);
        return result;
    }
}
