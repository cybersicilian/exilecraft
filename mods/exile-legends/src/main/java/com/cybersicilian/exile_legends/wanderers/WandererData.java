package com.cybersicilian.exile_legends.wanderers;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** This world's wanderers and what became of them, saved with the overworld. */
public final class WandererData extends SavedData {
    private static final String NAME = "exile_legends_wanderers";

    /** One wanderer's spec and its story so far. */
    public static final class Entry {
        public final WandererGen.Spec spec;
        public boolean ended;
        public String endedBy = "";
        public long endedDay;
        public int kills;
        public boolean met;
        boolean carved;

        Entry(WandererGen.Spec spec) { this.spec = spec; }
    }

    final List<Entry> entries = new ArrayList<>();
    boolean generated;

    public static WandererData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(WandererData::new, WandererData::load, null), NAME);
    }

    public List<Entry> entries() { return entries; }

    public Entry entry(int id) {
        return id >= 0 && id < entries.size() ? entries.get(id) : null;
    }

    void accept(List<WandererGen.Spec> specs) {
        entries.clear();
        for (WandererGen.Spec s : specs) entries.add(new Entry(s));
        generated = true;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("generated", generated);
        ListTag list = new ListTag();
        for (Entry e : entries) {
            WandererGen.Spec s = e.spec;
            CompoundTag t = new CompoundTag();
            t.putString("band", s.band().id());
            t.putString("name", s.name());
            t.putString("body", s.body().id());
            t.putDouble("health", s.body().health());
            t.putDouble("speed", s.body().speed());
            t.putDouble("scale", s.body().scale());
            t.putBoolean("climbs", s.body().climbs());
            t.putString("material", s.material().id());
            t.putDouble("armor", s.material().armor());
            t.putBoolean("fireproof", s.material().fireproof());
            t.putString("texture", s.material().texture());
            t.putString("ability", s.ability().id());
            t.putString("delivery", s.ability().delivery());
            t.putIntArray("lair", new int[] {s.lairX(), s.lairY(), s.lairZ()});
            t.putBoolean("ended", e.ended);
            t.putString("ended_by", e.endedBy);
            t.putLong("ended_day", e.endedDay);
            t.putInt("kills", e.kills);
            t.putBoolean("met", e.met);
            t.putBoolean("carved", e.carved);
            list.add(t);
        }
        tag.put("wanderers", list);
        return tag;
    }

    private static WandererData load(CompoundTag tag, HolderLookup.Provider registries) {
        WandererData d = new WandererData();
        d.generated = tag.getBoolean("generated");
        int id = 0;
        for (Tag raw : tag.getList("wanderers", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            WandererGen.Band band = WandererGen.BANDS.stream().filter(b -> b.id().equals(t.getString("band"))).findFirst()
                    .orElse(WandererGen.BANDS.get(Math.min(id, WandererGen.BANDS.size() - 1)));
            int[] lair = t.getIntArray("lair");
            if (lair.length != 3) lair = new int[] {0, band.middle(), 0};
            WandererGen.Spec s = new WandererGen.Spec(id++, band, t.getString("name"),
                    new WandererGen.Body(t.getString("body"), t.getDouble("health"), t.getDouble("speed"), t.getDouble("scale"), t.getBoolean("climbs")),
                    new WandererGen.Material(t.getString("material"), t.getDouble("armor"), t.getBoolean("fireproof"), t.getString("texture")),
                    new WandererGen.Ability(t.getString("ability"), t.getString("delivery")),
                    lair[0], lair[1], lair[2]);
            Entry e = new Entry(s);
            e.ended = t.getBoolean("ended");
            e.endedBy = t.getString("ended_by");
            e.endedDay = t.getLong("ended_day");
            e.kills = t.getInt("kills");
            e.met = t.getBoolean("met");
            e.carved = t.getBoolean("carved");
            d.entries.add(e);
        }
        return d;
    }
}
