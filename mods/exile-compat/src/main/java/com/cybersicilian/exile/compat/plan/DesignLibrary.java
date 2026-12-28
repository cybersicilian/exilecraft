package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.plan.BlueprintSharing.Result;
import com.cybersicilian.exile_core.multiblock.BlueprintLabel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;

/** One overworld data file per authenticated UUID. The owner never comes from a packet. */
final class DesignLibrary extends SavedData {
    private static final String LEGACY = "exile_compat:designs";
    private static final Factory<DesignLibrary> FACTORY = new Factory<>(DesignLibrary::new, DesignLibrary::read, null);
    private record Entry(String name, byte[] bytes, BlueprintLabel label) {}
    private final Map<ResourceLocation, Entry> designs = new LinkedHashMap<>();

    private final Map<UUID, BlueprintSharing.Offer> pending = new LinkedHashMap<>();

    static DesignLibrary of(MinecraftServer server, UUID owner) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "exile_blueprints_" + owner);
    }

    static DesignLibrary of(ServerPlayer player) {
        var lib = of(player.server, player.getUUID());
        var owner = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var old = owner.getList(LEGACY, Tag.TAG_COMPOUND);
        // Migrate once, retaining any unresolvable pages for a future pack with the missing blocks.
        for (int i = old.size() - 1; i >= 0; i--) {
            var design = Design.legacy(old.getCompound(i));
            if (design == null) continue;
            if (!lib.contains(design.id())) lib.put(design);
            old.remove(i);
        }
        if (old.isEmpty()) owner.remove(LEGACY);
        return lib;
    }

    boolean contains(ResourceLocation id) { return designs.containsKey(id); }

    String name(ResourceLocation id) {
        Entry entry = designs.get(id);
        return entry == null ? null : entry.name;
    }

    Collection<BlueprintSharing.Offer> inbox() { return pending.values(); }
    BlueprintSharing.Offer find(UUID token) { return pending.get(token); }

    Result offer(BlueprintSharing.Offer offer) {
        int waiting = 0;
        for (var other : pending.values()) {
            if (!other.sender().equals(offer.sender())) continue;
            if (other.design().equals(offer.design())) return Result.ALREADY;
            waiting++;
        }
        // Bound unsolicited mail from one player without limiting saved designs or blocking other senders.
        if (waiting >= 8) return Result.FULL;
        pending.put(offer.token(), offer);
        setDirty();
        return Result.RECEIVED;
    }

    void dismiss(UUID token) {
        if (pending.remove(token) != null) setDirty();
    }

    byte[] bytes(ResourceLocation id) {
        Entry entry = designs.get(id);
        return entry == null ? null : entry.bytes;
    }

    Design get(ResourceLocation id) {
        var data = bytes(id);
        return data == null ? null : DesignData.decode(id, data);
    }

    void put(Design design) {
        put(design, null);
    }

    void put(Design design, ResourceLocation previous) {
        Entry old = designs.get(previous);
        var icon = BuiltInRegistries.ITEM.getKey(design.states().getFirst().getBlock().asItem());
        BlueprintLabel label = old == null ? BlueprintLabel.DEFAULT.withIcon(icon) : old.label;
        designs.put(design.id(), new Entry(design.name(), DesignData.encode(design), label));
        setDirty();
    }

    BlueprintLabel label(ResourceLocation id) {
        var entry = designs.get(id);
        return entry == null ? BlueprintLabel.DEFAULT : entry.label;
    }

    boolean file(ResourceLocation id, BlueprintLabel label) {
        var entry = designs.get(id);
        if (entry == null || BuiltInRegistries.ITEM.get(label.icon()) == Items.AIR) return false;
        if (!entry.label.equals(label)) {
            designs.put(id, new Entry(entry.name, entry.bytes, label));
            setDirty();
        }
        return true;
    }

    void remove(ResourceLocation id) {
        if (designs.remove(id) != null) setDirty();
    }

    List<PlanNetwork.Title> titles() {
        return designs.entrySet().stream().map(e -> new PlanNetwork.Title(e.getKey(), e.getValue().name)).toList().reversed();
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var entries = new ListTag();
        designs.forEach((id, entry) -> {
            var t = new CompoundTag();
            t.putString("Id", id.toString());
            t.putString("Name", entry.name);
            t.putByteArray("Data", entry.bytes);
            t.putString("Folder", entry.label.folder());
            t.putString("Icon", entry.label.icon().toString());
            t.putBoolean("Starred", entry.label.starred());
            entries.add(t);
        });
        root.put("Designs", entries);
        var offers = new ListTag();
        for (var o : pending.values()) {
            var t = new CompoundTag();
            t.putUUID("Token", o.token());
            t.putUUID("Sender", o.sender());
            t.putString("From", o.from());
            t.putString("Design", o.design().toString());
            t.putString("Name", o.name());
            offers.add(t);
        }
        root.put("Offers", offers);
        return root;
    }

    static DesignLibrary read(CompoundTag root, HolderLookup.Provider registries) {
        var lib = new DesignLibrary();
        for (Tag raw : root.getList("Designs", Tag.TAG_COMPOUND)) {
            var t = (CompoundTag) raw;
            var id = ResourceLocation.tryParse(t.getString("Id"));
            if (id == null || !Design.personal(id)) continue;
            var icon = ResourceLocation.tryParse(t.getString("Icon"));
            if (icon == null || BuiltInRegistries.ITEM.get(icon) == Items.AIR) icon = BlueprintLabel.DEFAULT.icon();
            var label = new BlueprintLabel(t.getString("Folder"), icon, t.getBoolean("Starred"));
            lib.designs.put(id, new Entry(t.getString("Name"), t.getByteArray("Data"), label));
        }
        for (Tag raw : root.getList("Offers", Tag.TAG_COMPOUND)) {
            var t = (CompoundTag) raw;
            var id = ResourceLocation.tryParse(t.getString("Design"));
            String from = t.getString("From");
            if (id == null || !t.hasUUID("Token") || !t.hasUUID("Sender") || from.length() > 64) continue;
            UUID token = t.getUUID("Token");
            lib.pending.put(token, new BlueprintSharing.Offer(token, t.getUUID("Sender"), from, id, Design.clean(t.getString("Name"))));
        }
        return lib;
    }
}
