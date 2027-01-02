package com.cybersicilian.exile_core.gadget;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile.rules.gadget.Hooks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A grappling hook ({@link Hooks}): held in either hand; use throws the line, use again lets go ({@link Lines}). */
public final class HookItem extends Item implements OffhandUse.Tool {
    private final Hooks.Hook hook;

    public HookItem(Hooks.Hook hook, Properties props) {
        super(props);
        this.hook = hook;
    }

    public Hooks.Hook hook() { return hook; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) Lines.use(sp, this);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.exile_core.hook").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GOLD));
    }
}
