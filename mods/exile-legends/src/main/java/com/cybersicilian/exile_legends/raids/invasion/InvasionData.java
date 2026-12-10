package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile.rules.defence.RaidRole;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** The invasion heralded or under way (one at a time on a server) and when each last ended; saved with the overworld. */
public final class InvasionData extends SavedData {
    private static final String NAME = "exile_legends_invasions";

    /**
     * An invasion announced for the next night, from {@code angle}, with the {@code roles} its herald named (only those
     * march; empty for a herald saved before they were named, which names them when it begins).
     */
    public record Herald(String id, UUID town, long day, double angle, List<RaidRole> roles) {
        public Herald {
            roles = List.copyOf(roles);
        }

        public Herald(String id, UUID town, long day, double angle) {
            this(id, town, day, angle, List.of());
        }
    }

    /** One invader still on the field: its points, the wave it came with, and where it was last seen. */
    public static final class Member {
        public final int points;
        public final int wave;
        public final boolean breacher;
        public long lastPos;

        public Member(int points, int wave, boolean breacher, long lastPos) {
            this.points = points;
            this.wave = wave;
            this.breacher = breacher;
            this.lastPos = lastPos;
        }
    }

    public static final class Active {
        public final UUID runId;
        public final String id;
        public final UUID town;
        public final String dimension;
        public final int centerX, centerY, centerZ;
        /** Where the waves march: the centre, the polluter for an invasion that goes for the smoke, or its machine. */
        public int targetX, targetY, targetZ;
        public final long startDay;
        public final double firstAngle;
        public int wavesSent;
        /** A summoned night's last wave (#1171): set to {@link #wavesSent} when its last toll rings or dawn comes; -1 till then. */
        public int stopAt = -1;
        public int lastWavePoints;
        public long lastWaveTick;
        public int sentPoints;
        public int killedPoints;
        /** Blows struck so far at a {@code "target": "block"} invasion's machine (#1172). */
        public int targetHits;
        public final Map<UUID, Member> alive = new LinkedHashMap<>();
        /** The leader, once its wave is sent (#1166); it stays named after it falls. */
        @Nullable
        public UUID leader;
        /** The roles its herald named: a muster's waves are bought only among these (docs/invasions-and-defense.md). */
        public final List<RaidRole> named = new ArrayList<>();
        /** The side (eighths round from {@link #firstAngle}) the last wave came from: the next comes from another. */
        public int lastSide;
        /** The side a bell rung as a lure draws the next wave to (#1912), or -1. */
        public int lure = -1;

        public Active(UUID runId, String id, UUID town, String dimension, int x, int y, int z, long startDay,
                      double firstAngle) {
            this.runId = runId;
            this.id = id;
            this.town = town;
            this.dimension = dimension;
            this.centerX = x;
            this.centerY = y;
            this.centerZ = z;
            this.targetX = x;
            this.targetY = y;
            this.targetZ = z;
            this.startDay = startDay;
            this.firstAngle = firstAngle;
        }

        /** Points still alive from the last wave sent. */
        public int fieldPoints() {
            int p = 0;
            for (Member m : alive.values()) if (m.wave == wavesSent - 1) p += m.points;
            return p;
        }
    }

    public final Map<String, Long> lastEnded = new HashMap<>();
    @Nullable
    public Herald herald;
    @Nullable
    public Active active;
    public long lastRollDay = -1;

