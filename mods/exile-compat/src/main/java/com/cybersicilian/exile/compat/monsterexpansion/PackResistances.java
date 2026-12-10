package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile_core.resist.Resistances;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.saksolm.monsterexpansion.api.ElementSources;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;

/**
 * The pack's resistances against Monster Expansion's elements (#1471). What a wearer resists of fire and cold in Exile
 * Core's pips (worn armour and clothes, Tinkers materials, a brewed draught, a player's affinity) also resists the
 * port's FIRE and ICE hits, at the share Core itself lets land: +1 pip lets half through (50%), +3 a fifth (80%), -1
 * one and a half (-50%). A hit Core already resisted by its damage type counts nothing here, so no harm is cut twice.
 */
public final class PackResistances {
    private PackResistances() {}

    public static void install() {
        ElementSources.addWornResistance(PackResistances::resist);
    }

    static int resist(LivingEntity wearer, DamageSource source, DamageTypes.ElementType element) {
        Resist r = switch (element) {
            case FIRE -> Resist.FIRE;
            case ICE -> Resist.COLD;
            case NONE -> null;
        };
        if (r == null || Resistances.against(source) != null) return 0;
        return percent(Resistances.lands(wearer, r));
    }

    /** Monster Expansion's percent for a share that lands. */
    static int percent(double lands) {
        return (int) Math.round((1.0 - lands) * 100.0);
    }
}
