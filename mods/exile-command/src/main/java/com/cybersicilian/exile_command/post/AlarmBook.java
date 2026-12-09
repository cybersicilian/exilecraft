package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.command.GuardPosts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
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
import net.minecraft.world.phys.AABB;

/**
 * Each town's alarm (#1922), saved with the dimension: its state, whether a herald's word stands, the rally flag, the
 * bell its guards muster at, its guard posts and their beats (#1923), and every alarm bell standing in the dimension (so a guard who sees an invader finds the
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
        /** Guard posts the commander set, in the order set (#1923). */
        final List<GuardPosts.Post> posts = new ArrayList<>();
        /** Derived search bounds. Post and beat edits clear it in Posts.changed. */
        @Nullable AABB postSpread;
        /** Who stands which post, as {@link Posts} last worked it out. Not saved: worked out again as guards are seen. */
        Map<Integer, UUID> held = Map.of();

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

        public List<GuardPosts.Post> posts() {
            return Collections.unmodifiableList(posts);
        }

        /** Post index to the guard on it. */
        public Map<Integer, UUID> held() {
            return held;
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
            if (!e.posts.isEmpty()) c.put("posts", savePosts(e.posts));
            list.add(c);
        });
        tag.put("towns", list);
        tag.put("bells", new LongArrayTag(bells.stream().mapToLong(Long::longValue).toArray()));
        return tag;
    }

    private static ListTag savePosts(List<GuardPosts.Post> posts) {
        ListTag out = new ListTag();
        for (GuardPosts.Post p : posts) {
            CompoundTag pc = new CompoundTag();
            pc.putLong("at", Posts.pos(p.at()).asLong());
            pc.put("beat", new LongArrayTag(p.beat().stream().mapToLong(s -> Posts.pos(s).asLong()).toArray()));
            out.add(pc);
        }
        return out;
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
            for (Tag p : c.getList("posts", Tag.TAG_COMPOUND)) {
                if (e.posts.size() >= GuardPosts.MAX_POSTS) break;
                CompoundTag pc = (CompoundTag) p;
                List<GuardPosts.Spot> beat = new ArrayList<>();
                for (long s : pc.getLongArray("beat")) beat.add(Posts.spot(BlockPos.of(s)));
                e.posts.add(new GuardPosts.Post(Posts.spot(BlockPos.of(pc.getLong("at"))), beat));
            }
        }
        for (long p : tag.getLongArray("bells")) b.bells.add(p);
        return b;
    }
}
