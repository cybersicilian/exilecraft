package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Chiavellite's trait, Passkey (#3002; Ian 2026-12-11: "Chiavellite", the Iron Harrier's metal and the hangar key's):
 * the key that fits every lock. A tool with it, used on a block of {@link #LOCKS}
 * ({@code #exile_tinkers:passkey_locks}), turns the lock: an iron door or trapdoor swings as a wooden one does to a
 * hand, and a keyed barrier another mod registers through {@link #registerLock} (Exile Frontier's Cast Lock and hangar
 * lock, {@code compat/FrontierCompat}) opens with no key spent. Each lock turned costs the tool {@link #WEAR}
 * durability; a broken tool turns nothing. The modifier itself is data with no modules
 * ({@code tinkering/modifiers/passkey.json}); this is the part data can't say.
 */
public final class Passkey {
    public static final ModifierId PASSKEY = new ModifierId(ExileTinkers.id("passkey"));
    /** What a Passkey tool turns. */
    public static final TagKey<Block> LOCKS = TagKey.create(Registries.BLOCK, ExileTinkers.id("passkey_locks"));
    /** Durability a turned lock costs. */
    public static final int WEAR = 25;

    /** A keyed barrier of another mod: which blocks it is, and how it opens. */
    public interface Lock {
        void open(ServerLevel level, BlockPos pos, BlockState state);
    }

    private record Keyed(Predicate<BlockState> is, Lock lock) {}

    private static final List<Keyed> KEYED = new ArrayList<>();

    private Passkey() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Passkey::onUse);
    }

    /** Another mod's keyed barrier (it must also be in {@link #LOCKS}). */
    public static void registerLock(Predicate<BlockState> is, Lock lock) {
        KEYED.add(new Keyed(is, lock));
    }

    /** Whether {@code stack} is an unbroken tool with Passkey. */
    public static boolean on(ItemStack stack) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, PASSKEY) > 0 && !ToolStack.from(stack).isBroken();
    }

    /** Turns the lock at {@code pos}; false when the block is no lock a Passkey turns. */
    public static boolean turn(ServerLevel level, BlockPos pos, @Nullable Player by) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(LOCKS)) return false;
        for (Keyed k : KEYED) {
            if (k.is().test(state)) {
                k.lock().open(level, pos, state);
                return true;
            }
        }
        if (state.getBlock() instanceof DoorBlock door) {
            door.setOpen(by, level, state, pos, !state.getValue(DoorBlock.OPEN));
            return true;
        }
        if (state.getBlock() instanceof TrapDoorBlock) {
            boolean open = !state.getValue(TrapDoorBlock.OPEN);
            level.setBlock(pos, state.setValue(TrapDoorBlock.OPEN, open), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
                    SoundSource.BLOCKS, 1.0F, 1.0F);
            return true;
        }
        return false;
    }

    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || player instanceof FakePlayer || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!on(stack) || !turn(level, event.getPos(), player)) return;
        ToolDamageUtil.damageAnimated(ToolStack.from(stack), WEAR, player, InteractionHand.MAIN_HAND);
        player.swing(InteractionHand.MAIN_HAND, true);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