    public static InvasionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(InvasionData::new, InvasionData::load, null), NAME);
    }

    /** Whether an invasion is heralded or under way, so the nightly raid band stays home. */
    public boolean busy() {
        return herald != null || active != null;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag ended = new CompoundTag();
        lastEnded.forEach(ended::putLong);
        tag.put("lastEnded", ended);
        tag.putLong("lastRollDay", lastRollDay);
        if (herald != null) {
            CompoundTag h = new CompoundTag();
            h.putString("id", herald.id());
            h.putUUID("town", herald.town());
            h.putLong("day", herald.day());
            h.putDouble("angle", herald.angle());
            h.putString("roles", roles(herald.roles()));
            tag.put("herald", h);
        }
        if (active != null) {
            Active a = active;
            CompoundTag c = new CompoundTag();
            c.putUUID("run", a.runId);
            c.putString("id", a.id);
            c.putUUID("town", a.town);
            c.putString("dim", a.dimension);
            c.putIntArray("center", new int[]{a.centerX, a.centerY, a.centerZ});
            c.putIntArray("target", new int[]{a.targetX, a.targetY, a.targetZ});
            c.putLong("startDay", a.startDay);
            c.putDouble("firstAngle", a.firstAngle);
            c.putInt("wavesSent", a.wavesSent);
            c.putInt("lastWavePoints", a.lastWavePoints);
            c.putLong("lastWaveTick", a.lastWaveTick);
            c.putInt("sent", a.sentPoints);
            c.putInt("killed", a.killedPoints);
            c.putInt("hits", a.targetHits);
            c.putInt("stopAt", a.stopAt);
            ListTag members = new ListTag();
            a.alive.forEach((u, m) -> {
                CompoundTag mt = new CompoundTag();
                mt.putUUID("u", u);
                mt.putInt("p", m.points);
                mt.putInt("w", m.wave);
                mt.putBoolean("b", m.breacher);
                mt.putLong("at", m.lastPos);
                members.add(mt);
            });
            c.put("alive", members);
            if (a.leader != null) c.putUUID("leader", a.leader);
            c.putString("named", roles(a.named));
            c.putInt("lastSide", a.lastSide);
            c.putInt("lure", a.lure);
            tag.put("active", c);
        }
        return tag;
    }

    private static InvasionData load(CompoundTag tag, HolderLookup.Provider registries) {
        InvasionData d = new InvasionData();
        CompoundTag ended = tag.getCompound("lastEnded");
        for (String k : ended.getAllKeys()) d.lastEnded.put(k, ended.getLong(k));
        d.lastRollDay = tag.contains("lastRollDay") ? tag.getLong("lastRollDay") : -1;
        if (tag.contains("herald")) {
            CompoundTag h = tag.getCompound("herald");
            d.herald = new Herald(h.getString("id"), h.getUUID("town"), h.getLong("day"), h.getDouble("angle"),
                    roles(h.getString("roles")));
        }
        if (tag.contains("active")) {
            CompoundTag c = tag.getCompound("active");
            int[] at = c.getIntArray("center");
            if (at.length == 3) {
                Active a = new Active(c.getUUID("run"), c.getString("id"), c.getUUID("town"), c.getString("dim"),
                        at[0], at[1], at[2], c.getLong("startDay"), c.getDouble("firstAngle"));
                int[] goal = c.getIntArray("target");
                if (goal.length == 3) {
                    a.targetX = goal[0];
                    a.targetY = goal[1];
                    a.targetZ = goal[2];
                }
                a.wavesSent = c.getInt("wavesSent");
                a.lastWavePoints = c.getInt("lastWavePoints");
                a.lastWaveTick = c.getLong("lastWaveTick");
                a.sentPoints = c.getInt("sent");
                a.killedPoints = c.getInt("killed");
                a.targetHits = c.getInt("hits");
                a.stopAt = c.contains("stopAt") ? c.getInt("stopAt") : -1;
                for (Tag t : c.getList("alive", Tag.TAG_COMPOUND)) {
                    CompoundTag mt = (CompoundTag) t;
                    a.alive.put(mt.getUUID("u"), new Member(mt.getInt("p"), mt.getInt("w"), mt.getBoolean("b"),
                            mt.getLong("at")));
                }
                if (c.hasUUID("leader")) a.leader = c.getUUID("leader");
                a.named.addAll(roles(c.getString("named")));
                a.lastSide = c.getInt("lastSide");
                a.lure = c.contains("lure") ? c.getInt("lure") : -1;
                d.active = a;
            }
        }
        return d;
    }

    /** Roles as saved: their ids, comma-separated. */
    static String roles(List<RaidRole> roles) {
        return String.join(",", roles.stream().map(RaidRole::id).toList());
    }

    /** Roles read back; an id this version doesn't know is dropped rather than failing the load. */
    static List<RaidRole> roles(String saved) {
        List<RaidRole> out = new ArrayList<>();
        for (String id : saved.split(",")) {
            if (id.isBlank()) continue;
            try {
                out.add(RaidRole.parse(id));
            } catch (IllegalArgumentException unknown) {
                // a role from a newer or older build: left out
            }
        }
        return out;
    }
}
