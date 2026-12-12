package com.hbm.ntm.nuke;

import com.hbm.ntm.api.StrikeGuard;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The crater queue (docs/plans/hbm-port.md § 2.2, "Performance limits"; #2527): one crater in progress per dimension,
 * a second detonation waits its turn, and the work runs on the server thread inside {@link #BUDGET_NANOS} a tick. The
 * queue is saved with the level with each crater's phase and cursor, so a restart picks a crater up where it was past
 * the carve, and retraces it from the start before that (what is already gone is air and costs nothing; #3401).
 */
public final class Craters {
    /** Server-thread time a tick the crater may take (5 ms). */
    public static final long BUDGET_NANOS = 5_000_000L;
    private static final Map<ServerLevel, ArrayDeque<Crater>> QUEUES = new WeakHashMap<>();

    private Craters() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level) tick(level);
        });
    }

    /**
     * Sets off a {@code kind} crater at {@code centre} for {@code owner}; false (and nothing happens) where the guard
     * forbids it. {@code radius} 0 takes the device's own.
     */
    public static boolean detonate(ServerLevel level, BlockPos centre, NukeKind kind, @Nullable UUID owner, int radius) {
        StrikeGuard guard = StrikeGuard.get();
        if (guard.forbids(level, centre)) return false;
        Crater c = new Crater(centre, kind, owner, radius > 0 ? radius : kind.radius);
        queue(level).add(c);
        Saved.of(level).setDirty();
        guard.struck(level, centre, owner, kind.id());
        return true;
    }

    /** Whether any crater is still in progress or waiting in {@code level}. */
    public static boolean busy(ServerLevel level) {
        ArrayDeque<Crater> q = QUEUES.get(level);
        return q != null && !q.isEmpty();
    }

    private static ArrayDeque<Crater> queue(ServerLevel level) {
        ArrayDeque<Crater> q = QUEUES.get(level);
        if (q == null) {
            q = new ArrayDeque<>();
            QUEUES.put(level, q);
            Saved.of(level);   // loads what a restart left
        }
        return q;
    }

    static void tick(ServerLevel level) {
        ArrayDeque<Crater> q = queue(level);   // the first tick loads what a restart left
        if (q.isEmpty()) return;
        Crater head = q.peek();
        Crater.Phase was = head.phase();
        if (head.work(level, System.nanoTime() + BUDGET_NANOS)) {
            q.poll();
            Saved.of(level).setDirty();
        } else if (head.phase() != was || head.phase().ordinal() > Crater.Phase.CARVE.ordinal()) {
            Saved.of(level).setDirty();   // the resume cursor moved (#3401)
        }
    }

    /** The queue as the level saves it. */
    static final class Saved extends SavedData {
        private static final String NAME = "hbm_craters";
        private final ServerLevel level;

        private Saved(ServerLevel level) { this.level = level; }

        static Saved of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(() -> new Saved(level),
                    (tag, registries) -> load(level, tag), null), NAME);
        }

        private static Saved load(ServerLevel level, CompoundTag tag) {
            ArrayDeque<Crater> q = QUEUES.computeIfAbsent(level, l -> new ArrayDeque<>());
            for (Tag t : tag.getList("craters", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                UUID owner = c.hasUUID("owner") ? c.getUUID("owner") : null;
                Crater.Phase at = Crater.Phase.RAYS;
                try {
                    if (c.contains("phase")) at = Crater.Phase.valueOf(c.getString("phase"));
                } catch (IllegalArgumentException old) { /* an unknown phase retraces */ }
                q.add(new Crater(BlockPos.of(c.getLong("centre")), NukeKind.byId(c.getString("kind")), owner, c.getInt("radius"),
                        at, c.getInt("cursor")));
            }
            return new Saved(level);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            ArrayDeque<Crater> q = QUEUES.get(level);
            if (q != null) {
                for (Crater c : q) {
                    CompoundTag e = new CompoundTag();
                    e.putLong("centre", c.centre.asLong());
                    e.putString("kind", c.kind.id());
                    e.putInt("radius", c.radius);
                    if (c.owner != null) e.putUUID("owner", c.owner);
                    e.putString("phase", c.phase().name());
                    e.putInt("cursor", c.cursor());
                    list.add(e);
                }
            }
            tag.put("craters", list);
            return tag;
        }
    }
}
