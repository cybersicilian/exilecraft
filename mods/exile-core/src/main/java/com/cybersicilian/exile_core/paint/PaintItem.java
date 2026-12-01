package com.cybersicilian.exile_core.paint;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * A pot of paint ({@code exile_core:paint}, docs/dyes.md § Paint): one item for every paint, its {@link PaintKind} in
 * the {@code exile_core:paint} component, 32 uses as its durability (the bar is the paint left, in the paint's
 * colour). Brush, roller and sprayer in one (design call 16): use on a block paints it; sneak-use paints the clicked
 * block and its eight neighbours in that face's plane; in the off hand it paints each block you place
 * ({@link PaintUse}). It acts before the block's own use, so a chest or a door is painted, not opened.
 */
public class PaintItem extends Item {
    public static final int USES = 32;

    public PaintItem(Properties props) { super(props); }

    public static ItemStack of(PaintKind kind) {
        ItemStack s = new ItemStack(Paints.PAINT.get());
        s.set(Paints.KIND.get(), kind);
        return s;
    }

    @Nullable
    public static PaintKind kind(ItemStack s) { return s.get(Paints.KIND.get()); }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        PaintKind kind = kind(stack);
        Player player = ctx.getPlayer();
        BlockPos pos = ctx.getClickedPos();
        if (kind == null || player == null || ctx.getLevel().getBlockState(pos).isAir()) return InteractionResult.PASS;
        if (ctx.getLevel() instanceof ServerLevel level) {
            List<BlockPos> targets = player.isSecondaryUseActive() ? PaintUse.roller(pos, ctx.getClickedFace()) : List.of(pos);
            PaintUse.paint(level, targets, kind, player, ctx.getHand());
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide());
    }

    @Override
    public Component getName(ItemStack stack) {
        PaintKind k = kind(stack);
        return k == null ? super.getName(stack) : Component.translatable(k.langKey());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        PaintKind k = kind(stack);
        return k == null ? super.getBarColor(stack) : k.liquid() & 0xFFFFFF;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) { return false; }
}
