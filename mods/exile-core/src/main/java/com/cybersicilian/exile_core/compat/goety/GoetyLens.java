package com.cybersicilian.exile_core.compat.goety;

import com.Polarice3.Goety.api.items.magic.IFocus;
import com.Polarice3.Goety.api.items.magic.IWand;
import com.cybersicilian.exile_core.power.thaumic.LensSpell;
import net.minecraft.world.item.ItemStack;

public final class GoetyLens {
    private GoetyLens() {}

    public static LensSpell read(ItemStack stack) {
        ItemStack item = stack.getItem() instanceof IWand ? IWand.getFocus(stack) : stack;
        if (!(item.getItem() instanceof IFocus focus)) return null;
        var spell = focus.getSpell();
        if (spell == null) return null;
        var template = item.copyWithCount(1);
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem()).getPath();
        var delivery = switch (id) {
            case "vex_focus", "zombie_focus", "skeleton_focus", "wraith_focus", "phantom_focus", "blaze_focus",
                    "ice_golem_focus", "guardian_focus", "reaper_focus", "vanguard_focus", "blackguard_focus",
                    "ghast_focus", "watchling_focus", "blastling_focus", "snareling_focus", "sprite_focus",
                    "blizzard_focus", "lightning_focus", "thunderstorm_focus", "meteor_shower_focus" -> LensSpell.Delivery.END;
            default -> LensSpell.Delivery.PROJECTILE;
        };
        return new LensSpell(template, item.getHoverName().getString(), Math.max(1, spell.defaultSoulCost()),
                1, Math.max(20, spell.defaultSpellCooldown()), delivery, (caster, origin) -> {
            var stats = spell.defaultStats();
            if (!spell.conditionsMet(caster.serverLevel(), caster, stats)) return false;
            spell.SpellResult(caster.serverLevel(), caster, template.copy(), stats);
            return true;
        });
    }
}
