package com.cybersicilian.exile_core.mixin.compat.ie;

import blusunrize.immersiveengineering.common.items.CoresampleItem;
import com.cybersicilian.exile_core.skills.FightSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Exploration's Core Samples (#2421, Ian's card "Read the drill"): Immersive Engineering's core sample shows how rich
 * each vein is (IE's saturation and the yield left before it runs dry) only to a holder; anyone else reads which
 * minerals are there and their share. Both the sample in hand and the one set on the ground write their lines through
 * {@code CoresampleItem.getCoresampleInfo}, whose first flag adds those richness lines (IE passes true for the item,
 * false for the block); this sets it from the perk, which the client knows from {@link FightSync}. Tooltips are drawn
 * on the client; anywhere else the set is empty and the lines stay off. Applied only with IE; {@code require = 0}.
 */
@Mixin(value = CoresampleItem.class, remap = false)
abstract class CoresampleRichnessMixin {
    @ModifyVariable(method = "getCoresampleInfo", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static boolean exile$richness(boolean showYield) {
        return FightSync.clientHas(FightSync.CORE_SAMPLES);
    }
}
