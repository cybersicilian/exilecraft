package com.cybersicilian.exile_tinkers.jewel;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apothic_attributes.api.ALObjects;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * An Apotheosis loot category for gem staves (#1515): any item in {@link GemStaves#STAVES}, its gems counting while it
 * is held in either hand. The quartz spell gems' class ({@code spell}: this and {@code exile_tinkers:accessory},
 * written by tools/progression/gen_gem_data.py) lets them set in a staff, where a school gem picks the bolt and every
 * spell gem gives its stat through electrum ({@code ResonantBonus}). Checked before the accessory category and
 * Apotheosis' own, so a staff is never claimed as a plain melee weapon.
 */
public final class GemStaffCategory {
    public static final ResourceLocation ID = ExileTinkers.id("gem_staff");
    /** Ahead of the accessory category (500) and Apotheosis' own (1000). */
    private static final int PRIORITY = 400;

    private GemStaffCategory() {
    }

    public static void register(RegisterEvent event) {
        event.register(Apoth.BuiltInRegs.LOOT_CATEGORY.key(), ID,
                () -> new LootCategory(GemStaves::isStaff, ALObjects.EquipmentSlotGroups.HAND, PRIORITY));
    }
}
