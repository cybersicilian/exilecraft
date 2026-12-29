package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Accessories;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.accessory.ArmorSlots;
import com.cybersicilian.exile_core.gear.WornShield;
import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.BodySlots;
import com.cybersicilian.exile_core.inventory.ExileInventoryMenu;
import com.cybersicilian.exile_core.inventory.PackRows;
import com.cybersicilian.exile_core.progress.CutItems;
import com.cybersicilian.exile_core.vanity.ClothesItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * GameTest only. Ask the actual empty survival menu, including its active-state, body and Curios checks.
 * Scan the loaded registry in batches. The default stack also covers items added in code without models.
 */
final class WearableAudit {
    private final GameTestHelper helper;
    private final Player player;
    private final ExileInventoryMenu menu;
    private final Iterator<Item> items = BuiltInRegistries.ITEM.iterator();
    private final List<String> missing = new ArrayList<>();
    private int checked;

    WearableAudit(GameTestHelper helper) {
        this.helper = helper;
        player = helper.makeMockPlayer(GameType.SURVIVAL);
        menu = new ExileInventoryMenu(0, player.getInventory(), AccessorySlots.column(player));
    }

    void scan() {
        for (int n = 0; n < 256 && items.hasNext(); n++) {
            Item item = items.next();
            ItemStack stack = item.getDefaultInstance();
            if (stack.isEmpty() || CutItems.cut(stack) || !item.isEnabled(player.level().enabledFeatures())) continue;
            String problem = problem(stack);
            if (problem != null) missing.add(BuiltInRegistries.ITEM.getKey(item) + " -> " + problem);
        }
        if (items.hasNext()) {
            helper.runAfterDelay(1, this::scan);
            return;
        }
        helper.assertTrue(checked > 0, "no wearables checked");
        helper.assertTrue(missing.isEmpty(), missing.size() + " missing slots among " + checked + " wearables: " + missing);
        helper.succeed();
    }

    private String problem(ItemStack stack) {
        if (stack.getItem() instanceof ClothesItem clothes) return vanity(stack, clothes.piece().place());
        if (stack.is(Vanity.VANITY_HEAD)) return vanity(stack, Place.HEAD);
        if (stack.is(Vanity.CAPES)) return vanity(stack, Place.CAPE);
        if (stack.is(Vanity.VANITY_ONLY)) return vanity(stack, Place.over(player.getEquipmentSlotForItem(stack)));
        if (PackRows.wornOnBack(stack) || declares(stack, "back")) return column(stack, "back");
        if (WornShield.isShield(stack)) return column(stack, Accessories.SHIELD);
        if (declares(stack, "spellbook")) return column(stack, "spellbook");

        EquipmentSlot slot = player.getEquipmentSlotForItem(stack);
        boolean body = slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
        if (stack.is(ArmorSlots.WORN_AS_ARMOR) || body && ArmorSlots.accepts(stack)) {
            checked++;
            int k = BodySlots.armourFor(player, stack);
            return body && k >= 0 && takes(menu.slots.get(ExileInventoryMenu.ARMOR + k), stack) ? null : "equipment " + slot;
        }

        // Check declared accessories independently of the pool predicate, so a broken bridge cannot hide a failure.
        boolean tagged = !stack.is(AccessoryPool.REFUSED) && (stack.is(AccessoryPool.EXTRA)
                || stack.getTags().anyMatch(t -> accessory(t.location())));
        if (tagged || AccessoryPool.fits(stack)) return column(stack, AccessoryPool.POOL);
        if (body) {
            // A working wearable must not silently become a picture in the vanity column.
            if (stack.getItem() instanceof ArmorItem || !(stack.getItem() instanceof net.minecraft.world.item.BlockItem)) {
                checked++;
                return "unrouted " + slot;
            }
            return vanity(stack, Place.over(slot));
        }
        return null;
    }

    private static boolean declares(ItemStack stack, String type) {
        return stack.getTags().anyMatch(tag -> tag.location().getPath().equals(type) && api(tag.location()));
    }

    private static boolean api(ResourceLocation id) {
        return id.getNamespace().equals("curios") || id.getNamespace().equals("accessories");
    }

    private static boolean accessory(ResourceLocation id) {
        return api(id) && Accessories.poolTakes(id.getPath());
    }

    private static boolean takes(Slot slot, ItemStack stack) {
        return slot.isActive() && !slot.hasItem() && slot.mayPlace(stack);
    }

    private String vanity(ItemStack stack, Place place) {
        checked++;
        for (Slot s : menu.slots) {
            if (s instanceof VanitySlot v && v.place() == place && takes(s, stack)) return null;
        }
        return "vanity " + place;
    }

    private String column(ItemStack stack, String type) {
        checked++;
        for (int k = 0; k < menu.accessories(); k++) {
            var place = menu.column().get(menu.placeOf(k));
            if (place.type().equals(type) && takes(menu.slots.get(ExileInventoryMenu.ACCESSORIES + k), stack)) return null;
        }
        return type;
    }
}
