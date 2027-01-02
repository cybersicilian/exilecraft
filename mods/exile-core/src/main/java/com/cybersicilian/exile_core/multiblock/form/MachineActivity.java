package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * A display-only projection for machines whose payload is not a stock batch.
 * Hosts own payment, interlocks and changed(). This view carries no entity
 * identity, absolute address, nested inventory, ownership or continuation.
 * Event cells are relative to the unrotated drawing's controller.
 */
public final class MachineActivity {
    private MachineActivity() {}
    private static final String KEY = "mechanism";
    private static final int LIMIT = 16;
    private static final int LIFETIME = 1200;
    private static final Map<ResourceLocation, Set<String>> PRIVATE = new ConcurrentHashMap<>();

    /** Existing saved fields which must never be copied to nearby clients. */
    public static void serverOnly(ResourceLocation host, String... keys) {
        PRIVATE.put(host, Set.of(keys));
    }

    public static BlockPos local(FormedMachine m, BlockPos world) {
        var p = world.subtract(m.controllerPos());
        for (int i = 0; i < Math.floorMod(m.rotation(), 4); i++)
            p = new BlockPos(p.getZ(), p.getY(), -p.getX());
        return p.immutable();
    }

    private static CompoundTag channel(FormedMachine m) {
        var data = m.data();
        if (!data.contains(KEY, Tag.TAG_COMPOUND)) data.put(KEY, new CompoundTag());
        return data.getCompound(KEY);
    }

    /** Read-only for renderers. Absence of a live reading means unknown. */
    public static CompoundTag state(CompoundTag data) {
        return data.getCompound(KEY).getCompound("state");
    }

    /** Replace the whole sample on change. Never carry readings over a refit. */
    public static boolean sample(FormedMachine m, CompoundTag fields) {
        if (m.level() == null || m.level().isClientSide() || fields.sizeInBytes() > 16384
                || fields.equals(state(m.data()))) return false;
        channel(m).put("state", fields.copy());
        return true;
    }

    public static List<CompoundTag> events(CompoundTag data, long now) {
        var log = data.getCompound(KEY).getList("events", Tag.TAG_COMPOUND);
        if (log.isEmpty()) return List.of();
        var visible = new ArrayList<CompoundTag>();
        for (int i = Math.max(0, log.size() - LIMIT); i < log.size(); i++) {
            var e = log.getCompound(i);
            long age = now - e.getLong("start");
            int ticks = e.getInt("period");
            if (age >= 0 && age < ticks && ticks <= LIFETIME) visible.add(e);
        }
        return List.copyOf(visible);
    }

    /** Give clients only the live events. A chunk reload cannot replay a delivery. */
    static void project(ResourceLocation host, CompoundTag data, long now, boolean network) {
        if (network) PRIVATE.getOrDefault(host, Set.of()).forEach(data::remove);
        if (!data.contains(KEY)) return;
        if (!network) {
            data.remove(KEY);
            return;
        }
        var ledger = data.getCompound(KEY);
        if (!ledger.contains("events")) return;
        var log = new ListTag();
        log.addAll(events(data, now));
        if (log.isEmpty()) ledger.remove("events");
        else ledger.put("events", log);
    }

    /** Use only after a successful, measured operation. Supply world positions
     * here. All item samples are reduced to type and accepted count. */
    public static void emit(FormedMachine m, String type, int ticks, @Nullable BlockPos from,
                            @Nullable BlockPos to, ItemStack item, int count, int slot, long value) {
        if (m.level() != null)
            emitAt(m, type, m.level().getGameTime(), ticks, from, to, null, item, count, slot, value);
    }

    /** A receipt from a separate block can arrive after its actual completion tick. */
    public static void emitAt(FormedMachine m, String type, long start, int ticks, @Nullable BlockPos from,
                              @Nullable BlockPos to, @Nullable BlockPos via, ItemStack item, int count,
                              int slot, long value) {
        if (m.level() == null || m.level().isClientSide() || ticks <= 0 || count < 0) return;
        long now = m.level().getGameTime();
        if (start > now || start <= now - Math.min(ticks, LIFETIME)) return;
        var ledger = channel(m);
        var log = new ListTag();
        log.addAll(events(m.data(), now));
        if (log.size() >= LIMIT) log.remove(0);
        var entry = new CompoundTag();
        long serial = Math.max(now * 1024, ledger.getLong("serial") + 1);
        entry.putLong("serial", serial);
        entry.putString("type", type);
        entry.putLong("start", start);
        entry.putInt("period", Math.min(ticks, LIFETIME));
        if (from != null) entry.putLong("from", local(m, from).asLong());
        if (to != null) entry.putLong("to", local(m, to).asLong());
        if (via != null) entry.putLong("via", local(m, via).asLong());
        if (!item.isEmpty()) entry.putString("item", BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
        entry.putInt("count", count);
        if (slot >= 0) entry.putInt("slot", slot);
        entry.putLong("value", value);
        log.add(entry);
        ledger.putLong("serial", serial);
        ledger.put("events", log);
    }
}
