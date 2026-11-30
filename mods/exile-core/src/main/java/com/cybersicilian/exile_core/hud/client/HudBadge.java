package com.cybersicilian.exile_core.hud.client;

import net.minecraft.world.item.ItemStack;

/**
 * One worn thing on the plate's side strip ({@link HudStrip}): its icon, how much it has left ({@code left}, 0..1, a
 * bar under the icon; {@link #NO_BAR} for things that don't wear), and the part of a cooldown still to run
 * ({@code cooldown}, 0..1, a darkening over the icon as on the hotbar). No words or numbers.
 */
public record HudBadge(ItemStack icon, float left, int barColour, float cooldown) {
    public static final float NO_BAR = -1f;

    /** Spent: Tinkers' gear stays on you broken at no durability left, so it reads as broken, not as missing. */
    public boolean broken() {
        return left == 0f;
    }

    /** A worn item: its durability as its own item bar reckons it, and its cooldown. */
    public static HudBadge worn(ItemStack stack, float cooldown) {
        if (!stack.isDamageableItem()) return new HudBadge(stack, NO_BAR, 0, cooldown);
        float left = 1f - stack.getDamageValue() / (float) Math.max(1, stack.getMaxDamage());
        return new HudBadge(stack, Math.max(0f, Math.min(1f, left)), stack.getBarColor(), cooldown);
    }
}
