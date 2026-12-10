package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.vanity.dye.DyeBlend;
import com.cybersicilian.exile_core.vanity.dye.DyeKind;
import com.cybersicilian.exile_core.vanity.dye.DyeProgram;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
import com.cybersicilian.exile_core.vanity.dye.WearableDyeItem;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

/**
 * The dye on one worn row, as drawn this frame: the shader look, and the colour a vertex gets (0xRRGGBB): a plain
 * dye's or a status dye's colour everywhere, a blend's by height ({@link #blend}). Under a shader pack the colour is
 * the whole look, as a tint (a kind's first colour).
 */
record RowDye(DyeLook look, int colour, @Nullable DyeBlend blend) {
    /** The colour at height {@code t} (0 bottom, 1 top of the row's range). */
    int at(float t) { return blend != null ? blend.at(t) : colour; }

    /** {@code dye} as worn by {@code wearer} (none: an item on its own, whose status dye shows its first colour), or null when it is no dye (an empty vial). */
    @Nullable
    static RowDye of(ItemStack dye, @Nullable LivingEntity wearer) {
        DyeColor plain = Dyes.plainColour(dye);
        if (plain != null) return new RowDye(DyeLook.VERTEX, plain.getTextureDiffuseColor() & 0xFFFFFF, null);
        DyeBlend blend = WearableDyeItem.blendOf(dye);
        Holder<DyeKind> kind = WearableDyeItem.kind(dye);
        if (kind != null) {
            DyeKind k = kind.value();
            int c = k.reads().isPresent() && wearer != null ? StatusReadings.colour(k, wearer) : k.colour(0);
            // A blend kind (a boss's dye, #1539) runs its own palette feet to head, as a crafted blend does.
            DyeBlend own = k.program() == DyeProgram.BLEND && k.colours().size() > 1 ? new DyeBlend(k.colours()) : null;
            return new RowDye(DyeLook.of(k), c, own);
        }
        return blend != null ? new RowDye(DyeLook.VERTEX, blend.colours().get(0), blend) : null;
    }
}
