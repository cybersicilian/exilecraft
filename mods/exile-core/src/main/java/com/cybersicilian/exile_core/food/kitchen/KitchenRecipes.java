package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile_core.recipes.Patterns;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * The dishes a Cook's Table can make (food tab: What a complex dish asks of the kitchen), from
 * {@code data/<ns>/exile/kitchen_recipes/*.json}, keyed by the dish item. The format is the workshops' one
 * ({@link WorkshopRecipes}): {@code needs} are the {@code exile_core:kitchen/<kind>} appliance kinds, {@code ring}
 * scales the time saved by practice, and optional {@code pattern} gates tiered dishes behind world research or character-learned
 * patterns (#3326).
 */
public final class KitchenRecipes {
    public static final WorkshopRecipes INSTANCE = new WorkshopRecipes("exile/kitchen_recipes", "kitchen");

    private KitchenRecipes() {}

    /** Whether {@code cook} (null: world research only) knows {@code r}'s pattern, or {@code r} needs none. */
    public static boolean knows(@Nullable Level level, @Nullable UUID cook, WorkshopRecipes.Recipe r) {
        if (r.pattern() == null) return true;
        return level instanceof ServerLevel sl && Patterns.knowsDish(sl.getServer(), cook, r.pattern());
    }
}
