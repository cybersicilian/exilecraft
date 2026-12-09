package com.cybersicilian.exile_tinkers.artefact.verb;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Blocks an Artefact raises for a while (#2586: the Keeper's knives' footholds, the Sculptor's Wand's pillars). One only
 * goes into air, goes away by itself when its time is up, and a player who breaks it first gets nothing from it, so an
 * Artefact never makes blocks to mine. Each level keeps its blocks in saved data (#2593), so one outlives a restart: a
 * block whose chunk is unloaded, or whose server was down, when its time is up goes on the first tick its chunk is loaded.
 */
final class TempBlocks {
    /** The saved data's name in each level's data folder. */
    static final String NAME = "exile_tinkers_artefact_blocks";

    private TempBlocks() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(TempBlocks::onLevelTick);
        NeoForge.EVENT_BUS.addListener(TempBlocks::onBreak);
    }

    /** One level's temporary blocks: what each is and the game time it goes. */
    static final class Store extends SavedData {
        final Map<BlockPos, Placed> placed = new HashMap<>();

        Store() {}

        static Store load(CompoundTag tag, HolderLookup.Provider lookup) {
            Store s = new Store();
            ListTag list = tag.getList("blocks", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag b = list.getCompound(i);
                BlockState state = NbtUtils.readBlockState(lookup.lookupOrThrow(Registries.BLOCK), b.getCompound("state"));
                if (!state.isAir()) s.placed.put(BlockPos.of(b.getLong("pos")), new Placed(state, b.getLong("until")));
            }
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            ListTag list = new ListTag();
            placed.forEach((pos, p) -> {
                CompoundTag b = new CompoundTag();
                b.putLong("pos", pos.asLong());
                b.put("state", NbtUtils.writeBlockState(p.state()));
                b.putLong("until", p.until());
                list.add(b);
            });
            tag.put("blocks", list);
            return tag;
        }
    }

    record Placed(BlockState state, long until) {}

    /** {@code level}'s temporary blocks, loaded from its saved data the first time they're asked for. */
    static Store store(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Store::new, Store::load, null), NAME);
    }

    /** Sets {@code state} at {@code at} for {@code ticks} if the spot is air (or one of these); whether it did. */
    static boolean place(ServerLevel level, BlockPos at, BlockState state, int ticks, @Nullable Player by) {
        if (!level.getBlockState(at).isAir() && !ours(level, at) || by != null && !level.mayInteract(by, at)) return false;
        level.setBlock(at, state, 3);
        Store s = store(level);
        s.placed.put(at.immutable(), new Placed(state, level.getGameTime() + ticks));
        s.setDirty();
        return true;
    }

    /** Whether the block at {@code at} is one of these. */
    static boolean ours(ServerLevel level, BlockPos at) {
        Placed p = store(level).placed.get(at);
        return p != null && level.getBlockState(at).is(p.state().getBlock());
    }

    /** When the block at {@code at} goes, in game time, or -1 if it isn't one of these. */
    static long until(ServerLevel level, BlockPos at) {
        Placed p = store(level).placed.get(at);
        return p == null ? -1 : p.until();
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.getGameTime() % 10 != 0) return;
        sweep(level);
    }

    /** Takes away every block whose time is up and whose chunk is loaded; how many went. */
    static int sweep(ServerLevel level) {
        Store s = store(level);
        if (s.placed.isEmpty()) return 0;
        long now = level.getGameTime();
        int n = 0;
        Iterator<Map.Entry<BlockPos, Placed>> it = s.placed.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Placed> p = it.next();
            if (p.getValue().until() > now || !level.isLoaded(p.getKey())) continue;
            it.remove();
            s.setDirty();
            if (level.getBlockState(p.getKey()).is(p.getValue().state().getBlock())) {
                level.removeBlock(p.getKey(), false);
                n++;
            }
        }
        return n;
    }

    /** Broken early, one of these goes without a drop. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !ours(level, e.getPos())) return;
        e.setCanceled(true);
        store(level).placed.remove(e.getPos());
        store(level).setDirty();
        level.removeBlock(e.getPos(), false);
    }
}
