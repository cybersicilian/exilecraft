package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** One view of a published, finite event. There is no local start time or replay
 * queue. A missing position is unknown, including when (0,0,0) is a valid cell. */
public record ActivityPulse(String type,long serial,long start,int period,
                            @Nullable BlockPos from,@Nullable BlockPos to,@Nullable BlockPos via,
                            @Nullable ResourceLocation item,int count,int slot,long value) {
    public static List<ActivityPulse> read(CompoundTag data,long now) {
        var events=MachineActivity.events(data,now);
        if (events.isEmpty()) return List.of();
        var result=new ArrayList<ActivityPulse>(events.size());
        var seen=new HashSet<Long>();
        for (var event:events) {
            if (!event.contains("serial",Tag.TAG_LONG) || !event.contains("start",Tag.TAG_LONG)
                    || !event.contains("period",Tag.TAG_INT) || event.getString("type").isBlank()) continue;
            long serial=event.getLong("serial");
            long start=event.getLong("start");
            int count=event.getInt("count");
            if (serial<=0 || start<0 || start>now || count<0 || !seen.add(serial)) continue;
            var id=event.getString("item");
            result.add(new ActivityPulse(event.getString("type"),serial,start,event.getInt("period"),
                    pos(event,"from"),pos(event,"to"),pos(event,"via"),
                    id.isBlank()?null:ResourceLocation.tryParse(id),count,
                    event.contains("slot",Tag.TAG_INT)?event.getInt("slot"):-1,
                    event.contains("value",Tag.TAG_LONG)?event.getLong("value"):-1L));
        }
        return List.copyOf(result);
    }

    private static @Nullable BlockPos pos(CompoundTag event,String field) {
        return event.contains(field,Tag.TAG_LONG)?BlockPos.of(event.getLong(field)):null;
    }

    public boolean live(long now) {
        return now>=start && now-start<period;
    }

    public double fraction(long now,float partial) {
        if (!live(now) || !Float.isFinite(partial)) return 1;
        return Math.clamp((now-start+Math.clamp(partial,0,1))/(double)period,0,1);
    }

    /** The public event only contains an item ID. Never reconstruct a saved
     * component patch, a private address or an owner's key from this sample. */
    public ItemStack sample() {
        if (item==null || count<1) return ItemStack.EMPTY;
        var kind=BuiltInRegistries.ITEM.getOptional(item);
        return kind.isEmpty()?ItemStack.EMPTY:new ItemStack(kind.get());
    }
}
