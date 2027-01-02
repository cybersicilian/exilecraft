package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import static com.cybersicilian.exile_frontier.reach.ReachWorks.*;

/** A tank can accept less on execution than on simulation. Preserve any unreturnable remainder even across unforming. */
final class FreightRecovery extends SavedData {
    private ListTag held = new ListTag();

    private static FreightRecovery get(FormedMasterBlockEntity master) {
        var level = (ServerLevel) master.level();
        return level.getDataStorage().computeIfAbsent(new Factory<>(FreightRecovery::new, FreightRecovery::load, null),
                "exile_frontier_freight_recovery");
    }

    private static FreightRecovery load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new FreightRecovery();
        data.held = tag.getList("held", Tag.TAG_COMPOUND);
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("held", held);
        return tag;
    }

    static void save(FormedMasterBlockEntity master, CompoundTag route) {
        var recovery = get(master);
        var entry = new CompoundTag();
        locate(entry, "at", at(master));
        entry.putUUID("owner", state(master).getUUID("owner"));
        entry.put("route", route.copy());
        recovery.held.add(entry);
        recovery.setDirty();
    }

    static void restore(FormedMasterBlockEntity master) {
        var recovery = get(master);
        var data = state(master);
        var routes = data.getList("routes", Tag.TAG_COMPOUND);
        for (int i = recovery.held.size() - 1; i >= 0 && routes.size() < VEIL.tier(master); i--) {
            var entry = recovery.held.getCompound(i);
            if (!at(master).equals(location(entry, "at")) || !entry.hasUUID("owner")
                    || !entry.getUUID("owner").equals(data.getUUID("owner"))) continue;
            routes.add(entry.getCompound("route"));
            recovery.held.remove(i);
            recovery.setDirty();
        }
        data.put("routes", routes);
    }
}
