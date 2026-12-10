package com.cybersicilian.exile_tinkers.vise;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_tinkers.gunsmith.GunWear;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the vise holds: the clamped item, and a fitting laid on it waiting for the hammer. Both go to the client for
 * the renderer.
 */
@KeepsState.Exempt("A worksite: a clamped item and a laid fitting; breaking it drops both.")
public class ViseBlockEntity extends BlockEntity {
    /** XP (in the fitter's skill) for a fitting seated; the first of each fitting counts five times. */
    static final double XP_PER_SEAT = 6.0;

    private ItemStack clamped = ItemStack.EMPTY;
    private ItemStack laid = ItemStack.EMPTY;

    public ViseBlockEntity(BlockPos pos, BlockState state) {
        super(Vise.VISE_ENTITY.get(), pos, state);
    }

    public ItemStack clamped() {
        return clamped;
    }

    public ItemStack laid() {
        return laid;
    }

    /** Whether a use with this stack does something: clamp it into the empty jaws, or lay it on what is clamped. */
    boolean takes(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (clamped.isEmpty()) {
            return !Vise.fitters(stack).isEmpty();
        }
        return laid.isEmpty() && (GunWear.mends(clamped, stack) || Vise.fitter(clamped, stack).isPresent());
    }

    /** Clamps the stack (one of it) in the empty jaws. */
    public boolean clamp(ServerPlayer player, ItemStack stack) {
        if (!clamped.isEmpty() || Vise.fitters(stack).isEmpty()) {
            Cue.no(player, worldPosition, !clamped.isEmpty() ? Why.FULL : Why.WRONG_TOOL);
            return false;
        }
        clamped = stack.copyWithCount(1);
        stack.consume(1, player);
        level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
        sync();
        return true;
    }

    /** Lays a fitting on the clamped item, ready to be struck home. */
    public boolean lay(ServerPlayer player, ItemStack stack) {
        if (!takes(stack) || clamped.isEmpty()) {
            Cue.no(player, worldPosition, clamped.isEmpty() ? Why.MISSING : Why.WRONG_TOOL);
            return false;
        }
        laid = stack.copyWithCount(1);
        stack.consume(1, player);
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 1.2F);
        sync();
        return true;
    }

    /** A hammer blow: seats the laid fitting. True when it struck something (and so wears the hammer). */
    public boolean strike(ServerPlayer player) {
        if (GunWear.mends(clamped, laid)) {   // a worn gun and its barrel's metal: the bore is dressed (#491)
            GunWear.mend(clamped);
            Beats.beat(player, WorkBeat.STRIKE, "smithy");   // the body's beat (#2884)
            laid = ItemStack.EMPTY;
            level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.0F);
            Cue.done(player.serverLevel(), worldPosition);
            sync();
            return true;
        }
        Optional<ItemFitter> fitter = Vise.fitter(clamped, laid);
        Optional<ItemStack> after = laid.isEmpty() || fitter.isEmpty() ? Optional.empty()
                : fitter.get().seatInto(clamped, laid, player);
        if (after.isEmpty()) {
            Cue.no(player, worldPosition, Why.WRONG_TOOL);
            return false;
        }
        Beats.beat(player, WorkBeat.STRIKE, "smithy");   // the body's beat (#2884)
        clamped = after.get();   // the same item worked in place, or what the work turned it into (#2560)
        ExileXp.awardFirst(player, fitter.get().skill(), XP_PER_SEAT,
                "seat:" + BuiltInRegistries.ITEM.getKey(laid.getItem()));
        laid = ItemStack.EMPTY;
        level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
        Cue.done(player.serverLevel(), worldPosition);
        sync();
        return true;
    }

    /** An empty hand on the work between the jaws: the laid fitting back, else the last one seated taken out. */
    public ItemStack takeLast(ServerPlayer player) {
        if (laid.isEmpty() && com.cybersicilian.exile_tinkers.bridge.GemSetting.wouldCrack(clamped, player) && !confirmed(player)) {
            // below Gemcutting 20 a pried gem cracks to dust: the first pry warns, a second within 3 s goes ahead (#2677)
            Cue.no(player, worldPosition, Why.UNSKILLED);
            return ItemStack.EMPTY;
        }
        ItemStack out = laid;
        laid = ItemStack.EMPTY;
        List<ItemFitter> fitters = Vise.fitters(clamped);
        for (int i = 0; out.isEmpty() && i < fitters.size(); i++) {
            out = fitters.get(i).unseat(clamped, player);
        }
        if (out.isEmpty()) {
            Cue.no(player, worldPosition, Why.EMPTY);
        } else {
            level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.7F, 1.0F);
        }
        sync();
        return out;
    }

    /** Who was last warned that a pry would crack the gem, and when (not saved: a warning lasts {@link #CONFIRM_TICKS}). */
    private java.util.UUID warned;
    private long warnedAt;
    static final int CONFIRM_TICKS = 60;

    /** True on the second pry within {@link #CONFIRM_TICKS} of a warning to the same player; else warns now. */
    private boolean confirmed(ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        if (player.getUUID().equals(warned) && now - warnedAt <= CONFIRM_TICKS) {
            warned = null;
            return true;
        }
        warned = player.getUUID();
        warnedAt = now;
        return false;
    }

    /** An empty hand on the jaws: the clamped item back (any laid fitting goes with it, into the inventory). */
    public ItemStack unclamp(ServerPlayer player) {
        if (!laid.isEmpty() && !player.getInventory().add(laid)) {
            player.drop(laid, false);
        }
        laid = ItemStack.EMPTY;
        ItemStack out = clamped;
        clamped = ItemStack.EMPTY;
        if (!out.isEmpty()) {
            level.playSound(null, worldPosition, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.6F, 1.0F);
        }
        sync();
        return out;
    }

    /** Everything held, for breaking the block. */
    List<ItemStack> takeAll() {
        List<ItemStack> out = new ArrayList<>(List.of(clamped, laid));
        out.removeIf(ItemStack::isEmpty);
        clamped = ItemStack.EMPTY;
        laid = ItemStack.EMPTY;
        return out;
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!clamped.isEmpty()) {
            tag.put("Clamped", clamped.save(registries));
        }
        if (!laid.isEmpty()) {
            tag.put("Laid", laid.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        clamped = ItemStack.parseOptional(registries, tag.getCompound("Clamped"));
        laid = ItemStack.parseOptional(registries, tag.getCompound("Laid"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
