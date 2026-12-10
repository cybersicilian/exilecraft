package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Lead's shielding verb (material roles: lead keeps mass, then shields; #828): armour lined with lead at the worktable
 * counts as Exile Core's {@code #exile_core:resonance_shielding}, so working Arcana machines builds Resonance sickness
 * at a tenth of the rate, and as {@code #exile_core:radiation_shielding}, so a fission dose lands at a tenth (#875).
 * One lined piece is enough, like any shielding item. The modifier itself is data
 * ({@code tinkering/modifiers/lead_lined.json}, no modules); the recipe is {@code recipe/modifiers/lead_lined.json}.
 * Putting a lined piece on fires the hint {@value #WORN} with the modifier id as its subject, the key the Act 8
 * Ender Dragon tab's {@code lead_lining} node waits on (#1408).
 */
public final class LeadLining {
    public static final ModifierId LEAD_LINED = new ModifierId(ExileTinkers.id("lead_lined"));
    /** Hint trigger fired when a lead-lined armour piece is put on (advancement criteria: {@code exile_core:hint}). */
    public static final String WORN = "exile_tinkers:lined";

    private LeadLining() {
    }

    public static void register() {
        SicknessSources.shielding(SicknessSources.RESONANCE_SHIELDING, LeadLining::wornBy);
        SicknessSources.shielding(SicknessSources.RADIATION_SHIELDING, LeadLining::wornBy);
        NeoForge.EVENT_BUS.addListener(LeadLining::onEquip);
    }

    private static void onEquip(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().isArmor() && lined(event.getTo())) {
            ExileHints.fire(player, WORN, ExileTinkers.id("lead_lined").toString());
        }
    }

    /** Whether any worn armour piece is lead-lined. */
    public static boolean wornBy(ServerPlayer player) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && lined(player.getItemBySlot(slot))) return true;
        }
        return false;
    }

    public static boolean lined(ItemStack stack) {
        return stack.getItem() instanceof IModifiable && ToolStack.isInitialized(stack)
                && ToolStack.from(stack).getModifierLevel(LEAD_LINED) > 0;
    }
}
