package com.cybersicilian.exile_core.accessory;

import com.cybersicilian.exile_core.inventory.PackRows;
import com.cybersicilian.exile_core.vanity.ClothesItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Armour slots hold armour (Ian, 29 Nov 2026): head, chest, legs and feet take only armour items (vanilla's and every
 * mod's {@link ArmorItem}, Tinkers' armour among them), disguise heads and {@code #exile_core:worn_as_armor}.
 * Other gear such as Create's goggles goes in the accessory pool: using
 * one puts it in a free accessory slot instead ({@link AccessoryPool#wear}). Packs go on the back ({@code BackSlot}).
 * The rule is read by vanilla's armour slots ({@code mixin/elytra/ArmorSlotElytraMixin}) and Exile's own inventory
 * ({@code inventory/BodySlots}).
 */
public final class ArmorSlots {
    /** Items that are not armour but may still be worn in an armour slot. */
    public static final TagKey<Item> WORN_AS_ARMOR = TagKey.create(Registries.ITEM, AccessoryRegistry.id("worn_as_armor"));

    private ArmorSlots() {}

    /** Whether an armour slot takes the stack. */
    public static boolean accepts(ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (PackRows.wornOnBack(stack)) return false;
        // The slot still checks canEquip. A skull-shaped decoration alone is no reason to accept it.
        return stack.getItem() instanceof ArmorItem || stack.is(WORN_AS_ARMOR)
                || stack.is(ItemTags.SKULLS) && !stack.is(AccessoryPool.REFUSED);
    }

    /** Using an equippable thing that isn't armour wears it as an accessory, never in an armour slot. */
    static void use(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        // Garments handle use themselves, swapping the previous look back into the hand.
        if (stack.getItem() instanceof ClothesItem) return;
        Equipable equipable = Equipable.get(stack);
        if (equipable == null || accepts(stack) || PackRows.wornOnBack(stack)) return;
        EquipmentSlot slot = equipable.getEquipmentSlot();
        if (!slot.isArmor()) return;
        Player player = event.getEntity();
        event.setCanceled(true);
        event.setCancellationResult(AccessoryPool.wear(player, stack)
                ? InteractionResult.sidedSuccess(player.level().isClientSide) : InteractionResult.FAIL);
    }
}
