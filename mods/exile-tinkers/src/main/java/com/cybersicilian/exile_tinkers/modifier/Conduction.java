package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.world.weather.SkyHooks;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.IMaterialRegistry;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialManager;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Tinkers gear in Exile Core's storm lightning (#876, SkyHooks). A worn or held Tinkers piece with any part of a
 * material in {@code #exile_tinkers:conductive} (the metals; data) counts as one exposed metal piece. A piece with
 * the {@code exile_tinkers:lightning_rod} modifier (copper's verb: it carries the charge; a lightning rod and two
 * copper ingots on a helmet) draws the strike to the rod, so it lands harmlessly. The modifier itself is data
 * ({@code tinkering/modifiers/lightning_rod.json}, no modules).
 */
public final class Conduction {
    public static final TagKey<IMaterial> MATERIALS = MaterialManager.getTag(ExileTinkers.id("conductive"));
    public static final ModifierId LIGHTNING_ROD = new ModifierId(ExileTinkers.id("lightning_rod"));

    private Conduction() {
    }

    public static void register() {
        SkyHooks.conductors(Conduction::metalPieces);
        SkyHooks.conductiveItems(Conduction::conducts);
        SkyHooks.rods(Conduction::carriesRod);
    }

    /** Worn and held Tinkers pieces with a conductive part. */
    public static int metalPieces(ServerPlayer player) {
        return count(player, Conduction::conducts);
    }

    public static boolean carriesRod(ServerPlayer player) {
        return count(player, s -> tool(s) && ToolStack.from(s).getModifierLevel(LIGHTNING_ROD) > 0) > 0;
    }

    public static boolean conducts(ItemStack stack) {
        if (!tool(stack)) return false;
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        for (MaterialVariant m : ToolStack.from(stack).getMaterials().getList()) {
            if (registry.isInTag(m.getId(), MATERIALS)) return true;
            if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED && com.cybersicilian.exile_tinkers.forge.ComponentMaterials
                    .of(m.getId().toString()).filter(part->part.conductivity()>=.2).isPresent()) return true;
        }
        return false;
    }

    private static boolean tool(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof IModifiable && ToolStack.isInitialized(stack);
    }

    private static int count(ServerPlayer player, Predicate<ItemStack> test) {
        int n = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) if (test.test(player.getItemBySlot(slot))) n++;
        return n;
    }
}
