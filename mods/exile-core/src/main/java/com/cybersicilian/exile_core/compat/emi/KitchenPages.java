package com.cybersicilian.exile_core.compat.emi;

import static com.cybersicilian.exile_core.compat.emi.ExileEmi.*;

import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.kitchen.KitchenRecipes;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;

/**
 * The Cook's Table (food tab: What a complex dish asks of the kitchen): the dish's ingredients, the appliances the
 * kitchen around the table must hold ({@code exile_core:kitchen/<kind>} block tags), the grid ring it needs (which
 * comes with Cooking) and the time.
 */
final class KitchenPages {
    private KitchenPages() {}

    static final class Dish extends Page {
        private final KitchenRecipes.Recipe recipe;
        private final List<EmiIngredient> ings = new ArrayList<>();
        private final List<EmiIngredient> appliances = new ArrayList<>();
        private final EmiStack output;

        Dish(EmiRecipeCategory category, KitchenRecipes.Recipe recipe) {
            super(category, recipe.id().withPrefix("/cooks_table/"), 150, 64);
            this.recipe = recipe;
            for (KitchenRecipes.Ingredient i : recipe.ingredients()) {
                EmiIngredient e = i.tag() != null ? EmiIngredient.of(i.tag(), i.count())
                        : i.item() != null ? EmiStack.of(i.item(), i.count()) : EmiStack.EMPTY;
                if (!e.isEmpty()) ings.add(e);
            }
            for (String kind : recipe.needs()) {
                EmiIngredient blocks = blocks(TagKey.create(Registries.BLOCK, id("kitchen/" + kind)));
                if (!blocks.isEmpty()) appliances.add(blocks);
            }
            this.output = EmiStack.of(recipe.result());
            inputs.addAll(ings);
            catalysts.add(EmiStack.of(ExileFood.COOKS_TABLE_ITEM.get()));
            catalysts.addAll(appliances);
            outputs.add(output);
            this.height = 66 + textHeight(line(), 142) + 2;
        }

        private Component line() {
            return tr("kitchen.line", recipe.ring(), recipe.ring(), recipe.ring(), time((int) Math.round(recipe.seconds() * 20)));
        }

        @Override
        protected void draw(WidgetHolder w) {
            for (int i = 0; i < Math.min(ings.size(), 6); i++) w.addSlot(ings.get(i), 4 + (i % 3) * 18, 4 + (i / 3) * 18);
            w.addTexture(EmiTexture.EMPTY_ARROW, 62, 13);
            w.addSlot(output, 92, 9).large(true).recipeContext(this);
            int x = 4;
            for (int i = 0; i < recipe.needs().size() && i < appliances.size(); i++) {
                String kind = recipe.needs().get(i);
                w.addSlot(appliances.get(i), x, 44).catalyst(true)
                        .appendTooltip(Component.translatable("exile_core.emi.kitchen.kind." + kind));
                x += 18;
            }
            inkWrapped(w, line(), 4, 66, 142, FADED);
        }
    }
}
