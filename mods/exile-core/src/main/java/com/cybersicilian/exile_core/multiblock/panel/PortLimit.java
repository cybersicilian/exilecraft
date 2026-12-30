package com.cybersicilian.exile_core.multiblock.panel;

import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** The upper detent leaves rate uncapped. A percentage always means a fraction of the real storage limit. */
public enum PortLimit {
    FEED("feed_rate",65,"items_tick"), DRAW("take_size",65,"items_pull"),
    LOW("low",100,"percent"), HIGH("high",100,"percent"),
    FLUID("fluid",100,"percent"), POWER("power",100,"percent"),
    VALVE("valve",4001,"mb_tick"), THROTTLE("throttle",65537,"fe_tick");
    public final String id, unit;
    public final int max;
    PortLimit(String key,int max,String unit) { this.id=key; this.max=max; this.unit=unit; }
    public int read(CompoundTag tag) {
        return tag.contains(id,Tag.TAG_INT)?Math.clamp(tag.getInt(id),0,max):max;
    }

    public boolean uncapped(int value) { return max!=100 && value==max; }
    public static Optional<PortLimit> byId(String id) {
        for (var knob:values()) if (knob.id.equals(id)) return Optional.of(knob);
        return Optional.empty();
    }
}
