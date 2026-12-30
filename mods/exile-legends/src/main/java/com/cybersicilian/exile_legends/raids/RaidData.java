package com.cybersicilian.exile_legends.raids;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Raid leaders and their memories, and the raid under way; saved with the overworld. */
public final class RaidData extends SavedData {
    private static final String NAME = "exile_legends_raids";

    /** The one raid under way on the server. */
    public static final class Active {
        public final UUID id;
        public final UUID leader;
        public final UUID town;
        public final String dimension;
        public final int centerX, centerY, centerZ;
        /** Where the band marches: the centre, or the polluter for a force that goes for the smoke. */
        public int targetX, targetY, targetZ;
        public final List<UUID> band = new ArrayList<>();
        public int bandTotal;
        public int bandDead;
        public long startDay;
        /** The bearing (radians, 0 east) the band mustered on, for the Command Post's survey; NaN when unknown. */
        public double musterAngle = Double.NaN;
        /** The roles the band brought (ids), for the post's prep list (#1946). */
        public final List<String> roles = new ArrayList<>();

        public Active(UUID id, UUID leader, UUID town, String dimension, int x, int y, int z) {
            this.id = id;
            this.leader = leader;
            this.town = town;
            this.dimension = dimension;
            this.centerX = x;
            this.centerY = y;
            this.centerZ = z;
            this.targetX = x;
            this.targetY = y;
            this.targetZ = z;
        }
    }

    public final Map<UUID, RaidLeader> leaders = new LinkedHashMap<>();
    /** Leader id to the entity standing in for it now (raiding, or at its lair). */
    public final Map<UUID, UUID> leaderEntities = new HashMap<>();
    @Nullable
    public Active active;
    record Approach(UUID town, long muster, long due) {
        boolean ready(long now) { return now >= due; }
    }
    @Nullable Approach approach;
    public boolean busy() { return active != null || approach != null; }
    public long lastRollDay = -1;

