package com.cybersicilian.exile_core.recipes.page;

import static com.cybersicilian.exile_core.recipes.page.Paper.*;

import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.Things;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/**
 * The Cook's Table (food tab: What a complex dish asks of the kitchen): the dish's ingredients, the appliances the
 * kitchen around the table must hold ({@code exile_core:kitchen/<kind>} block tags), the grid ring it needs (which
 * comes with Cooking) and the time.
 */
final class KitchenPages {
    private KitchenPages() {}

    static final class Dish extends Page {
        private final WorkshopRecipes.Recipe recipe;
        private final List<Things> ings = new ArrayList<>();
        private final List<Things> appliances = new ArrayList<>();
        private final List<Things> byproducts = new ArrayList<>();
        private final Things output;
        /** The appliance tags' prefix: {@code kitchen/} for the Cook's Table, {@code workshop/<domain>/} for the others. */
        private final String kindPrefix;

        /** A Cook's Table dish. */
        Dish(PageKind category, WorkshopRecipes.Recipe recipe) {
            this(category, recipe, new ItemStack(ExileFood.COOKS_TABLE_ITEM.get()), "kitchen/");
        }

        /** Any workshop's recipe, made at {@code table}. */
        Dish(PageKind category, WorkshopRecipes.Recipe recipe, ItemStack table, String kindPrefix) {
            super(category, recipe.id().withPrefix("/" + recipe.domain() + "/"), 150, 64);
            this.recipe = recipe;
            this.kindPrefix = kindPrefix;
            for (WorkshopRecipes.Ingredient i : recipe.ingredients()) {
                Things e = i.tag() != null ? Things.of(i.tag(), i.count())
                        : i.item() != null ? Things.of(i.item(), i.count()) : Things.EMPTY;
                if (!e.isEmpty()) ings.add(e);
            }
            for (String kind : recipe.needs()) {
                Things blocks = blocks(TagKey.create(Registries.BLOCK, Paper.id(kindPrefix + kind)));
                if (!blocks.isEmpty()) appliances.add(blocks);
            }
            this.output = Things.of(recipe.result());
            for (WorkshopRecipes.Out b : recipe.byproducts()) byproducts.add(Things.of(b.stack()));
            inputs.addAll(ings);
            catalysts.add(Things.of(table));
            catalysts.addAll(appliances);
            outputs.add(output);
            outputs.addAll(byproducts);
            this.height = 66 + textHeight(line(), 142) + 2;
        }

        private Component line() {
            return tr(kindPrefix.equals("kitchen/") ? "kitchen.line" : "workshop.line", recipe.ring(), recipe.ring(), recipe.ring(), time((int) Math.round(recipe.seconds() * 20)));
        }

        @Override
        protected void draw(PageSheet w) {
            for (int i = 0; i < Math.min(ings.size(), 6); i++) w.addSlot(ings.get(i), 4 + (i % 3) * 18, 4 + (i / 3) * 18);
            w.addTexture(Plate.EMPTY_ARROW, 62, 13);
            w.addSlot(output, 92, 9).large(true);
            for (int i = 0; i < Math.min(byproducts.size(), 2); i++) w.addSlot(byproducts.get(i), 124, 4 + i * 18);
            int x = 4;
            for (int i = 0; i < recipe.needs().size() && i < appliances.size(); i++) {
                String kind = recipe.needs().get(i);
                w.addSlot(appliances.get(i), x, 44).catalyst(true)
                        .appendTooltip(Component.translatable("exile_core.recipes." + kindPrefix.replace('/', '.') + "kind." + kind));
                x += 18;
            }
            inkWrapped(w, line(), 4, 66, 142, FADED);
        }
    }
}
