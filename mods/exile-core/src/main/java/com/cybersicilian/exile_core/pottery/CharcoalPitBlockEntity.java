package com.cybersicilian.exile_core.pottery;

import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import com.cybersicilian.exile_core.part.Waits;
import com.cybersicilian.exile_core.cue.Cue;
import javax.annotation.Nullable;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A smouldering charcoal pit: the logs of the pile and a countdown. Every few seconds it checks the seal; when the
 * countdown ends the logs become charcoal piles and the firepit goes out. Only counts down while loaded.
 */
@KeepsState.Exempt("A worksite: a smouldering log pile with no item of its own.")
public class CharcoalPitBlockEntity extends BlockEntity implements Tell {
    /** Half a day to char a pile. */
    public static final int TICKS = 12000;
    /** Logs in the biggest pile one firepit chars. */
    public static final int MAX_LOGS = 125;

    private final List<BlockPos> logs = new ArrayList<>();
    private int left = TICKS;

    public CharcoalPitBlockEntity(BlockPos pos, BlockState state) {
        super(PotteryRegistry.CHARCOAL_PIT_BE.get(), pos, state);
    }

    /** The log pile joined to {@code start} (faces touching), or null when it is bigger than one pit chars. */
    public static Set<BlockPos> pile(Level level, BlockPos start) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n)) continue;
                if (!level.hasChunkAt(n)) return null;
                if (!level.getBlockState(n).is(PotteryRegistry.CHARCOAL_LOGS)) continue;
                seen.add(n);
                if (seen.size() > MAX_LOGS) return null;
                queue.add(n);
            }
        }
        return seen;
    }

    /** Do not interpret an unloaded part of the charge or its seal as air or mutate it. */
    private static boolean loaded(Level level, Iterable<BlockPos> logs) {
        for (BlockPos log : logs) {
            if (!level.hasChunkAt(log)) return false;
            for (Direction d : Direction.values()) if (!level.hasChunkAt(log.relative(d))) return false;
        }
        return true;
    }

    /** Sealed: every face of the pile touches another log, the firepit, or a sturdy block that won't burn. */
    public static boolean sealed(Level level, Set<BlockPos> logs, BlockPos firepit) {
        for (BlockPos log : logs) {
            if (!level.getBlockState(log).is(PotteryRegistry.CHARCOAL_LOGS)) return false;
            for (Direction d : Direction.values()) {
                BlockPos n = log.relative(d);
                if (logs.contains(n) || n.equals(firepit)) continue;
                BlockState s = level.getBlockState(n);
                if (!s.isFaceSturdy(level, n, d.getOpposite()) || s.isFlammable(level, n, d.getOpposite())) return false;
            }
        }
        return true;
    }

    /**
     * Lights a pile through its top log: places the firepit above it when the pile is sealed, and returns true.
     * An unsealed pile (or a tree) returns false, so the igniter does what it always does.
     */
    public static boolean tryLight(Level level, BlockPos topLog, ServerPlayer player) {
        BlockPos fire = topLog.above();
        if (!level.hasChunkAt(fire) || !level.getBlockState(fire).canBeReplaced()) return false;
        Set<BlockPos> pile = pile(level, topLog);
        if (pile == null) {
            Cue.no(player, topLog, Why.PLACE);
            return false;
        }
        if (!loaded(level, pile)) return false;
        if (!sealed(level, pile, fire)) {
            if (pile.size() >= 2) Cue.no(player, topLog, Why.MISSING);   // air gets in: the open faces smoke on the pile itself
            return false;
        }
        BlockState lit = PotteryRegistry.CHARCOAL_PIT.get().defaultBlockState();
        level.setBlock(fire, lit, Block.UPDATE_ALL);
        // the pit is set by code, so no place event: say it here (Landfall's Charcoal node waits on it)
        com.cybersicilian.exile_core.hints.ExileHints.fire(player, "place", lit, fire);
        if (level.getBlockEntity(fire) instanceof CharcoalPitBlockEntity pit) {
            pit.logs.addAll(pile);
            pit.left = TICKS;
            com.cybersicilian.exile_core.food.campfire.Flues.firing(level, fire, player);
            pit.setChanged();
        }
        level.playSound(null, fire, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
        return true;
    }

    /** The sneak-look slip (layer 4): logs in the pile, and time left while it smoulders. */
    @Override
    public java.util.List<Tell.Figure> figures() {
        if (logs.isEmpty()) return java.util.List.of();
        return java.util.List.of(Tell.Figure.of(Tell.Figure.COUNT, Items.OAK_LOG, String.valueOf(logs.size())),
                Tell.Figure.of(Tell.Figure.TIME, Items.CLOCK, Tell.Figure.time(left)));
    }

    /** Read at rest, while a player looks (cue/Tell, docs/diegetic-tells.md layer 2). */
    @Override
    public @Nullable Tell.Dial dial() {
        return logs.isEmpty() ? null : Tell.Dial.of(Cue.Gauge.PROGRESS, (TICKS - left) / (double) TICKS, new ItemStack(Items.CHARCOAL));
    }

    /** It smoulders on its own: the clock beside the dial, and the card's waiting step lit. */
    @Override
    public @Nullable com.cybersicilian.exile_core.work.Step next() { return logs.isEmpty() ? null : new com.cybersicilian.exile_core.work.Step.Wait(left); }

    /** How far the pile has charred, for a client: what it was last told, run on. */
    float charred(double now) { return Waits.share(this, (TICKS - left) / (float) TICKS, left, true, now); }

    public void status(ServerPlayer player) {
        Cue.glance(player, worldPosition, Cue.Gauge.PROGRESS, (TICKS - left) / (double) TICKS, new ItemStack(Items.CHARCOAL));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CharcoalPitBlockEntity pit) {
        if (pit.logs.isEmpty()) {
            level.removeBlock(pos, false);
            return;
        }
        if (!loaded(level, pit.logs)) return;
        if (level.getGameTime() % 100 == 0 || pit.left <= 1) {
            if (!sealed(level, new HashSet<>(pit.logs), pos)) {
                pit.burnAway(level, pos);
                return;
            }
            pit.setChanged();
        }
        if (--pit.left <= 0) pit.finish(level, pos);
    }

    /** Air got in: the pile burns away. */
    private void burnAway(Level level, BlockPos pos) {
        for (BlockPos log : logs) if (level.getBlockState(log).is(PotteryRegistry.CHARCOAL_LOGS)) level.removeBlock(log, false);
        logs.clear();
        level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
    }

    private void finish(Level level, BlockPos pos) {
        BlockState charcoal = PotteryRegistry.CHARCOAL_PILE.get().defaultBlockState();
        for (BlockPos log : logs) if (level.getBlockState(log).is(PotteryRegistry.CHARCOAL_LOGS)) level.setBlockAndUpdate(log, charcoal);
        logs.clear();
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1f, 0.8f);
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        long[] arr = new long[logs.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = logs.get(i).asLong();
        tag.putLongArray("logs", arr);
        tag.putInt("left", left);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        logs.clear();
        for (long l : tag.getLongArray("logs")) logs.add(BlockPos.of(l));
        left = tag.contains("left") ? tag.getInt("left") : TICKS;
        Waits.heard(this);
    }

    /** A client is told only how long is left, for the smoke. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("left", left);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
