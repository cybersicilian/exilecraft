package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile_legends.ExileLegends;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What the overworld's save keeps of its history: whether it is owed one, the lands it ran on, and the sites it left, so
 * the ground can be built to it before the simulation is heard from (#1677). The records themselves stay in the
 * simulation. Kept as bytes: an NBT string holds 64 KB.
 */
public final class RealmData extends SavedData {
    private static final String NAME = "exile_legends_realm";

    /** The history as it stood when the world was made. */
    public record Made(LandSurvey survey, List<Site> sites) {
        public Made {
            sites = List.copyOf(sites);
        }
    }

    private boolean owed;
    private Optional<Made> made = Optional.empty();

    static RealmData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(RealmData::new, RealmData::load, null), NAME);
    }

    boolean owed() {
        return owed;
    }

    Optional<Made> made() {
        return made;
    }

    void owe() {
        owed = true;
        setDirty();
    }

    void make(Made m) {
        owed = false;
        made = Optional.of(m);
        setDirty();
    }

    /** The sites the history left; empty in a world made without one. */
    public static List<Site> sites(MinecraftServer server) {
        return get(server).made.map(Made::sites).orElse(List.of());
    }

    public static Optional<LandSurvey.Spot> spot(MinecraftServer server, Site site) {
        return get(server).made.map(m -> m.survey().at(site));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("owed", owed);
        made.ifPresent(m -> tag.putByteArray("made", Json.write(Tree.encode(m)).getBytes(StandardCharsets.UTF_8)));
        return tag;
    }

    private static RealmData load(CompoundTag tag, HolderLookup.Provider registries) {
        RealmData d = new RealmData();
        d.owed = tag.getBoolean("owed");
        if (tag.contains("made", Tag.TAG_BYTE_ARRAY)) {
            try {
                d.made = Optional.of((Made) Tree.decode(Json.parse(new String(tag.getByteArray("made"), StandardCharsets.UTF_8)), Made.class));
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("Can't read the history's sites", ex);
            }
        }
        return d;
    }
}
