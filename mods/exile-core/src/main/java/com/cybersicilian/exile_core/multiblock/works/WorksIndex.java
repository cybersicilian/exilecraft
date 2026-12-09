package com.cybersicilian.exile_core.multiblock.works;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every machine someone owns (#2553), saved with the world: the machine's cell, the character it belongs to
 * ({@link com.cybersicilian.exile_core.character.Characters#id}), and what was last seen of it while its chunk was
 * loaded, so the Works page can still list a machine far away. A machine joins when it is formed or placed
 * ({@link Works#claim}); it leaves when its cell is read loaded and no panel host stands there any more.
 */
public final class WorksIndex extends SavedData {
    public static final String NAME = "exile_core_works";

    /** What was last seen of a machine: its row as a housemate-neutral snapshot, never live. */
    record Seen(Component name, MachinePanel.Kind kind, ItemStack making, float rate, int fitted, int slots) {
        WorksRow row(GlobalPos at, boolean mine) {
            return new WorksRow(at, name, kind, Component.empty(), making, ItemStack.EMPTY, rate, fitted, slots, false, mine);
        }
    }

    private final Map<GlobalPos, UUID> owners = new LinkedHashMap<>();
    private final Map<GlobalPos, Seen> seen = new HashMap<>();

    public static WorksIndex get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(WorksIndex::new, WorksIndex::load, null), NAME);
    }

    /** The machine's owner, if it has one. */
    public Optional<UUID> owner(GlobalPos at) { return Optional.ofNullable(owners.get(at)); }

    /** Makes {@code owner} the machine's owner, whoever had it before. */
    void claim(GlobalPos at, UUID owner) {
        if (owner.equals(owners.put(at, owner))) return;
        setDirty();
    }

    /** Makes {@code owner} the machine's owner when nobody owns it yet. */
    void adopt(GlobalPos at, UUID owner) {
        if (owners.putIfAbsent(at, owner) == null) setDirty();
    }

    void drop(GlobalPos at) {
        if (owners.remove(at) != null | seen.remove(at) != null) setDirty();
    }

    /** Every machine and its owner, in the order they joined. */
    List<Map.Entry<GlobalPos, UUID>> all() { return new ArrayList<>(owners.entrySet()); }

    Optional<Seen> seen(GlobalPos at) { return Optional.ofNullable(seen.get(at)); }

    /** Notes what a live read showed, so the row outlives the chunk unloading. */
    void saw(GlobalPos at, WorksRow row) {
        Seen now = new Seen(row.name(), row.kind(), row.making(), row.rate(), row.fitted(), row.slots());
        Seen before = seen.put(at, now);
        if (before == null || before.kind() != now.kind() || !before.making().is(now.making().getItem())
                || before.fitted() != now.fitted() || !before.name().equals(now.name())) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        ListTag list = new ListTag();
        owners.forEach((at, owner) -> {
            CompoundTag t = new CompoundTag();
            GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, at).result().ifPresent(p -> t.put("at", p));
            t.putUUID("owner", owner);
            Seen s = seen.get(at);
            if (s != null) {
                ComponentSerialization.CODEC.encodeStart(ops, s.name()).result().ifPresent(n -> t.put("name", n));
                t.putString("kind", s.kind().name());
                t.putString("making", BuiltInRegistries.ITEM.getKey(s.making().getItem()).toString());
                t.putFloat("rate", s.rate());
                t.putInt("fitted", s.fitted());
                t.putInt("slots", s.slots());
            }
            list.add(t);
        });
        tag.put("machines", list);
        return tag;
    }

    private static WorksIndex load(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        WorksIndex index = new WorksIndex();
        for (Tag e : tag.getList("machines", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            if (!t.contains("at")) continue;
            Optional<GlobalPos> at = GlobalPos.CODEC.parse(NbtOps.INSTANCE, t.get("at")).result();
            if (at.isEmpty() || !t.hasUUID("owner")) continue;
            index.owners.put(at.get(), t.getUUID("owner"));
            if (!t.contains("name")) continue;
            Component name = ComponentSerialization.CODEC.parse(ops, t.get("name")).result().orElse(Component.empty());
            MachinePanel.Kind kind;
            try {
                kind = MachinePanel.Kind.valueOf(t.getString("kind"));
            } catch (IllegalArgumentException ex) {
                kind = MachinePanel.Kind.IDLE;
            }
            ResourceLocation item = ResourceLocation.tryParse(t.getString("making"));
            ItemStack making = item == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(item));
            if (making.is(Items.AIR)) making = ItemStack.EMPTY;
            index.seen.put(at.get(), new Seen(name, kind, making, t.getFloat("rate"), t.getInt("fitted"), t.getInt("slots")));
        }
        return index;
    }
}
