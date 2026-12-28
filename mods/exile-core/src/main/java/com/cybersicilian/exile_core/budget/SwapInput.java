package com.cybersicilian.exile_core.budget;

import net.minecraft.world.item.crafting.Ingredient;

/** Read the inner ingredient only until Moonlight computes and owns a matching list. */
public interface SwapInput {
    Ingredient exile$uncachedInput();
}
