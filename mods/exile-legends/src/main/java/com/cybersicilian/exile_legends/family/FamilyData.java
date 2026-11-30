package com.cybersicilian.exile_legends.family;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** The {@link FamilyTree}, saved with the overworld as exile_legends_family. */
public final class FamilyData extends SavedData {
    public final FamilyTree tree = new FamilyTree();

    public static FamilyData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(FamilyData::new, FamilyData::load, null), "exile_legends_family");
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag members = new ListTag();
        for (FamilyTree.Member m : tree.all()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", m.id);
            t.putString("name", m.name == null ? "" : m.name);
            t.putBoolean("player", m.player);
            ListTag parents = new ListTag();
            m.parents.forEach(p -> parents.add(NbtUtils.createUUID(p)));
            t.put("parents", parents);
            if (m.spouse != null) t.putUUID("spouse", m.spouse);
            t.putLong("born", m.born);
            t.putLong("died", m.died);
            members.add(t);
        }
        tag.put("members", members);
        ListTag expecting = new ListTag();
        for (FamilyTree.Expecting e : tree.expecting) {
            CompoundTag t = new CompoundTag();
            t.putUUID("a", e.a());
            t.putUUID("b", e.b());
            t.putUUID("town", e.town());
            t.putLong("due", e.due());
            expecting.add(t);
        }
        tag.put("expecting", expecting);
        return tag;
    }

    private static FamilyData load(CompoundTag tag, HolderLookup.Provider registries) {
        FamilyData d = new FamilyData();
        for (Tag raw : tag.getList("members", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            FamilyTree.Member m = d.tree.member(t.getUUID("id"), t.getString("name"), t.getBoolean("player"));
            for (Tag p : t.getList("parents", Tag.TAG_INT_ARRAY)) m.parents.add(NbtUtils.loadUUID(p));
            m.spouse = t.hasUUID("spouse") ? t.getUUID("spouse") : null;
            m.born = t.getLong("born");
            m.died = t.getLong("died");
        }
        for (Tag raw : tag.getList("expecting", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            d.tree.expecting.add(new FamilyTree.Expecting(t.getUUID("a"), t.getUUID("b"), t.getUUID("town"), t.getLong("due")));
        }
        return d;
    }
}
