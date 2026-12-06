package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.command.Alarm;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Each town's alarm (#1922), saved with the dimension: its state, whether a herald's word stands, the rally flag, the
 * bell its guards muster at, and every alarm bell standing in the dimension (so a guard who sees an invader finds the
 * nearest one without scanning). Keyed by the town ({@code SquadTowns.key}), as the squads are.
 */
public final class AlarmBook extends SavedData {
    private static final String NAME = "exile_command_alarms";

    /** One town's alarm. */
    public static final class Entry {
        Alarm.State state = Alarm.State.PEACE;
        boolean heralded;
        @Nullable BlockPos rally;
        @Nullable BlockPos muster;
        /** Game time a hostile was last seen in the town during a battle; calm counts from it. */
        long lastHostile;
        /** The town's last battle, as {@link Battles} tallied it. */
        @Nullable Battles.Report last;

        public Alarm.State state() {
            return state;
        }

        public boolean heralded() {
            return heralded;
        }

        public Optional<BlockPos> rally() {
            return Optional.ofNullable(rally);
        }

        /** The bell that last rang, where the guards hold in battle. */
        public Optional<BlockPos> muster() {
            return Optional.ofNullable(muster);
        }

        public Optional<Battles.Report> last() {
            return Optional.ofNullable(last);
        }
    }

    private final Map<UUID, Entry> towns = new HashMap<>();
    private final Set<Long> bells = new LinkedHashSet<>();

    public static AlarmBook get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(AlarmBook::new, AlarmBook::load, null), NAME);
    }

    /** The town's entry, made at peace on first use. */
    Entry entry(UUID town) {
        return towns.computeIfAbsent(town, k -> new Entry());
    }

    /** True while every town is at peace: units skip the alarm altogether. */
    boolean quiet() {
        for (Entry e : towns.values()) if (e.state != Alarm.State.PEACE || e.heralded) return false;
        return true;
    }

    public Optional<Entry> find(UUID town) {
        return Optional.ofNullable(towns.get(town));
    }

    Map<UUID, Entry> towns() {
        return towns;
    }

    /** Records an alarm bell set ({@code standing}) or taken down. */
    void bell(BlockPos pos, boolean standing) {
        if (standing ? bells.add(pos.asLong()) : bells.remove(pos.asLong())) setDirty();
    }

    Set<Long> bells() {
        return Collections.unmodifiableSet(bells);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        towns.forEach((id, e) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("town", id);
            c.putString("state", e.state.name());
            c.putBoolean("heralded", e.heralded);
            if (e.rally != null) c.putLong("rally", e.rally.asLong());
            if (e.muster != null) c.putLong("muster", e.muster.asLong());
            if (e.last != null) c.put("last", e.last.save());
            list.add(c);
        });
        tag.put("towns", list);
        tag.put("bells", new LongArrayTag(bells.stream().mapToLong(Long::longValue).toArray()));
        return tag;
    }

    private static AlarmBook load(CompoundTag tag, HolderLookup.Provider registries) {
        AlarmBook b = new AlarmBook();
        for (Tag t : tag.getList("towns", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Entry e = b.entry(c.getUUID("town"));
            try {
                e.state = Alarm.State.valueOf(c.getString("state"));
            } catch (IllegalArgumentException x) {
                e.state = Alarm.State.PEACE;
            }
            e.heralded = c.getBoolean("heralded");
            if (c.contains("rally")) e.rally = BlockPos.of(c.getLong("rally"));
            if (c.contains("muster")) e.muster = BlockPos.of(c.getLong("muster"));
            if (c.contains("last")) e.last = Battles.Report.load(c.getCompound("last"));
        }
        for (long p : tag.getLongArray("bells")) b.bells.add(p);
        return b;
    }
}
