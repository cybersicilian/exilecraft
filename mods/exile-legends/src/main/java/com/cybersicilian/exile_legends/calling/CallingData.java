package com.cybersicilian.exile_legends.calling;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Every calling, open and recently closed, saved with the overworld. */
public final class CallingData extends SavedData {
    private static final String NAME = "exile_legends_callings";

    public final List<Calling> callings = new ArrayList<>();
    public long lastDay = -1;
    /** Makers grieving a failed calling: person id to the settlement day the grief ends (#172). */
    public final Map<UUID, Long> griefUntil = new HashMap<>();

    public static CallingData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CallingData::new, CallingData::load, null), NAME);
    }

    public List<Calling> open() {
        return callings.stream().filter(c -> c.status == Calling.Status.OPEN).toList();
    }

    public Optional<Calling> atStation(String dimension, long packed) {
        return callings.stream().filter(c -> c.status == Calling.Status.OPEN && c.hasStation && c.station == packed
                && c.dimension.equals(dimension)).findFirst();
    }

    public Optional<Calling> openFor(UUID maker) {
        return callings.stream().filter(c -> c.status == Calling.Status.OPEN && c.maker.equals(maker)).findFirst();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Calling c : callings) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", c.id);
            t.putUUID("maker", c.maker);
            t.putBoolean("player", c.player);
            if (c.town != null) t.putUUID("town", c.town);
            t.putString("name", c.makerName);
            t.putString("skill", c.skill);
            t.putLong("start", c.startDay);
            t.putString("status", c.status.name());
            t.putBoolean("hasStation", c.hasStation);
            t.putLong("station", c.station);
            t.putString("dim", c.dimension);
            ListTag needs = new ListTag();
            for (Calling.Need n : c.needs) {
                CompoundTag nt = new CompoundTag();
                nt.putString("what", n.what);
                nt.putInt("count", n.count);
                nt.putBoolean("rare", n.rare);
                nt.putInt("delivered", n.delivered);
                needs.add(nt);
            }
            t.put("needs", needs);
            ListTag helpers = new ListTag();
            for (UUID u : c.helpers) {
                CompoundTag h = new CompoundTag();
                h.putUUID("u", u);
                helpers.add(h);
            }
            t.put("helpers", helpers);
            list.add(t);
        }
        tag.put("callings", list);
        ListTag grief = new ListTag();
        griefUntil.forEach((who, until) -> {
            CompoundTag g = new CompoundTag();
            g.putUUID("who", who);
            g.putLong("until", until);
            grief.add(g);
        });
        tag.put("grief", grief);
        tag.putLong("lastDay", lastDay);
        return tag;
    }

    private static CallingData load(CompoundTag tag, HolderLookup.Provider registries) {
        CallingData d = new CallingData();
        for (Tag raw : tag.getList("callings", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            Calling c = new Calling(t.getUUID("id"), t.getUUID("maker"), t.getBoolean("player"),
                    t.hasUUID("town") ? t.getUUID("town") : null, t.getString("name"), t.getString("skill"), t.getLong("start"));
            try {
                c.status = Calling.Status.valueOf(t.getString("status"));
            } catch (IllegalArgumentException e) {
                c.status = Calling.Status.FAILED;
            }
            c.hasStation = t.getBoolean("hasStation");
            c.station = t.getLong("station");
            c.dimension = t.getString("dim");
            for (Tag n : t.getList("needs", Tag.TAG_COMPOUND)) {
                CompoundTag nt = (CompoundTag) n;
                Calling.Need need = new Calling.Need(nt.getString("what"), nt.getInt("count"), nt.getBoolean("rare"));
                need.delivered = nt.getInt("delivered");
                c.needs.add(need);
            }
            for (Tag h : t.getList("helpers", Tag.TAG_COMPOUND)) c.helpers.add(((CompoundTag) h).getUUID("u"));
            d.callings.add(c);
        }
        for (Tag g : tag.getList("grief", Tag.TAG_COMPOUND)) {
            CompoundTag gt = (CompoundTag) g;
            if (gt.hasUUID("who")) d.griefUntil.put(gt.getUUID("who"), gt.getLong("until"));
        }
        d.lastDay = tag.contains("lastDay") ? tag.getLong("lastDay") : -1;
        return d;
    }
}
