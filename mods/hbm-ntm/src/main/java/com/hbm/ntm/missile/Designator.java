package com.hbm.ntm.missile;

import com.hbm.ntm.Signal;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The target designator (#2528; upstream {@code ItemDesignator}): used, it sends its beam up to {@link #BEAM} blocks and
 * marks the block it meets; used on a launch pad, it hands the pad that mark. Far targets come from a map: the mark is
 * plain item data ({@link #TARGET} in custom data), which the pack's Ledger map writes when a player picks a place on it.
 * Sneak-used in the air, it clears.
 */
public final class Designator extends Item {
    /** Blocks the beam reaches. */
    public static final int BEAM = 512;
    /** The custom-data key holding the marked block (a packed {@link BlockPos}). */
    public static final String TARGET = "hbm_target";

    public Designator(Properties props) { super(props); }

    /** The block {@code stack} marks, or {@code null}. */
    public static @Nullable BlockPos target(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(TARGET) ? BlockPos.of(tag.getLong(TARGET)) : null;
    }

    /** Marks {@code pos} on {@code stack} (null clears). */
    public static void mark(ItemStack stack, @Nullable BlockPos pos) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (pos == null) tag.remove(TARGET);
            else tag.putLong(TARGET, pos.asLong());
        });
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (player.isShiftKeyDown()) {
            mark(stack, null);
            // Cleared: a low click in the hand. The tooltip says "No mark"; the pack shows no action-bar text.
            level.playSound(null, player.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.8f, 0.6f);
            return InteractionResultHolder.consume(stack);
        }
        HitResult hit = player.pick(BEAM, 0f, false);
        if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = b.getBlockPos();
            mark(stack, pos);
            // Marked: a red flare on the spot, seen from here, and a ping in the hand; the tooltip keeps the figures.
            if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) Signal.mark(sl, sp, pos);
        } else if (level instanceof ServerLevel sl) {
            Signal.no(sl, player.getEyePosition().add(player.getLookAngle())); // the beam met nothing in reach
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        BlockPos pos = target(stack);
        lines.add(pos == null ? Component.translatable("hbm.designator.none").withStyle(ChatFormatting.GRAY)
                : Component.translatable("hbm.designator.target", pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GOLD));
    }
}
