package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Branch, Seek and Repeat cards (docs/progression/spellcraft.md, § 2a; #1477). A card is written at the Arcana bench
 * ({@link LogicCardWriting}, #1499). Its face shows its kind and its test's sigil ({@code client/LogicCardFace}), and
 * its name reads it ("Branch Card: Not Undead").
 */
public final class LogicCardItem extends Item {
    /** Installed by LogicCardFace only on clients. Using the card in the air leaves the worktop gestures intact. */
    public static Consumer<InteractionHand> openPicker = hand -> {};

    public LogicCardItem(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.has(DeckItems.LOGIC.get()) || player.isSpectator() || !DeckLaying.atBench(player))
            return InteractionResultHolder.pass(stack);
        if (level.isClientSide) openPicker.accept(hand);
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
        lines.add(Component.translatable("spellcraft.exile_core.check." + id(c.check())
                + (c.inverted() ? ".inverted" : ".desc"))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.exile_core.logic_card.choose").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("item.exile_core.logic_card.write").withStyle(ChatFormatting.DARK_GRAY));
    }

    static String id(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }
}
