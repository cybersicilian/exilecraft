package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig.Force;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The order the group took the four Reach keys (docs/bosses/20-hollow-star.md, phase 1: "the faces come in the order
 * the group took the keys"): a key is taken when its Reach boss first falls, so the order is the order the four kill
 * flags were first seen set. The world's flags are a set with no order of their own, so this keeps one, checked every
 * {@link #EVERY} ticks. Keys not yet taken (a Star summoned from an egg) come last, in the forces' own order.
 */
public final class HollowKeys extends SavedData {
    private static final String NAME = "exile_frontier_hollow_keys";
    static final int EVERY = 100;
    /** Each force's key: its Reach boss's kill flag. */
    static final String[] FLAGS = {"boss/escapement", "boss/crucible_wyrm", "boss/arc_tyrant", "boss/prism_choir"};

    private final List<Force> taken = new ArrayList<>();

    static HollowKeys get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(HollowKeys::new, HollowKeys::load, null), NAME);
    }

    /** The four forces in the order their keys were taken, untaken ones last. */
    static Force[] order(MinecraftServer server) {
        HollowKeys keys = get(server);
        keys.note(server);
        List<Force> out = new ArrayList<>(keys.taken);
        for (Force f : Force.values()) if (!out.contains(f)) out.add(f);
        return out.toArray(new Force[0]);
    }

    /** Notes every key taken since the last look, in the forces' order when several came at once. */
    private void note(MinecraftServer server) {
        FoundryData data = FoundryData.get(server);
        for (Force f : Force.values()) {
            if (!taken.contains(f) && data.hasFlag(FLAGS[f.ordinal()])) {
                taken.add(f);
                setDirty();
            }
        }
    }

    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY == 0) get(server).note(server);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        byte[] order = new byte[taken.size()];
        for (int i = 0; i < order.length; i++) order[i] = (byte) taken.get(i).ordinal();
        tag.putByteArray("Order", order);
        return tag;
    }

    private static HollowKeys load(CompoundTag tag, HolderLookup.Provider registries) {
        HollowKeys keys = new HollowKeys();
        for (byte b : tag.getByteArray("Order")) {
            if (b >= 0 && b < Force.values().length && !keys.taken.contains(Force.values()[b])) {
                keys.taken.add(Force.values()[b]);
            }
        }
        return keys;
    }
}