    public static RaidData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(RaidData::new, RaidData::load, null), NAME);
    }

    public Optional<RaidLeader> escapedFrom(UUID town) {
        return leaders.values().stream().filter(l -> l.town.equals(town) && l.status == RaidLeader.Status.ESCAPED).findFirst();
    }

    private static CompoundTag write(RaidLeader.Sighting s) {
        var tag = new CompoundTag();
        tag.putString("dimension", s.dimension());
        tag.putInt("x", s.x()); tag.putInt("y", s.y()); tag.putInt("z", s.z());
        tag.putLong("day", s.day());
        return tag;
    }

    private static RaidLeader.Sighting readSighting(CompoundTag tag) {
        return new RaidLeader.Sighting(tag.getString("dimension"), tag.getInt("x"), tag.getInt("y"),
                tag.getInt("z"), tag.getLong("day"));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (RaidLeader l : leaders.values()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", l.id);
            c.putString("name", l.name);
            c.putUUID("town", l.town);
            c.putString("townName", l.townName);
            c.putString("status", l.status.name());
            c.putString("trick", l.trick.id());
            c.putInt("raids", l.raidsLed);
            c.putString("force", l.force);
            c.putBoolean("hasLair", l.hasLair);
            c.putBoolean("lairBuilt", l.lairBuilt);
            c.putBoolean("deserted",l.deserted);
            c.putInt("lairX", l.lairX);
            c.putInt("lairZ", l.lairZ);
            if (l.lastSeen != null) c.put("seen", write(l.lastSeen));
            var reports = new ListTag();
            l.reports.forEach((town, at) -> {
                var sighting = write(at);
                sighting.putUUID("town", town);
                reports.add(sighting);
            });
            c.put("reports", reports);
            CompoundTag losses = new CompoundTag();
            l.losses.forEach((k, v) -> losses.putInt(k.name(), v));
            c.put("losses", losses);
            UUID e = leaderEntities.get(l.id);
            if (e != null) c.putUUID("entity", e);
            list.add(c);
        }
        tag.put("leaders", list);
        tag.putLong("lastRollDay", lastRollDay);
        if (approach != null) {
            tag.putUUID("warned", approach.town());
            tag.putLong("muster", approach.muster());
            tag.putLong("due", approach.due());
        }
        if (active != null) {
            CompoundTag a = new CompoundTag();
            a.putUUID("id", active.id);
            a.putUUID("leader", active.leader);
            a.putUUID("town", active.town);
            a.putString("dim", active.dimension);
            a.putIntArray("center", new int[] {active.centerX, active.centerY, active.centerZ});
            a.putIntArray("target", new int[] {active.targetX, active.targetY, active.targetZ});
            a.putInt("total", active.bandTotal);
            a.putInt("dead", active.bandDead);
            a.putLong("start", active.startDay);
            if (!Double.isNaN(active.musterAngle)) a.putDouble("muster_angle", active.musterAngle);
            if (!active.roles.isEmpty()) a.putString("roles", String.join(",", active.roles));
            ListTag band = new ListTag();
            for (UUID u : active.band) {
                CompoundTag b = new CompoundTag();
                b.putUUID("u", u);
                band.add(b);
            }
            a.put("band", band);
            tag.put("active", a);
        }
        return tag;
    }

    private static RaidData load(CompoundTag tag, HolderLookup.Provider registries) {
        RaidData d = new RaidData();
        for (Tag raw : tag.getList("leaders", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) raw;
            RaidLeader l = new RaidLeader(c.getUUID("id"), c.getString("name"), c.getUUID("town"), c.getString("townName"));
            try {
                l.status = RaidLeader.Status.valueOf(c.getString("status"));
            } catch (IllegalArgumentException e) {
                l.status = RaidLeader.Status.ESCAPED;
            }
            l.trick = Trick.byId(c.getString("trick"));
            l.raidsLed = c.getInt("raids");
            l.force = c.getString("force");
            l.hasLair = c.getBoolean("hasLair");
            l.lairBuilt = c.getBoolean("lairBuilt");
            l.deserted=c.getBoolean("deserted");
            l.lairX = c.getInt("lairX");
            l.lairZ = c.getInt("lairZ");
            if (c.contains("seen")) l.lastSeen = readSighting(c.getCompound("seen"));
            for (Tag record : c.getList("reports", Tag.TAG_COMPOUND)) {
                var sighting = (CompoundTag) record;
                if (sighting.hasUUID("town")) l.reports.put(sighting.getUUID("town"), readSighting(sighting));
            }
            CompoundTag losses = c.getCompound("losses");
            for (String k : losses.getAllKeys()) {
                try {
                    l.losses.put(DeathCause.valueOf(k), losses.getInt(k));
                } catch (IllegalArgumentException ignored) {
                    // a cause from a newer version
                }
            }
            if (c.hasUUID("entity")) d.leaderEntities.put(l.id, c.getUUID("entity"));
            d.leaders.put(l.id, l);
        }
        d.lastRollDay = tag.contains("lastRollDay") ? tag.getLong("lastRollDay") : -1;
        if (tag.hasUUID("warned") && tag.contains("muster") && tag.contains("due") && !tag.contains("active"))
            d.approach = new Approach(tag.getUUID("warned"), tag.getLong("muster"), tag.getLong("due"));
        if (tag.contains("active")) {
            CompoundTag a = tag.getCompound("active");
            int[] c = a.getIntArray("center");
            if (c.length != 3) c = new int[3];
            Active act = new Active(a.getUUID("id"), a.getUUID("leader"), a.getUUID("town"), a.getString("dim"), c[0], c[1], c[2]);
            int[] t = a.getIntArray("target");
            if (t.length == 3) {
                act.targetX = t[0];
                act.targetY = t[1];
                act.targetZ = t[2];
            }
            act.bandTotal = a.getInt("total");
            act.bandDead = a.getInt("dead");
            act.startDay = a.getLong("start");
            act.musterAngle = a.contains("muster_angle") ? a.getDouble("muster_angle") : Double.NaN;
            if (a.contains("roles")) for (String r : a.getString("roles").split(",")) if (!r.isEmpty()) act.roles.add(r);
            for (Tag b : a.getList("band", Tag.TAG_COMPOUND)) act.band.add(((CompoundTag) b).getUUID("u"));
            d.active = act;
        }
        return d;
    }
}
