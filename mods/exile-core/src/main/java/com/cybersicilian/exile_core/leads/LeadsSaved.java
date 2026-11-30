package com.cybersicilian.exile_core.leads;

import com.cybersicilian.exile.rules.leads.LeadProgress;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** A player's {@link LeadProgress}, saved on the player and kept through death. */
public final class LeadsSaved implements INBTSerializable<CompoundTag> {
    private final LeadProgress progress = new LeadProgress();

    public LeadProgress progress() { return progress; }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        t.put("open", list(progress.open()));
        t.put("closed", list(progress.closed()));
        t.put("chapters", list(progress.chaptersClosed()));
        t.put("learned", list(progress.learned()));
        if (progress.pinned() != null) t.putString("pinned", progress.pinned());
        CompoundTag counts = new CompoundTag();
        for (Map.Entry<String, int[]> e : progress.counts().entrySet()) counts.putIntArray(e.getKey(), e.getValue());
        t.put("counts", counts);
        return t;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag t) {
        progress.clear();
        for (Tag x : t.getList("open", Tag.TAG_STRING)) progress.restoreOpen(x.getAsString());
        for (Tag x : t.getList("closed", Tag.TAG_STRING)) progress.restoreClosed(x.getAsString());
        for (Tag x : t.getList("chapters", Tag.TAG_STRING)) progress.restoreChapterClosed(x.getAsString());
        for (Tag x : t.getList("learned", Tag.TAG_STRING)) progress.learn(x.getAsString());
        if (t.contains("pinned")) progress.restorePinned(t.getString("pinned"));
        CompoundTag counts = t.getCompound("counts");
        for (String k : counts.getAllKeys()) {
            int[] c = counts.getIntArray(k);
            for (int i = 0; i < c.length; i++) progress.setCount(k, i, c[i]);
        }
    }

    private static ListTag list(Iterable<String> ids) {
        ListTag l = new ListTag();
        for (String s : ids) l.add(StringTag.valueOf(s));
        return l;
    }
}
