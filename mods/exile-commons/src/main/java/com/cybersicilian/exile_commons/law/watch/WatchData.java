package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.crime.WatchRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What the watch keeps through a restart (docs/crime/watch.md): sentences being served, by character id; the guards
 * each character has bribed (Bribery's On the Payroll); and towns whose watch stood down for someone after a threat or
 * a lie. Short-lived things (a stop under way, a hunt) are {@link Watch}'s and are not saved.
 */
public final class WatchData extends SavedData {
    private static final String NAME = "exile_commons_watch";

    /** One sentence: the cell, how long it is and how much is served. Served time counts only while online in the cell. */
    public static final class Sentence {
        public final UUID town;
        public final String dimension;
        /** Where the prisoner is put: a free floor spot inside. */
        public final BlockPos inside;
        /** The cell's open blocks, as a box. */
        public final BlockPos min, max;
        /** Its doors' lower halves, each locked for the sentence. */
        public final List<BlockPos> doors;
        public final int seconds;
        /** The heat being served, for the escape heat. */
        public final int heat;
        /**
         * The town whose guards keep the cell and whose lock is on it: the arresting town, or for a dungeon the court's
         * seat (docs/crime/realm.md). {@link #court}: the court whose dungeon it is, or null for a town cell.
         */
        public UUID keeper;
        @org.jetbrains.annotations.Nullable public UUID court;
        long servedTicks;
        /** Doing Time's Cellmate has told this sentence's rumour, including after a restart. */
        boolean cellmateTold;
        /** The day a Tunnel last took a wall block, or -1. */
        long tunnelDay = -1;
        /** Doing Time's Shiv: this sentence's blade is out of the bed frame. Not saved (a restart may give one more). */
        boolean shivMade;
        /**
         * Escape Artist: the day the sentence was first counted, and the day the lock last gave, or -1. Not saved: a
         * restart starts the night again.
         */
        long sinceDay = -1, slipDay = -1;

        Sentence(UUID town, String dimension, BlockPos inside, BlockPos min, BlockPos max, List<BlockPos> doors,
                 int seconds, int heat) {
            this.town = town;
            this.dimension = dimension;
            this.inside = inside.immutable();
            this.min = min.immutable();
            this.max = max.immutable();
            this.doors = List.copyOf(doors);
            this.seconds = seconds;
            this.heat = heat;
            this.keeper = town;
        }

        /** Whether this is a court's dungeon rather than the town's own cell. */
        public boolean dungeon() {
            return court != null;
        }

        public long servedTicks() { return servedTicks; }

        public int secondsLeft() { return WatchRules.secondsLeft(seconds, servedTicks); }

        /** Recheck the active body, including while a previously opened dialogue is on screen. */
        public boolean holds(ServerPlayer player) {
            return player.isAlive() && dimension.equals(player.level().dimension().location().toString())
                    && holds(player.blockPosition());
        }

        /** Whether {@code pos} is in the cell, its walls and doorway included. */
        public boolean holds(BlockPos pos) {
            return pos.getX() >= min.getX() - 1 && pos.getX() <= max.getX() + 1 && pos.getY() >= min.getY() - 1
                    && pos.getY() <= max.getY() + 1 && pos.getZ() >= min.getZ() - 1 && pos.getZ() <= max.getZ() + 1;
        }

        /** Whether {@code pos} is one of the cell's walls, floor, ceiling or doors: in reach of {@link #holds}, not inside. */
        public boolean wall(BlockPos pos) {
            boolean inside = pos.getX() >= min.getX() && pos.getX() <= max.getX() && pos.getY() >= min.getY()
                    && pos.getY() <= max.getY() && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
            return holds(pos) && !inside;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("town", town);
            t.putString("dim", dimension);
            t.putLong("inside", inside.asLong());
            t.putLong("min", min.asLong());
            t.putLong("max", max.asLong());
            ListTag d = new ListTag();
            doors.forEach(p -> d.add(LongTag.valueOf(p.asLong())));
            t.put("doors", d);
            t.putInt("seconds", seconds);
            t.putInt("heat", heat);
            t.putLong("served", servedTicks);
            if (cellmateTold) t.putBoolean("cellmateTold", true);
            t.putLong("tunnel", tunnelDay);
            t.putUUID("keeper", keeper);
            if (court != null) t.putUUID("court", court);
            return t;
        }

        static Sentence load(CompoundTag t) {
            List<BlockPos> doors = new ArrayList<>();
            for (Tag d : t.getList("doors", Tag.TAG_LONG)) doors.add(BlockPos.of(((LongTag) d).getAsLong()));
            Sentence s = new Sentence(t.getUUID("town"), t.getString("dim"), BlockPos.of(t.getLong("inside")),
                    BlockPos.of(t.getLong("min")), BlockPos.of(t.getLong("max")), doors, t.getInt("seconds"), t.getInt("heat"));
            s.servedTicks = t.getLong("served");
            s.cellmateTold = t.getBoolean("cellmateTold");
            s.tunnelDay = t.getLong("tunnel");
            if (t.hasUUID("keeper")) s.keeper = t.getUUID("keeper");
            if (t.hasUUID("court")) s.court = t.getUUID("court");
            return s;
        }
    }

    /** How often one character has bribed one guard, and the day of the last. */
    record Bribes(int count, long lastDay) {}

    private final Map<UUID, Sentence> sentences = new HashMap<>();
    /** By {@link #key}(guard, character). */
    private final Map<String, Bribes> bribes = new HashMap<>();
    /** By {@link #key}(town, character): the game time the town's watch looks away until. */
    private final Map<String, Long> standDown = new HashMap<>();
    /** Each seat town's dungeon, once dug (docs/crime/realm.md): its box, a floor spot and its doors, as a cell's. */
    private final Map<UUID, CompoundTag> dungeons = new HashMap<>();

    public static WatchData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(WatchData::new, WatchData::load, null), NAME);
    }

    static String key(UUID a, UUID b) {
        return a + "|" + b;
    }

    public Optional<Sentence> sentence(UUID character) {
        return Optional.ofNullable(sentences.get(character));
    }

    /** Every sentence being served, by character id. */
    Map<UUID, Sentence> sentences() {
        return sentences;
    }

    void jail(UUID character, Sentence s) {
        sentences.put(character, s);
        setDirty();
    }

    Optional<Sentence> free(UUID character) {
        Sentence s = sentences.remove(character);
        if (s != null) setDirty();
        return Optional.ofNullable(s);
    }

    /** A bribe {@code character} paid {@code guard} on {@code day}. */
    void bribed(UUID guard, UUID character, long day) {
        bribes.merge(key(guard, character), new Bribes(1, day), (a, b) -> new Bribes(a.count + 1, day));
        setDirty();
    }

    /** Whether {@code guard} looks away from {@code character} today: bribed often enough, lately enough. */
    boolean paidThisWeek(UUID guard, UUID character, long today) {
        Bribes b = bribes.get(key(guard, character));
        return b != null && today >= b.lastDay && today - b.lastDay < WatchRules.PAYROLL_DAYS;
    }

    boolean onPayroll(UUID guard, UUID character, long today) {
        Bribes b = bribes.get(key(guard, character));
        return b != null && WatchRules.onPayroll(b.count, b.lastDay, today);
    }

    /** Whether {@code character} bribed any guard of {@code town} within {@link WatchRules#PAYROLL_DAYS} of {@code today}. */
    boolean paidGuardOf(com.cybersicilian.exile_commons.world.SettlementData.Town town, UUID character, long today) {
        String tail = "|" + character;
        for (Map.Entry<String, Bribes> e : bribes.entrySet()) {
            if (!e.getKey().endsWith(tail) || today - e.getValue().lastDay >= WatchRules.PAYROLL_DAYS) continue;
            try {
                UUID guard = UUID.fromString(e.getKey().substring(0, e.getKey().length() - tail.length()));
                if (town.settlement.person(guard).isPresent()) return true;
            } catch (IllegalArgumentException ignored) {
                // not a guard's key
            }
        }
        return false;
    }

    void standDown(UUID town, UUID character, long until) {
        standDown.put(key(town, character), until);
        setDirty();
    }

    boolean standingDown(UUID town, UUID character, long now) {
        Long until = standDown.get(key(town, character));
        return until != null && now < until;
    }

    Optional<Cells.Cell> dungeon(UUID seat) {
        CompoundTag t = dungeons.get(seat);
        if (t == null) return Optional.empty();
        List<BlockPos> doors = new ArrayList<>();
        for (Tag d : t.getList("doors", Tag.TAG_LONG)) doors.add(BlockPos.of(((LongTag) d).getAsLong()));
        return Optional.of(new Cells.Cell(com.cybersicilian.exile_commons.room.RoomType.CELL, BlockPos.of(t.getLong("inside")),
                BlockPos.of(t.getLong("min")), BlockPos.of(t.getLong("max")), doors));
    }

    void dungeon(UUID seat, Cells.Cell c) {
        CompoundTag t = new CompoundTag();
        t.putLong("inside", c.inside().asLong());
        t.putLong("min", c.min().asLong());
        t.putLong("max", c.max().asLong());
        ListTag d = new ListTag();
        c.doors().forEach(p -> d.add(LongTag.valueOf(p.asLong())));
        t.put("doors", d);
        dungeons.put(seat, t);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag s = new CompoundTag();
        sentences.forEach((who, sentence) -> s.put(who.toString(), sentence.save()));
        tag.put("sentences", s);
        CompoundTag b = new CompoundTag();
        bribes.forEach((k, v) -> {
            CompoundTag one = new CompoundTag();
            one.putInt("count", v.count);
            one.putLong("day", v.lastDay);
            b.put(k, one);
        });
        tag.put("bribes", b);
        CompoundTag d = new CompoundTag();
        standDown.forEach(d::putLong);
        tag.put("stand_down", d);
        CompoundTag dg = new CompoundTag();
        dungeons.forEach((seat, t) -> dg.put(seat.toString(), t));
        tag.put("dungeons", dg);
        return tag;
    }

    private static WatchData load(CompoundTag tag, HolderLookup.Provider registries) {
        WatchData data = new WatchData();
        CompoundTag s = tag.getCompound("sentences");
        for (String k : s.getAllKeys()) data.sentences.put(UUID.fromString(k), Sentence.load(s.getCompound(k)));
        CompoundTag b = tag.getCompound("bribes");
        for (String k : b.getAllKeys()) {
            CompoundTag one = b.getCompound(k);
            data.bribes.put(k, new Bribes(one.getInt("count"), one.getLong("day")));
        }
        CompoundTag d = tag.getCompound("stand_down");
        for (String k : d.getAllKeys()) data.standDown.put(k, d.getLong(k));
        CompoundTag dg = tag.getCompound("dungeons");
        for (String k : dg.getAllKeys()) data.dungeons.put(UUID.fromString(k), dg.getCompound(k));
        return data;
    }
}
