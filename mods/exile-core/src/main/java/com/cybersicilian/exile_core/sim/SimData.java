package com.cybersicilian.exile_core.sim;

import com.cybersicilian.exile.rules.sim.SimClient;
import com.cybersicilian.exile.rules.sim.SimClient.Pending;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What the overworld's save keeps of the simulation: the world's identity there, the last season taken in, and what is
 * still owed. The identity's token is the only key to the world's records, so it stays in the save. What is owed is kept
 * as bytes: an NBT string holds 64 KB, and a season's towns can be more.
 *
 * <p>It also keeps the folder the save was last linked from ({@code home}, #1774). A copied save holds the same token
 * as its original, so two copies would be one ledger and each would rewind the other; {@link SimSetup} reads the
 * folder to tell a copy from the original and does not link a copy until an operator says which it is.
 */
final class SimData extends SavedData {
    private static final String NAME = "exile_core_sim";

    private SimClient.Save last;
    private SimClient live;
    /** The world folder this save was last linked from; blank in a save made before #1774, or never linked. */
    private String home;
    private boolean changed;

    private SimData(SimClient.Save last, String home) {
        this.last = last;
        this.home = home;
    }

    static SimData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(() -> new SimData(SimClient.Save.NEW, ""), SimData::load, null), NAME);
    }

    SimClient.Save last() {
        return last;
    }

    String home() {
        return home;
    }

    /** This folder is where the save is linked from, from now on. */
    void home(String folder) {
        if (!folder.equals(home)) {
            home = folder;
            changed = true;
        }
    }

    /** Drops the world's identity, so the next link makes it one of its own: a new ledger (a copied save's way on). */
    void forget() {
        live = null;
        last = SimClient.Save.NEW;
        changed = true;
    }

    /** Saves what this link has come to from now on. */
    void follow(SimClient client) {
        live = client;
    }

    /** The link moves on its own thread, so every save looks at it. */
    @Override
    public boolean isDirty() {
        return live != null || changed;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (live != null) last = live.save();
        changed = false;
        tag.putString("token", last.token());
        tag.putInt("taken", last.taken());
        tag.putString("home", home);
        ListTag owed = new ListTag();
        for (Pending p : last.outbox()) {
            CompoundTag t = new CompoundTag();
            switch (p) {
                case Pending.Deed d -> {
                    t.putString("deed", d.id());
                    t.putByteArray("says", d.act().getBytes(StandardCharsets.UTF_8));
                }
                case Pending.Turn x -> {
                    t.putInt("turn", x.turn());
                    t.putByteArray("says", x.report().getBytes(StandardCharsets.UTF_8));
                }
            }
            owed.add(t);
        }
        tag.put("owed", owed);
        return tag;
    }

    private static SimData load(CompoundTag tag, HolderLookup.Provider registries) {
        List<Pending> owed = new ArrayList<>();
        ListTag list = tag.getList("owed", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            String says = new String(t.getByteArray("says"), StandardCharsets.UTF_8);
            owed.add(t.contains("deed") ? new Pending.Deed(t.getString("deed"), says) : new Pending.Turn(t.getInt("turn"), says));
        }
        return new SimData(new SimClient.Save(tag.getString("token"), tag.getInt("taken"), owed), tag.getString("home"));
    }
}
