package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_core.skills.SettlePerks;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.function.Predicate;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The respirator (#935): a filter pad set in a Tinkers helmet at the worktable, so the mask is part of the helmet you
 * already wear (rule 6: the pack's gear is Tinkers). The helmet then counts as Exile Core's
 * {@code #exile_core:respirators}, which is what smoke, soot, ash air and sour rain ask about before they build lung
 * sickness ({@code exile/exposure/core.json}). It is the same seam lead lining uses ({@link LeadLining}); the modifier
 * itself is data ({@code tinkering/modifiers/respirator.json}, no modules) and the recipe is
 * {@code recipe/modifiers/respirator.json}: charcoal, the filter, packed between wool and leather.
 * Only the helmet counts: a filter over the face, not a lining.
 * It counts as {@code #exile_core:dust_masks} against mining dust and joins Create Big Cannons' own gas mask checks.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class Respirator {
    static final String GAS_MASK = "rbasamoyai.createbigcannons.equipment.gas_mask.GasMaskItem";
    public static final ModifierId RESPIRATOR = new ModifierId(ExileTinkers.id("respirator"));

    private Respirator() {
    }

    public static void register() {
        SicknessSources.shielding(SicknessSources.RESPIRATORS, Respirator::wornBy);
        SicknessSources.shielding(SettlePerks.DUST_MASKS, Respirator::wornBy);
    }

    /** CBC is optional. Append our check on the main thread, after parallel setup of the mods. */
    @SubscribeEvent
    public static void registerGasMask(FMLCommonSetupEvent event) {
        if (!ModList.get().isLoaded("createbigcannons")) return;
        event.enqueueWork(() -> {
            try {
                Predicate<LivingEntity> filter = Respirator::wornBy;
                Class.forName(GAS_MASK).getMethod("addIsWearingPredicate", Predicate.class).invoke(null, filter);
            } catch (ReflectiveOperationException e) {
                ExileTinkers.LOGGER.warn("Could not register the respirator with Create Big Cannons", e);
            }
        });
    }

    /** Whether the helmet {@code entity} wears carries the filter. */
    public static boolean wornBy(LivingEntity entity) {
        return fitted(entity.getItemBySlot(EquipmentSlot.HEAD));
    }

    public static boolean fitted(ItemStack stack) {
        return stack.getItem() instanceof IModifiable && ToolStack.isInitialized(stack)
                && ToolStack.from(stack).getModifierLevel(RESPIRATOR) > 0;
    }
}
