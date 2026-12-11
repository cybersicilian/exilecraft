package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.order.CoreFaction;
import com.cybersicilian.exile.rules.order.CoreStandings;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Each character's standing and rank with each core faction (#2112), saved with the overworld and keyed by
 * {@code Characters.id}. The rule is {@link CoreStandings}; this only remembers it. Change it through the methods
 * here (or {@link #changed} after calling {@link #rules} directly), so the world saves it.
 */
public final class CoreStandingData extends SavedData {
    private static final String NAME = "exile_legends_core_standing";

    private final CoreStandings rules = new CoreStandings();

    public static CoreStandingData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CoreStandingData::new, CoreStandingData::load, null), NAME);
    }

    /** The rules over the saved rows; read freely, and call {@link #changed} after changing them. */
    public CoreStandings rules() {
        return rules;
    }

    public void changed() {
        setDirty();
    }

    public int move(UUID character, CoreFaction f, int delta) {
        int s = rules.move(character, f, delta);
        setDirty();
        return s;
    }

    public boolean swear(UUID character, CoreFaction f, CoreFaction.Oath way) {
        boolean sworn = rules.swear(character, f, way);
        if (sworn) setDirty();
        return sworn;
    }

    public boolean award(UUID character, CoreFaction f, com.cybersicilian.exile.rules.story.Reward.Title.Rank title) {
        boolean rose = rules.award(character, f, title);
        if (rose) setDirty();
        return rose;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag rows = new ListTag();
        for (CoreStandings.Row r : rules.entries()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("character", r.character());
            t.putString("faction", r.faction());
            t.putInt("standing", r.entry().standing());
            t.putInt("earned", r.entry().earned());
            r.entry().oath().ifPresent(o -> t.putString("oath", o.name()));
            rows.add(t);
        }
        tag.put("rows", rows);
        return tag;
    }

    private static CoreStandingData load(CompoundTag tag, HolderLookup.Provider registries) {
        CoreStandingData d = new CoreStandingData();
        List<CoreStandings.Row> rows = new ArrayList<>();
        for (Tag x : tag.getList("rows", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            if (!t.hasUUID("character")) continue;
            Optional<CoreFaction.Oath> oath = Optional.empty();
            if (t.contains("oath")) {
                try {
                    oath = Optional.of(CoreFaction.Oath.valueOf(t.getString("oath")));
                } catch (IllegalArgumentException e) {
                    oath = Optional.empty();   // an oath this version no longer knows
                }
            }
            rows.add(new CoreStandings.Row(t.getUUID("character"), t.getString("faction"),
                    new CoreStandings.Entry(t.getInt("standing"), t.getInt("earned"), oath)));
        }
        d.rules.restore(rows);
        return d;
    }
}
