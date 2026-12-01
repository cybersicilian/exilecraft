package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apothic_attributes.api.ALObjects;
import dev.shadowsoffire.apothic_attributes.compat.CurioEquipmentSlot;
import dev.shadowsoffire.apothic_attributes.modifiers.EntityEquipmentSlot;
import dev.shadowsoffire.apothic_attributes.modifiers.EntitySlotGroup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * An Apotheosis loot category for accessories, so they roll affixes and rarity, take gems and reforge like gear
 * (design: Accessories, Affixes). Every accessory that fits Exile Core's pool belongs ({@link AccessoryPool#fits}, so
 * any mod's accessory joins with no data), plus {@code #exile_tinkers:accessories}, minus
 * {@code #exile_tinkers:no_affixes} (worn tools such as wireless terminals, and cosmetics). Affixes that fit list
 * {@code exile_tinkers:accessory} in their categories (data/exile_tinkers/affixes/accessory).
 *
 * <p>Affixes count only while the accessory is worn: in the pool ({@code curio}) or as a combined accessory's part
 * ({@code fused}). Apothic Attributes reads affixes from a Curios slot only when that slot type is registered as an
 * equipment slot with a slot group of the same id, so this registers both, and the category's group is the two.
 * Without Curios the group falls back to "any".
 */
public final class AccessoryCategory {
    public static final ResourceLocation ID = ExileTinkers.id("accessory");
    public static final TagKey<Item> ACCESSORIES = TagKey.create(Registries.ITEM, ExileTinkers.id("accessories"));
    public static final TagKey<Item> NO_AFFIXES = TagKey.create(Registries.ITEM, ExileTinkers.id("no_affixes"));
    /** Checked before Apotheosis' own categories (which sit at 1000). */
    private static final int PRIORITY = 500;

    private static final ResourceKey<Registry<EntityEquipmentSlot>> SLOTS = ResourceKey.createRegistryKey(ALObjects.BuiltInRegs.ENTITY_EQUIPMENT_SLOT.key().location());
    private static final ResourceKey<Registry<EntitySlotGroup>> GROUPS = ResourceKey.createRegistryKey(ALObjects.BuiltInRegs.ENTITY_SLOT_GROUP.key().location());
    private static final DeferredHolder<EntityEquipmentSlot, EntityEquipmentSlot> POOL =
            DeferredHolder.create(SLOTS, ExileTinkers.id(AccessoryPool.POOL));
    private static final DeferredHolder<EntityEquipmentSlot, EntityEquipmentSlot> PARTS =
            DeferredHolder.create(SLOTS, ExileTinkers.id(AccessoryPool.FUSED));
    private static final EntitySlotGroup WORN = new EntitySlotGroup(ID, HolderSet.direct(POOL, PARTS));

    private AccessoryCategory() {
    }

    /**
     * Worn armour and heads fit the Curios pool too, but they roll as armour in Apotheosis' own categories; claiming them
     * here gave them accessory affixes and logged a failed loot rule every few seconds for player heads (#1320).
     */
    static boolean isAccessory(ItemStack stack) {
        return (AccessoryPool.fits(stack) || stack.is(ACCESSORIES)) && !stack.is(NO_AFFIXES) && !isArmour(stack);
    }

    private static boolean isArmour(ItemStack stack) {
        Equipable worn = Equipable.get(stack);
        return worn != null && worn.getEquipmentSlot().isArmor();
    }

    public static void register(RegisterEvent event) {
        boolean curios = ModList.get().isLoaded("curios");
        if (curios) {
            event.register(SLOTS, helper -> {
                helper.register(POOL.getId(), new CurioEquipmentSlot(AccessoryPool.POOL));
                helper.register(PARTS.getId(), new CurioEquipmentSlot(AccessoryPool.FUSED));
            });
            event.register(GROUPS, helper -> {
                helper.register(POOL.getId(), new EntitySlotGroup(POOL.getId(), HolderSet.direct(POOL)));
                helper.register(PARTS.getId(), new EntitySlotGroup(PARTS.getId(), HolderSet.direct(PARTS)));
                helper.register(ID, WORN);
            });
        }
        EntitySlotGroup slots = curios ? WORN : ALObjects.EquipmentSlotGroups.ANY;
        event.register(Apoth.BuiltInRegs.LOOT_CATEGORY.key(), ID,
                () -> new LootCategory(AccessoryCategory::isAccessory, slots, PRIORITY));
    }
}
