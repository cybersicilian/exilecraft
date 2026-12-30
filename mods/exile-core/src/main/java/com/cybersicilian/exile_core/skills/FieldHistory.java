package com.cybersicilian.exile_core.skills;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.common.NeoForge;
import static com.cybersicilian.exile_core.skills.PerkAction.label;

/** Per-dimension evidence survives save and quit. Keep the newest records first and cap disk use. */
final class FieldHistory extends SavedData {
    final Deque<FeatTrails.Print> tracks = new ArrayDeque<>();
    final Deque<FeatLight.Death> dead = new ArrayDeque<>();
    private final Map<Long, String> ashes = new LinkedHashMap<>();
    private final Map<Long, Long> rain = new LinkedHashMap<>();
    static FieldHistory get(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(
                new Factory<>(FieldHistory::new, FieldHistory::load, null), "exile_field_history");
    }
    static void init() {
        NeoForge.EVENT_BUS.addListener((EntityLeaveLevelEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel l) || !(e.getEntity() instanceof ItemEntity item)
                    || item.getRemovalReason() != net.minecraft.world.entity.Entity.RemovalReason.KILLED
                            && item.getRemovalReason() != net.minecraft.world.entity.Entity.RemovalReason.DISCARDED
                    || !item.isOnFire() || item.getItem().isEmpty())
                return;
            var pos = item.blockPosition();
            if (!l.hasChunkAt(pos))
                return;
            for (var b : List.of(pos, pos.below())) {
                var s = l.getBlockState(b);
                if (!s.is(BlockTags.FIRE) && !s.is(Blocks.LAVA) && !FeatKit.hearth(s))
                    continue;
                var h = get(l);
                h.remember(h.ashes, b.asLong(), label(item.getItem()));
                break;
            }
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent e) -> {
            if (e.getLevel() instanceof ServerLevel l
                    && (FeatKit.hearth(e.getState()) || e.getState().is(BlockTags.FIRE))) {
                var h = get(l);
                if (h.ashes.remove(e.getPos().asLong()) != null)
                    h.setDirty();
            }
        });
    }
    String ash(BlockPos pos) {
        return ashes.getOrDefault(pos.asLong(), "No remains");
    }
    private <T> void remember(Map<Long, T> map, long key, T value) {
        map.remove(key);
        if (map.size() >= 1024)
            map.remove(map.keySet().iterator().next());
        map.put(key, value);
        setDirty();
    }
    void wet(BlockPos pos, long now) {
        remember(rain, net.minecraft.world.level.ChunkPos.asLong(pos), now);
    }
    String rainAt(BlockPos pos, long now) {
        Long when = rain.get(net.minecraft.world.level.ChunkPos.asLong(pos));
        return when == null ? "No recorded rainfall" : Math.max(0, now - when) / 1000 + " h";
    }
    static FieldHistory load(CompoundTag n, HolderLookup.Provider reg) {
        var h = new FieldHistory();
        for (var entry : n.getList("records", Tag.TAG_COMPOUND)) {
            var t = (CompoundTag) entry;
            long key = t.getLong("pos"), time = t.getLong("time");
            String name = t.getString("name");
            switch (t.getString("kind")) {
                case "death" -> h.dead.addLast(new FeatLight.Death(BlockPos.of(key), time, name));
                case "track" ->
                    h.tracks.addLast(new FeatTrails.Print(BlockPos.of(key), name, t.getString("meal"), time,
                            t.getLong("hour"), t.getBoolean("web"), t.getLong("ate"),
                            t.getString("species"), t.getString("animal")));
                case "ash" -> h.ashes.put(key, name);
                case "rain" -> h.rain.put(key, time);
            }
        }
        return h;
    }
    private CompoundTag row(ListTag list, String kind, long key, long time, String name) {
        var t = new CompoundTag();
        t.putString("kind", kind);
        t.putLong("pos", key);
        t.putLong("time", time);
        t.putString("name", name);
        list.add(t);
        return t;
    }
    @Override
    public CompoundTag save(CompoundTag n, HolderLookup.Provider reg) {
        var list = new ListTag();
        for (var d : dead) row(list, "death", d.at().asLong(), d.until(), d.what());
        for (var v : tracks) {
            var t = row(list, "track", v.pos().asLong(), v.time(), v.name());
            t.putString("meal", v.meal());
            t.putLong("ate", v.ate());
            t.putLong("hour", v.hour());
            if (!v.animal().isEmpty()) {
                t.putString("animal",v.animal());
                t.putString("species",v.species());
            }
            t.putBoolean("web", v.web());
        }
        ashes.forEach((pos, what) -> row(list, "ash", pos, 0, what));
        rain.forEach((pos, time) -> row(list, "rain", pos, time, ""));
        n.put("records", list);
        return n;
    }
}
