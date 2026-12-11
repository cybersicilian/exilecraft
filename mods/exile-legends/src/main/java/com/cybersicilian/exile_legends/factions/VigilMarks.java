package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.order.VigilCells;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The living Vigil's hidden members in a live world (#2119, docs/factions.md § Joining and ranks): which townsfolk of
 * which towns carry the mark. A town hides a cell by {@link VigilCells#hides} (one in three, never a hamlet, the same
 * answer however many towns the world gains); its members are the first {@link VigilCells#size} residents in
 * {@link VigilCells#order}. Members are kept once chosen, so a mark never jumps to someone else while its bearer
 * lives in the town; one who leaves or dies is replaced by the next in line.
 */
public final class VigilMarks extends SavedData {
    private static final String NAME = "exile_legends_vigil_marks";

    private final Map<UUID, List<UUID>> members = new HashMap<>();

    public static VigilMarks get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(VigilMarks::new, VigilMarks::load, null), NAME);
    }

    /** Whether {@code town} hides a cell in a world of this seed. */
    public static boolean hides(long seed, SettlementData.Town town) {
        Settlement s = town.settlement;
        return s.tier != Tier.HAMLET && s.people.size() >= VigilCells.FEWEST
                && VigilCells.hides(seed, s.id.getMostSignificantBits() ^ s.id.getLeastSignificantBits());
    }

    /** The members of {@code town}'s cell, kept and topped up from its residents; empty when it hides none. */
    public List<UUID> of(long seed, SettlementData.Town town) {
        Settlement s = town.settlement;
        if (!hides(seed, town)) {
            if (members.remove(s.id) != null) setDirty();
            return List.of();
        }
        List<UUID> kept = new ArrayList<>(members.getOrDefault(s.id, List.of()));
        boolean changed = kept.removeIf(id -> s.person(id).isEmpty());
        int size = VigilCells.size(s.people.size());
        if (kept.size() < size) {
            List<UUID> line = s.people.stream().map((Townsperson p) -> p.id).filter(id -> !kept.contains(id))
                    .sorted(Comparator.comparingLong((UUID id) -> VigilCells.order(seed,
                            id.getMostSignificantBits() ^ id.getLeastSignificantBits())))
                    .toList();
            for (UUID id : line) {
                if (kept.size() >= size) break;
                kept.add(id);
                changed = true;
            }
        }
        if (changed || !members.containsKey(s.id)) {
            members.put(s.id, List.copyOf(kept));
            setDirty();
        }
        return List.copyOf(kept);
    }

    /** Whether {@code person} of {@code town} carries the mark. */
    public boolean member(long seed, SettlementData.Town town, UUID person) {
        return of(seed, town).contains(person);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag cells = new ListTag();
        members.forEach((town, ids) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("town", town);
            ListTag list = new ListTag();
            ids.forEach(id -> list.add(NbtUtils.createUUID(id)));
            c.put("members", list);
            cells.add(c);
        });
        tag.put("cells", cells);
        return tag;
    }

    private static VigilMarks load(CompoundTag tag, HolderLookup.Provider registries) {
        VigilMarks d = new VigilMarks();
        for (Tag x : tag.getList("cells", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            if (!c.hasUUID("town")) continue;
            List<UUID> ids = new ArrayList<>();
            for (Tag id : c.getList("members", Tag.TAG_INT_ARRAY)) ids.add(NbtUtils.loadUUID(id));
            d.members.put(c.getUUID("town"), List.copyOf(ids));
        }
        return d;
    }
}
