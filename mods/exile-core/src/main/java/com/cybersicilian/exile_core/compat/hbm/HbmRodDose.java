package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.hbm.ntm.rbmk.FuelRodItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * A carried RBMK rod doses by its burnup (#2821): the {@code carried} source in {@code exile/exposure/fuel_cycle.json}
 * naming state {@link #BURNUP} weighs each rod by the share of it burnt (a fuel rod) or bred (a breeder), read from the
 * rod's own saved state ({@link FuelRodItem#rodOf}). A fresh rod adds nothing to its kind's rate; a spent one adds the
 * fission products' rate. Loaded only with the port ({@link HbmCompat}).
 */
final class HbmRodDose {
    /** The state id the exposure data names. */
    static final ResourceLocation BURNUP = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "rbmk_burnup");

    private HbmRodDose() {}

    static void install() { SicknessSources.carriedState(BURNUP, HbmRodDose::burnup); }

    /** How far the rod in {@code stack} has burnt or bred, 0 (fresh) to 1 (spent or fully bred); 0 for anything else. */
    static double burnup(ItemStack stack) {
        if (!(stack.getItem() instanceof FuelRodItem)) return 0;
        return 1 - FuelRodItem.rodOf(stack).enrichment();
    }
}
