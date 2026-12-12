package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.units.XpPrice;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.hollingsworth.arsnouveau.common.crafting.recipes.GlyphRecipe;
import com.hollingsworth.arsnouveau.common.items.Glyph;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * What scribing a glyph costs at the scribe's table (#2499, ledger {@code mechanic:glyph_xp_cost}). Ars charged XP
 * points by the glyph's tier: 27, 55 and 160. The pack has no XP, so every kept glyph recipe has {@code exp} 0 and the
 * price comes back in Resonance: those points priced as any XP screen's are ({@link XpPrice#forPoints}), paid from the
 * body's bar when the glyph is set ({@code mixin/compat/ars/ScribeActMixin}). Creative players pay nothing, as in Ars.
 */
public final class GlyphPrices {
    /** Ars' own points per glyph tier (tiers 1 to 3). */
    static final int[] POINTS = {27, 55, 160};

    private GlyphPrices() {}

    /** The Resonance a glyph of {@code tier} costs. */
    public static int price(int tier) {
        return XpPrice.forPoints(POINTS[Math.max(1, Math.min(POINTS.length, tier)) - 1]);
    }

    /** The Resonance {@code recipe}'s glyph costs: by its glyph's tier, or the first tier for anything else. */
    public static int price(GlyphRecipe recipe) {
        return price(recipe.output.getItem() instanceof Glyph g ? g.spellPart.getConfigTier().value : 1);
    }

    /**
     * Takes {@code recipe}'s price from {@code player}; whether they may scribe it. Short of Resonance, they are told
     * the price as Ars tells a player short of XP, and nothing is taken.
     */
    public static boolean pay(ServerPlayer player, GlyphRecipe recipe) {
        if (player.isCreative()) return true;
        int r = price(recipe);
        if (r <= 0 || ResonancePool.spend(player, r)) return true;
        com.cybersicilian.exile_core.cue.Cue.no(player, com.cybersicilian.exile_core.cue.Why.EMPTY);   // short of the glyph's Resonance
        return false;
    }
}
