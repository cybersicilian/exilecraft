package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Where the Magnum ward torches stand in one world (#2377; eldritch-end.md: the Act 9 ward torch also keeps rifts out
 * of its radius, no new ward block). Magnum Torch keeps its wards in chunk data of its own, so this listens for the
 * Diamond Magnum Torch being placed and broken and keeps the positions, saved with the dimension. A torch placed before
 * this landed is counted once it is broken and set again.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class RiftWards extends SavedData {
    static final String NAME = "exile_frontier_rift_wards";
    static final ResourceLocation WARD = ResourceLocation.fromNamespaceAndPath("magnumtorch", "diamond_magnum_torch");
    /** How far a ward keeps rifts away, each way. */
    static final int RADIUS = 64;

    private final Set<Long> torches = new LinkedHashSet<>();

    static RiftWards of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(RiftWards::new, RiftWards::load, null), NAME);
    }

    /** Whether a ward torch stands within {@link #RADIUS} of the spot. */
    static boolean warded(ServerLevel level, BlockPos at) {
        for (long t : of(level).torches) if (BlockPos.of(t).closerThan(at, RADIUS)) return true;
        return false;
    }

    static boolean isWard(BlockState state) { return WARD.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock())); }

    @SubscribeEvent
    public static void placed(BlockEvent.EntityPlaceEvent e) {
        if (e.getLevel() instanceof ServerLevel level && isWard(e.getPlacedBlock()) && of(level).torches.add(e.getPos().asLong())) {
            of(level).setDirty();
        }
    }

    @SubscribeEvent
    public static void broken(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel level && isWard(e.getState()) && of(level).torches.remove(e.getPos().asLong())) {
            of(level).setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("torches", new LongArrayTag(torches.stream().mapToLong(Long::longValue).toArray()));
        return tag;
    }

    private static RiftWards load(CompoundTag tag, HolderLookup.Provider registries) {
        RiftWards w = new RiftWards();
        for (long t : tag.getLongArray("torches")) w.torches.add(t);
        return w;
    }
}
