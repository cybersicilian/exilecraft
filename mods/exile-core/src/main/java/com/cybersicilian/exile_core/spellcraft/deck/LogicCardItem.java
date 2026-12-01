package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Branch, Seek and Repeat cards (docs/progression/spellcraft.md, § 2a; #1477). The card is written in the hand until
 * the Arcana bench lands: use turns its check to the next one on the list, sneak-use turns its setting (plain or
 * inverted; Repeat's count). The name reads the card ("Branch Card: Not Undead").
 */
public final class LogicCardItem extends Item {
    public LogicCardItem(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        LogicCard card = stack.get(DeckItems.LOGIC.get());
        if (card == null) return InteractionResultHolder.pass(stack);
        if (!level.isClientSide) {
            stack.set(DeckItems.LOGIC.get(), player.isShiftKeyDown() ? card.nextSetting() : card.nextCheck());
            level.playSound(null, player, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.2f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public Component getName(ItemStack stack) {
        LogicCard c = stack.get(DeckItems.LOGIC.get());
        if (c == null) return super.getName(stack);
        Component check = Component.translatable("spellcraft.exile_core.check." + id(c.check()));
        if (c.inverted()) check = Component.translatable("spellcraft.exile_core.check.not", check);
        return Component.translatable("item.exile_core.logic_card." + id(c.kind()), check, c.count());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        LogicCard c = stack.get(DeckItems.LOGIC.get());
        if (c == null) return;
        lines.add(Component.translatable("item.exile_core.logic_card." + id(c.kind()) + ".desc")
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.exile_core.logic_card.write").withStyle(ChatFormatting.DARK_GRAY));
    }

    static String id(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }
}
