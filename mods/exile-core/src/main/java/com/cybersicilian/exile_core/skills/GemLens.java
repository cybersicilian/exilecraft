package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.power.thaumic.LensSpell;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A tuned gem is already a spell card. Its projectile uses the same school and price as a wand. */
public final class GemLens {
    private GemLens() {}

    public static LensSpell read(ItemStack item, ServerPlayer writer) {
        var cards = new GemCard();
        var payload = cards.read(item).orElse(null);
        if (payload == null || writer != null && payload.schools().stream().anyMatch(s -> !CircleGate.mayBind(writer, s)))
            return null;
        var template = item.copyWithCount(1);
        return new LensSpell(template, item.getHoverName().getString(), GemCard.MANA, payload.circle(), 20,
                LensSpell.Delivery.PROJECTILE, (caster, origin) -> cards.fire(caster, template.copy(), origin));
    }
}
