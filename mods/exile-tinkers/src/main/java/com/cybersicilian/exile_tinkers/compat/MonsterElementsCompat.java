package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.api.ElementSources;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;

/**
 * Hands {@link MonsterElements}' reads to Monster Expansion's element sources (#1471). The only class here that names
 * the port's types; loaded only when it is present.
 */
final class MonsterElementsCompat {
    private MonsterElementsCompat() {
    }

    static void register() {
        ElementSources.addWeaponElement(MonsterElementsCompat::weapon);
        ElementSources.addArmorResistance(MonsterElementsCompat::armour);
        ExileTinkers.LOGGER.info("Monster Expansion elements read from Tinkers modifiers");
    }

    static ElementSources.Element weapon(ItemStack stack) {
        MonsterElements.Hit hit = MonsterElements.weapon(stack);
        return switch (hit.kind()) {
            case FIRE -> new ElementSources.Element(DamageTypes.ElementType.FIRE, hit.damage());
            case ICE -> new ElementSources.Element(DamageTypes.ElementType.ICE, hit.damage());
            case NONE -> ElementSources.Element.NONE;
        };
    }

    static Map<DamageTypes.ElementType, Integer> armour(ItemStack stack) {
        Map<DamageTypes.ElementType, Integer> out = new EnumMap<>(DamageTypes.ElementType.class);
        int fire = MonsterElements.fireResist(stack);
        int ice = MonsterElements.iceResist(stack);
        if (fire != 0) out.put(DamageTypes.ElementType.FIRE, fire);
        if (ice != 0) out.put(DamageTypes.ElementType.ICE, ice);
        return out;
    }
}
