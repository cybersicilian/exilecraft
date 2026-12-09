package com.cybersicilian.exile_core.artefact;

import com.cybersicilian.exile.rules.artifact.ArtefactState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every Artefact's {@link ArtefactState} on this server, kept on the overworld. An id with no entry is unmade. The
 * ledger is keyed by id alone, so any one-of-a-kind thing may use it: the authored Artefacts ({@link ArtefactSpecs})
 * and, when they land, the history's generated artifacts (docs/realms.md R9, #1425).
 */
public final class ArtefactLedger extends SavedData {
    static final String NAME = "exile_core_artefacts";

    private final Map<ResourceLocation, ArtefactState> states = new HashMap<>();

    public static ArtefactLedger get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ArtefactLedger::new, ArtefactLedger::load, null), NAME);
    }

    public ArtefactState state(ResourceLocation id) {
        return states.getOrDefault(id, ArtefactState.UNMADE);
    }

    void put(ResourceLocation id, ArtefactState state) {
        if (state.equals(state(id))) return;
        if (state.phase() == ArtefactState.Phase.UNMADE) states.remove(id);
        else states.put(id, state);
        setDirty();
    }

    /** Ids not unmade, for the return sweep. */
    List<ResourceLocation> known() {
        return List.copyOf(states.keySet());
    }

    static ArtefactLedger load(CompoundTag tag, HolderLookup.Provider provider) {
        ArtefactLedger ledger = new ArtefactLedger();
        for (String key : tag.getAllKeys()) {
            CompoundTag t = tag.getCompound(key);
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id == null) continue;
            List<UUID> holders = new ArrayList<>();
            for (Tag h : t.getList("holders", Tag.TAG_INT_ARRAY)) holders.add(NbtUtils.loadUUID(h));
            ArtefactState.Phase phase = ArtefactState.Phase.valueOf(t.getString("phase"));
            ledger.states.put(id, new ArtefactState(phase, t.hasUUID("token") ? t.getUUID("token") : null,
                    t.getLong("lost_at"), holders));
        }
        return ledger;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        states.forEach((id, s) -> {
            CompoundTag t = new CompoundTag();
            t.putString("phase", s.phase().name());
            if (s.token() != null) t.putUUID("token", s.token());
            if (s.phase() == ArtefactState.Phase.LOST) t.putLong("lost_at", s.lostAt());
            ListTag holders = new ListTag();
            for (UUID h : s.holders()) holders.add(NbtUtils.createUUID(h));
            t.put("holders", holders);
            tag.put(id.toString(), t);
        });
        return tag;
    }
}
