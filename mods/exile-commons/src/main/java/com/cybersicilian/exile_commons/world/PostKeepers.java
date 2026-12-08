package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Post keepers with no town to be on the books of (#2746): a villager converted away from any town site in a dimension
 * that has no town yet (a Nether villager house before any Nether town) keeps its post, held here by dimension. The
 * first town founded in that dimension takes them all on ({@link SettlementData#found} calls {@link #claim}); their
 * entities stay at their posts, and one never placed is placed there by {@link DailyTick}. Saved with the overworld.
 */
public final class PostKeepers extends SavedData {
    static final String NAME = "exile_commons_post_keepers";

    /** Held people by dimension id, each with their {@link Townsperson#post}. */
    final Map<String, List<Townsperson>> held = new HashMap<>();

    static PostKeepers get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(PostKeepers::new, PostKeepers::load, null), NAME);
    }

    /** Holds {@code person} until a town is founded in {@code level}'s dimension. */
    static void hold(ServerLevel level, Townsperson person) {
        PostKeepers keepers = get(level);
        keepers.held.computeIfAbsent(level.dimension().location().toString(), d -> new ArrayList<>()).add(person);
        keepers.setDirty();
    }

    /** Puts everyone held in {@code town}'s dimension on its books; returns how many. */
    static int claim(ServerLevel level, SettlementData.Town town) {
        PostKeepers keepers = get(level);
        List<Townsperson> people = keepers.held.remove(town.dimension);
        if (people == null || people.isEmpty()) return 0;
        town.settlement.people.addAll(people);
        keepers.setDirty();
        ExileCommons.LOG.info("{} took on {} post keeper(s) with no town before it", town.settlement.name, people.size());
        return people.size();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        held.forEach((dim, people) -> {
            ListTag list = new ListTag();
            people.forEach(p -> list.add(SettlementData.savePerson(p)));
            all.put(dim, list);
        });
        tag.put("held", all);
        return tag;
    }

    private static PostKeepers load(CompoundTag tag, HolderLookup.Provider registries) {
        PostKeepers k = new PostKeepers();
        CompoundTag all = tag.getCompound("held");
        for (String dim : all.getAllKeys()) {
            List<Townsperson> people = new ArrayList<>();
            for (Tag t : all.getList(dim, Tag.TAG_COMPOUND)) people.add(SettlementData.loadPerson((CompoundTag) t));
            k.held.put(dim, people);
        }
        return k;
    }
}
