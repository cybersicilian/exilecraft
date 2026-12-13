package com.cybersicilian.exile_tinkers.vise;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_tinkers.gunsmith.GunWear;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
import com.cybersicilian.exile_tinkers.trophy.LineageTool;
import com.cybersicilian.exile_tinkers.trophy.StarforgeTransfer;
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
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * What the vise holds: the clamped item, a fitting laid on it waiting for the hammer, and whether the Archon's
 * Starforge Plate ({@link TinkersItems#STARFORGE_PLATE}) has been set on it to make it a Starforge (#2987). All go to
 * the client for the renderer.
 */
@KeepsState.Exempt("A worksite: a clamped item, a laid fitting, and any Starforge Plate; breaking it drops all.")
public class ViseBlockEntity extends BlockEntity implements com.cybersicilian.exile_core.part.Moves {
    /** The moving jaw (#1842): it closes on what is clamped and backs off when the vise is empty. */
    public static final int JAW = 0;
    private final com.cybersicilian.exile_core.part.PartState parts = new com.cybersicilian.exile_core.part.PartState(1);

    @Override
    public com.cybersicilian.exile_core.part.PartState parts() {
        return parts;
    }

    /** The vise's own state says: with something clamped the jaw is closed on it. */
    @Override
    public float want(int part) {
        return clamped.isEmpty() ? 0 : 1;
    }
    /** XP (in the fitter's skill) for a fitting seated; the first of each fitting counts five times. */
    static final double XP_PER_SEAT = 6.0;

    private ItemStack clamped = ItemStack.EMPTY;
    private ItemStack laid = ItemStack.EMPTY;
    private boolean starforge = false;
    /** Which Echo Cores are set in the Starforge: bit 0 the Fall's, 1 the Chord's, 2 the Voice's (#3454). */
    private int cores = 0;

    public ViseBlockEntity(BlockPos pos, BlockState state) {
        super(Vise.VISE_ENTITY.get(), pos, state);
    }

    public ItemStack clamped() {
        return clamped;
    }

    public ItemStack laid() {
        return laid;
    }

    public boolean isStarforge() {
        return starforge;
    }

    /** How many Echo Cores are set in it. */
    public int cores() {
        return Integer.bitCount(cores);
    }

    /**
     * Whether the Starforge works: the Archon's plate is set and it holds all three Echo Cores, one from each Echo
     * (docs/bosses/21-echoes.md § Drops; Ian, 2026-12-13, #3454).
     */
    public boolean lit() {
        return starforge && cores == (1 << TinkersItems.ECHO_CORES) - 1;
    }

    /** Sets an Echo Core in the Starforge. The plate goes on first, and it takes one core from each Echo, no second. */
    public boolean setCore(ServerPlayer player, ItemStack core) {
        int which = TinkersItems.echoCoreOf(core);
        if (which < 0) {
            Cue.no(player, worldPosition, Why.WRONG_TOOL);
            return false;
        }
        if (!starforge) { // a plain vise has nowhere to seat it: the plate comes first
            Cue.want(player, worldPosition, new ItemStack(TinkersItems.STARFORGE_PLATE.get()));
            return false;
        }
        if ((cores & 1 << which) != 0) {
            Cue.no(player, worldPosition, Why.DONE);
            return false;
        }
        cores |= 1 << which;
        core.consume(1, player);
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 0.8F + 0.2F * cores());
        if (lit()) level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.2F);
        Cue.done(player.serverLevel(), worldPosition);
        sync();
        return true;
    }

    /**
     * A trophy part or an Echo Glass offered to a Starforge that still lacks a core: shows the first core it wants
     * and answers true, so the use is not passed on as if the vise were plain.
     */
    boolean wantsCore(ServerPlayer player, ItemStack stack) {
        if (!starforge || lit() || clamped.isEmpty() || !laid.isEmpty()) return false;
        if (!StarforgeTransfer.canLay(clamped, stack) && !LineageTool.canLay(clamped, stack)) return false;
        for (int i = 0; i < TinkersItems.ECHO_CORES; i++) {
            if ((cores & 1 << i) == 0) {
                Cue.want(player, worldPosition, new ItemStack(TinkersItems.echoCore(i)));
                break;
            }
        }
        return true;
    }

    /** Sets the Archon's Starforge Plate on this vise, upgrading it into a Starforge (#2987). */
    public boolean setStarforge(ServerPlayer player, ItemStack plate) {
        if (starforge) {
            Cue.no(player, worldPosition, Why.DONE);
            return false;
        }
        if (!plate.is(TinkersItems.STARFORGE_PLATE.get())) {
            Cue.no(player, worldPosition, Why.WRONG_TOOL);
            return false;
        }
        starforge = true;
        plate.consume(1, player);
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.0F);
        level.playSound(null, worldPosition, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.6F, 1.2F);
        Cue.done(player.serverLevel(), worldPosition);
        sync();
        return true;
    }

    /** Whether a use with this stack does something: clamp it into the empty jaws, or lay it on what is clamped. */
    boolean takes(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (clamped.isEmpty()) {
            return !Vise.fitters(stack).isEmpty();
        }
        return laid.isEmpty() && (GunWear.mends(clamped, stack)
                || (lit() && StarforgeTransfer.canLay(clamped, stack))
                || (lit() && LineageTool.canLay(clamped, stack))
                || Vise.fitter(clamped, stack).isPresent());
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
        if (lit() && LineageTool.canLay(clamped, laid)) {   // the Starforge's second verb: wake a Lineage (#1175)
            Beats.beat(player, WorkBeat.STRIKE, "smithy");
            clamped = LineageTool.wake(clamped);
            laid = ItemStack.EMPTY;   // the Echo Glass is spent
            ExileXp.awardFirst(player, Skill.SMITHING, XP_PER_SEAT, "starforge:lineage");
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 0.7F);
            level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
            Cue.done(player.serverLevel(), worldPosition);
            sync();
            return true;
        }
        if (lit() && StarforgeTransfer.canLay(clamped, laid)) {   // Act 11 Starforge transfer (#2987)
            StarforgeTransfer.Outcome pre = StarforgeTransfer.check(clamped, laid);
            if (pre.ok()) {
                StarforgeTransfer.Outcome done = StarforgeTransfer.transfer(clamped, laid, player);
                if (done.result().isPresent()) {
                    Beats.beat(player, WorkBeat.STRIKE, "smithy");
                    clamped = done.result().get();
                    ExileXp.awardFirst(player, Skill.SMITHING, XP_PER_SEAT,
                            "starforge:" + done.lifted().map(ModifierId::toString).orElse(""));
                    ItemStack kept = laid;   // lift = copy: the trophy part keeps its verb and returns intact
                    laid = ItemStack.EMPTY;
                    if (!player.getInventory().add(kept)) {
                        player.drop(kept, false);
                    }
                    level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.1F);
                    level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
                    Cue.done(player.serverLevel(), worldPosition);
                    sync();
                    return true;
                }
                Cue.no(player, worldPosition, StarforgeTransfer.why(done.refusal().orElse(StarforgeTransfer.Refusal.NO_FUEL)));
                return false;
            }
            // Same-archetype part swaps (e.g. a melee trophy head onto a matching melee tool) still fall through to
            // StationWork; any other refusal (already starforged, or same archetype without a swap) fails with Cue.no.
            if (pre.refusal().orElseThrow() != StarforgeTransfer.Refusal.SAME_ARCHETYPE
                    || Vise.fitter(clamped, laid).isEmpty()) {
                Cue.no(player, worldPosition, StarforgeTransfer.why(pre.refusal().orElseThrow()));
                return false;
            }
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
        if (starforge) {
            out.add(new ItemStack(TinkersItems.STARFORGE_PLATE.get()));
            starforge = false;
        }
        for (int i = 0; i < TinkersItems.ECHO_CORES; i++) {
            if ((cores & 1 << i) != 0) out.add(new ItemStack(TinkersItems.echoCore(i)));
        }
        cores = 0;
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
        if (starforge) {
            tag.putBoolean("Starforge", true);
        }
        if (cores != 0) {
            tag.putInt("EchoCores", cores);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        clamped = ItemStack.parseOptional(registries, tag.getCompound("Clamped"));
        laid = ItemStack.parseOptional(registries, tag.getCompound("Laid"));
        starforge = tag.getBoolean("Starforge");
        cores = tag.getInt("EchoCores") & (1 << TinkersItems.ECHO_CORES) - 1;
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
