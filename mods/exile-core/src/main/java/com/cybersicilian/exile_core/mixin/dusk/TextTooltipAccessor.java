package com.cybersicilian.exile_core.mixin.dusk;

import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The words of a card's line, for {@link com.cybersicilian.exile_core.ui.client.dusk.CardStack}. */
@Mixin(ClientTextTooltip.class)
public interface TextTooltipAccessor {
    @Accessor("text")
    FormattedCharSequence exile$text();
}
