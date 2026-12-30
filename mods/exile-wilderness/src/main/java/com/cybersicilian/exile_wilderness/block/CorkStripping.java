package com.cybersicilian.exile_wilderness.block;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Stripping and regrowing bark on living cork oaks ({@code exile_core:cork_oak}, #3269): using an axe
 * ({@link ItemAbilities#AXE_STRIP}) on a mature cork oak trunk ({@code exile_core:cork_oak_branch}, radius {@value
 * #MIN_RADIUS} or thicker) swaps it to its warm terracotta-brown stripped branch
 * ({@code exile_core:stripped_cork_oak_branch}), pops {@link RingBlocks#CORK} from the face, and records the block
 * position for regrowth. After one sub-season ({@value #REGROW_DAYS} in-game days, sensible default per rule 10),
 * {@link #onLevelTick} restores the outer cork bark once the chunk is loaded, so a Cork Dehesa can be harvested in
 * rotation without felling the trees.
 *
 * <p>Reads Dynamic Trees' branch blocks by registry id and state properties ({@code radius}, {@code waterlogged}), so
 * this needs no Dynamic Trees classes on the classpath.
 */
public final class CorkStripping {
    public static final ResourceLocation CORK_OAK_BRANCH =
            ResourceLocation.fromNamespaceAndPath("exile_core", "cork_oak_branch");
    public static final ResourceLocation STRIPPED_CORK_OAK_BRANCH =
            ResourceLocation.fromNamespaceAndPath("exile_core", "stripped_cork_oak_branch");
    /** Minimum branch radius thick enough to peel cork without harming young shoots. */
    public static final int MIN_RADIUS = 3;
    /** Thick trunks (radius 6+) yield two slabs of cork per stripped block; mid trunks yield one. */
    public static final int DOUBLE_YIELD_RADIUS = 6;
    /** Bark regrowth period: one sub-season (14 in-game days). */
    public static final int REGROW_DAYS = 14;
    public static final long REGROW_TICKS = REGROW_DAYS * 24_000L;
    private static final int CHECK_EVERY = 200;

    private CorkStripping() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(CORK_OAK_BRANCH)) {
            return;
        }
        ItemStack held = event.getItemStack();
        if (!held.canPerformAction(ItemAbilities.AXE_STRIP)) {
            return;
        }
        int radius = radiusOf(state);
        if (radius < MIN_RADIUS) {
            // Too young to peel: stop Dynamic Trees from stripping a twig that yields no cork.
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.PASS);
            return;
        }
        Block stripped = BuiltInRegistries.BLOCK.getOptional(STRIPPED_CORK_OAK_BRANCH).orElse(null);
        if (stripped == null) {
            return;
        }
        event.setCanceled(true);
        if (level instanceof ServerLevel server) {
            BlockState next = copyBranchProperties(state, stripped.defaultBlockState());
            server.setBlock(pos, next, Block.UPDATE_ALL);
            int count = radius >= DOUBLE_YIELD_RADIUS ? 2 : 1;
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer worker
                    && com.cybersicilian.exile_core.skills.ExileSkills.has(worker,
                            com.cybersicilian.exile_core.skills.LoggingPerks.BARK_STRIPPER)) count++;
            Direction face = event.getFace() == null ? Direction.UP : event.getFace();
            Block.popResourceFromFace(server, pos, face, new ItemStack(RingBlocks.CORK.get(), count));
            server.playSound(null, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 1.0F, 1.0F);
            Player player = event.getEntity();
            if (player != null && !player.getAbilities().instabuild) {
                held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
            }
            Regrowth.of(server).schedule(pos, server.getGameTime() + REGROW_TICKS);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel server)) {
            return;
        }
        long now = server.getGameTime();
        if (now % CHECK_EVERY != 0) {
            return;
        }
        regrow(server, now);
    }

    /** Restores any due stripped cork branches in loaded chunks at {@code now}; package-private for GameTests. */
    static int regrow(ServerLevel server, long now) {
        Regrowth data = Regrowth.of(server);
        if (data.pending.isEmpty()) {
            return 0;
        }
        Block unstripped = BuiltInRegistries.BLOCK.getOptional(CORK_OAK_BRANCH).orElse(null);
        if (unstripped == null) {
            return 0;
        }
        int regrown = 0;
        boolean dirty = false;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        ObjectIterator<Long2LongMap.Entry> it = data.pending.long2LongEntrySet().fastIterator();
        while (it.hasNext()) {
            Long2LongMap.Entry entry = it.next();
            if (entry.getLongValue() > now) {
                continue;
            }
            cursor.set(entry.getLongKey());
            if (!server.isLoaded(cursor)) {
                continue;
            }
            BlockState current = server.getBlockState(cursor);
            if (BuiltInRegistries.BLOCK.getKey(current.getBlock()).equals(STRIPPED_CORK_OAK_BRANCH)) {
                server.setBlock(cursor, copyBranchProperties(current, unstripped.defaultBlockState()), Block.UPDATE_ALL);
                regrown++;
            }
            it.remove();
            dirty = true;
        }
        if (dirty) {
            data.setDirty();
        }
        return regrown;
    }

    private static int radiusOf(BlockState state) {
        Property<?> p = state.getBlock().getStateDefinition().getProperty("radius");
        return p instanceof IntegerProperty ip ? state.getValue(ip) : MIN_RADIUS;
    }

    private static BlockState copyBranchProperties(BlockState from, BlockState to) {
        BlockState out = to;
        Property<?> fromRadius = from.getBlock().getStateDefinition().getProperty("radius");
        Property<?> toRadius = out.getBlock().getStateDefinition().getProperty("radius");
        if (fromRadius instanceof IntegerProperty fr && toRadius instanceof IntegerProperty tr) {
            int val = from.getValue(fr);
            if (tr.getPossibleValues().contains(val)) {
                out = out.setValue(tr, val);
            }
        }
        Property<?> fromWater = from.getBlock().getStateDefinition().getProperty("waterlogged");
        Property<?> toWater = out.getBlock().getStateDefinition().getProperty("waterlogged");
        if (fromWater instanceof BooleanProperty fw && toWater instanceof BooleanProperty tw) {
            out = out.setValue(tw, from.getValue(fw));
        }
        return out;
    }

    /** Per-level persisted schedule of stripped cork oak branch blocks waiting to regrow their bark. */
    static final class Regrowth extends SavedData {
        private static final String NAME = "exile_wilderness_cork_regrowth";
        final Long2LongOpenHashMap pending = new Long2LongOpenHashMap();

        static Regrowth of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(
                    new SavedData.Factory<>(Regrowth::new, Regrowth::load, null), NAME);
        }

        void schedule(BlockPos pos, long readyAt) {
            pending.put(pos.asLong(), readyAt);
            setDirty();
        }

        static Regrowth load(CompoundTag tag, HolderLookup.Provider registries) {
            Regrowth data = new Regrowth();
            long[] positions = tag.getLongArray("positions");
            long[] readyAt = tag.getLongArray("ready_at");
            int n = Math.min(positions.length, readyAt.length);
            for (int i = 0; i < n; i++) {
                data.pending.put(positions[i], readyAt[i]);
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            int n = pending.size();
            long[] positions = new long[n];
            long[] readyAt = new long[n];
            int i = 0;
            for (Long2LongMap.Entry e : pending.long2LongEntrySet()) {
                positions[i] = e.getLongKey();
                readyAt[i] = e.getLongValue();
                i++;
            }
            tag.putLongArray("positions", positions);
            tag.putLongArray("ready_at", readyAt);
            return tag;
        }
    }
}
