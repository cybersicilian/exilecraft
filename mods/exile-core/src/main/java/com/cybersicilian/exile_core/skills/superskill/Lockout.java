package com.cybersicilian.exile_core.skills.superskill;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Industrialist's Lockout (#2421): crouch and use a name tag on a machine to hang it there; until the tag comes off,
 * nobody but you can work the machine or take it down (players, and the fake players machines use, alike). Crouch with
 * an empty hand to take your tag back; breaking your own tagged machine drops it. A machine is any block with a block
 * entity except the plain stores (chests, barrels, hoppers and the like), which have their own locks. The tag's owner
 * is kept by character ({@link Characters#id}) in the block entity's persistent data, so it lasts across restarts.
 */
public final class Lockout {
    public static final String LOCKOUT = "industrialist.lockout";
    /** The persistent-data key under which a tagged machine keeps its tag's owner. */
    static final String KEY = "exile_lockout";

    private Lockout() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Lockout::onUse);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Lockout::onBreak);
    }

    /** The block entity of a machine at {@code pos}, or null for no block entity or a plain store. */
    @Nullable
    static BlockEntity machine(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be == null || be instanceof RandomizableContainerBlockEntity ? null : be;
    }

    @Nullable
    static UUID owner(BlockEntity be) {
        CompoundTag d = be.getPersistentData();
        return d.hasUUID(KEY) ? d.getUUID(KEY) : null;
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        BlockEntity be = machine(level, e.getPos());
        if (be == null) return;
        UUID owner = owner(be);
        if (owner == null) {
            ItemStack held = p.getItemInHand(e.getHand());
            if (e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !held.is(Items.NAME_TAG) || !SuperPerks.has(p, LOCKOUT)) return;
            be.getPersistentData().putUUID(KEY, Characters.id(p));
            be.setChanged();
            held.consume(1, p);
            level.playSound(null, e.getPos(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 0.9F);
            Cue.show(p, e.getPos(), new ItemStack(Items.NAME_TAG));
            done(e);
            return;
        }
        if (!owner.equals(Characters.id(p))) {   // someone else's tag: it won't
            if (e.getHand() == InteractionHand.MAIN_HAND) Cue.no(p, e.getPos(), Why.OWNED);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        if (e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) return;
        be.getPersistentData().remove(KEY);
        be.setChanged();
        p.getInventory().placeItemBackInInventory(new ItemStack(Items.NAME_TAG));
        level.playSound(null, e.getPos(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8F, 1.1F);
        done(e);
    }

    private static void done(PlayerInteractEvent.RightClickBlock e) {
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Only the tag's owner takes a tagged machine down, and their tag drops with it. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getPlayer() instanceof ServerPlayer p)) return;
        BlockEntity be = machine(level, e.getPos());
        UUID owner = be == null ? null : owner(be);
        if (owner == null) return;
        if (!owner.equals(Characters.id(p))) {
            Cue.no(p, e.getPos(), Why.OWNED);
            e.setCanceled(true);
            return;
        }
        Block.popResource(level, e.getPos(), new ItemStack(Items.NAME_TAG));
    }
}
