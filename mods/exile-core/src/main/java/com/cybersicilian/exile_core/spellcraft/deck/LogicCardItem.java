package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Branch, Seek and Repeat cards (docs/progression/spellcraft.md, § 2a; #1477). A card is written at the Arcana bench
 * ({@link LogicCardWriting}, #1499). Its face shows its kind and its test's sigil ({@code client/LogicCardFace}), and
 * its name reads it ("Branch Card: Not Undead").
 */
public final class LogicCardItem extends Item {
    public LogicCardItem(Properties p) { super(p); }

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
