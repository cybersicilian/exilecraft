package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile_core.workshop.WorkshopRecipes;

/**
 * The dishes a Cook's Table can make (food tab: What a complex dish asks of the kitchen), from
 * {@code data/<ns>/exile/kitchen_recipes/*.json}, keyed by the dish item. The format is the workshops' one
 * ({@link WorkshopRecipes}): {@code needs} are the {@code exile_core:kitchen/<kind>} appliance kinds and {@code ring}
 * comes with Cooking level. Which dishes a player knows will come from research (Skills and perks tab); until then
 * every listed dish is known.
 */
public final class KitchenRecipes {
    public static final WorkshopRecipes INSTANCE = new WorkshopRecipes("exile/kitchen_recipes", "kitchen");

    private KitchenRecipes() {}
}
