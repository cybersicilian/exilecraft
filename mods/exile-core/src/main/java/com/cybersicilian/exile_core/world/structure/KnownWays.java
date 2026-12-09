package com.cybersicilian.exile_core.world.structure;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Ways down whose spot is settled once, when the thing is built or opened, rather than worked out on each ask (#2772):
 * Thanok's lift when the Mines generate (kind {@code thanok_lift}, #2267), the Rising's hatch once it opens from
 * above (kind {@code rising}, #1576). The placer {@link #mark}s its way, from any thread (worldgen included); the
 * server thread files the marks once a second, and {@link Descents} answers them to any asker within {@link #REACH}
 * blocks across the ground, in the way's own layer. Saved with the overworld. A placer whose ways move or close keeps
 * its own {@link Descents.Source} instead, as the Descent and the burrows do.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class KnownWays extends SavedData {
    static final String NAME = "exile_core_known_ways";
    /** How far across the ground a guide knows a built way: the burrows' reach, about a ring's width. */
    public static final double REACH = 3000;
    /** Ways marked since the last filing, from any thread. */
    private static final Queue<Descents.Way> MARKED = new ConcurrentLinkedQueue<>();

    final Set<Descents.Way> ways = new LinkedHashSet<>();

    /** A way down now built or open; safe from a worldgen thread. Marking one twice files it once. */
    public static void mark(Descents.Way way) {
        MARKED.add(way);
    }

    /** A marked way closed or gone (a collapsed lift; a test's way); on the server thread. */
    public static void forget(MinecraftServer server, Descents.Way way) {
        file(server);
        if (get(server).ways.remove(way)) get(server).setDirty();
    }

    static KnownWays get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(KnownWays::new, KnownWays::load, null), NAME);
    }

    /** Files what was marked; how many ways were new. */
    static int file(MinecraftServer server) {
        if (MARKED.isEmpty()) return 0;
        KnownWays known = get(server);
        int added = 0;
        for (Descents.Way w; (w = MARKED.poll()) != null; ) {
            if (known.ways.add(w)) added++;
        }
        if (added > 0) known.setDirty();
        return added;
    }

    /** The marked ways in {@code level} within {@link #REACH} of {@code from}: Descents' built-in source. */
    static List<Descents.Way> near(ServerLevel level, BlockPos from) {
        MinecraftServer server = level.getServer();
        file(server);
        ResourceLocation dim = level.dimension().location();
        List<Descents.Way> out = new ArrayList<>();
        for (Descents.Way w : get(server).ways) {
            if (w.dimension().equals(dim) && Math.hypot(w.at().getX() - from.getX(), w.at().getZ() - from.getZ()) <= REACH) {
                out.add(w);
            }
        }
        return out;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post e) {
        if (e.getServer().getTickCount() % 20 == 0) file(e.getServer());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Descents.Way w : ways) {
            CompoundTag t = new CompoundTag();
            t.putString("kind", w.kind());
            t.putString("dimension", w.dimension().toString());
            t.putLong("at", w.at().asLong());
            list.add(t);
        }
        tag.put("ways", list);
        return tag;
    }

    private static KnownWays load(CompoundTag tag, HolderLookup.Provider registries) {
        KnownWays known = new KnownWays();
        for (Tag e : tag.getList("ways", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("dimension"));
            if (dim != null) known.ways.add(new Descents.Way(t.getString("kind"), dim, BlockPos.of(t.getLong("at"))));
        }
        return known;
    }
}
