package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

public final class PaverItem extends Item {
    public PaverItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getClickedFace() != Direction.UP || ctx.getPlayer() == null) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!(ctx.getLevel() instanceof ServerLevel level) || !(ctx.getPlayer() instanceof ServerPlayer player))
            return InteractionResult.FAIL;
        BlockPos at = ctx.getClickedPos().above();
        AsphaltPaver paver = new AsphaltPaver(CommonsRegistries.PAVER.get(), level);
        paver.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, player.getDirection().toYRot(), 0);
        var bounds = paver.getBoundingBox();
        if (!level.hasChunksAt(at.offset(-1, 0, -1), at.offset(1, 0, 1))
                || !level.getWorldBorder().isWithinBounds(bounds) || !level.noCollision(paver)
                || !level.getEntities(paver, bounds).isEmpty() || !level.mayInteract(player, at)
                || !level.getBlockState(ctx.getClickedPos()).isFaceSturdy(level, ctx.getClickedPos(), Direction.UP)
                || !player.mayUseItemAt(ctx.getClickedPos(), Direction.UP, ctx.getItemInHand())
                || !level.addFreshEntity(paver)) {
            Cue.no(player, at, Why.PLACE);
            return InteractionResult.FAIL;
        }
        if (!player.isCreative()) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        for (String line : List.of(".tip", ".pack"))
            tooltip.add(Component.translatable(getDescriptionId() + line).withStyle(ChatFormatting.GRAY));
    }
}
