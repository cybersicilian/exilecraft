package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Where the overworld's burrows are (#2764), so a cavern town's guide can sell the way to one: burrows are a placed
 * feature, not a structure, so nothing can locate one afterwards. Each is written down as it is dug (generation, or
 * an arrival from the hive digging one) and when a player drops through one, so burrows dug before this list existed
 * join it the first time someone uses them. Worldgen threads only queue a burrow ({@link #dug}); the server thread
 * files the queue once a second. Saved with the overworld. Kept as the block over the centre of each burrow's ground.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID)
public final class BurrowIndex extends SavedData {
    static final String NAME = "exile_wilderness_burrows";
    /** Burrows dug since the last filing, from any thread. */
    private static final Queue<Long> DUG = new ConcurrentLinkedQueue<>();

    /** Every burrow known, by the block over its ground's centre. */
    final Set<Long> tops = new LinkedHashSet<>();

    static BurrowIndex get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(BurrowIndex::new, BurrowIndex::load, null), NAME);
    }

    /** A burrow dug in the overworld from {@code top}; safe from a worldgen thread. */
    static void dug(BlockPos top) {
        DUG.add(top.asLong());
    }

    /** Files what was dug; how many burrows were new. */
    static int file(MinecraftServer server) {
        if (DUG.isEmpty()) return 0;
        BurrowIndex index = get(server);
        int added = 0;
        for (Long top; (top = DUG.poll()) != null; ) {
            if (index.tops.add(top)) added++;
        }
        if (added > 0) index.setDirty();
        return added;
    }

    /** The known burrows within {@code reach} blocks across the ground of {@code from}, by their tops. */
    static List<BlockPos> within(MinecraftServer server, BlockPos from, double reach) {
        file(server);
        List<BlockPos> out = new ArrayList<>();
        for (long t : get(server).tops) {
            BlockPos top = BlockPos.of(t);
            if (Math.hypot(top.getX() - from.getX(), top.getZ() - from.getZ()) <= reach) out.add(top);
        }
        return out;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post e) {
        if (e.getServer().getTickCount() % 20 == 0) file(e.getServer());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("tops", new LongArrayTag(tops.stream().mapToLong(Long::longValue).toArray()));
        return tag;
    }

    private static BurrowIndex load(CompoundTag tag, HolderLookup.Provider registries) {
        BurrowIndex index = new BurrowIndex();
        for (long t : tag.getLongArray("tops")) index.tops.add(t);
        return index;
    }

    /** Tells Exile Core's ways down of the burrows, where Core is loaded. */
    @EventBusSubscriber(modid = ExileWilderness.MODID, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() {
        }

        @SubscribeEvent
        static void onSetup(FMLCommonSetupEvent e) {
            if (ModList.get().isLoaded("exile_core")) BurrowWays.register();
        }
    }
}
