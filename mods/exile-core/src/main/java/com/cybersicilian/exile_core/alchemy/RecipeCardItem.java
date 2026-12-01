package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyRecipeCard;
import com.cybersicilian.exile.rules.alchemy.AlchemyStep;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A recipe card (Alchemy tab, "Learning the map"): written at the cauldron from paper once a brew is made; used on a
 * cauldron of the same base it repeats the brew without steering, taking its ingredients from your inventory. The
 * repeat itself is {@link AlchemistCauldronBlockEntity#repeat}, which a remembered recipe uses too (#1220); a
 * remembered recipe can also be written out to a card from the Ledger.
 */
public class RecipeCardItem extends Item {
    public RecipeCardItem(Properties props) { super(props); }

    /** A card item holding this recipe. */
    public static ItemStack stack(AlchemyRecipeCard card) {
        ItemStack out = new ItemStack(AlchemyRegistry.RECIPE_CARD.get());
        out.set(AlchemyRegistry.CARD.get(), new AlchemyComponents.Card(card.mapId(), AlchemyStep.encodeAll(card.steps()),
                card.kind().id(), card.effectIds()));
        return out;
    }

    /** The recipe a card's data holds; throws {@link IllegalArgumentException} when its steps don't parse. */
    public static AlchemyRecipeCard read(AlchemyComponents.Card card) {
        return new AlchemyRecipeCard(card.map(), AlchemyStep.decodeAll(card.steps()),
                BrewKind.byId(card.kind()).orElse(BrewKind.DRAUGHT), card.effects());
    }

    @Override
    public Component getName(ItemStack stack) {
        AlchemyComponents.Card card = stack.get(AlchemyRegistry.CARD.get());
        if (card == null || card.effects().isEmpty()) return super.getName(stack);
        return Component.translatable("exile_core.alchemy.card_name",
                Component.translatable("exile_core.alchemy.effect." + card.effects().get(0)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        AlchemyComponents.Card card = stack.get(AlchemyRegistry.CARD.get());
        if (card == null) return;
        lines.add(Component.translatable("exile_core.alchemy.card_base", Component.translatable("exile_core.alchemy.map." + card.map()))
                .withStyle(ChatFormatting.GRAY));
        for (String e : card.effects()) {
            lines.add(Component.translatable("exile_core.alchemy.effect." + e).withStyle(ChatFormatting.BLUE));
        }
        lines.add(Component.translatable("exile_core.alchemy.card_steps", card.steps().size()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
