package com.cybersicilian.exile_legends.storied;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_legends.hooks.ChronicleHooks;
import com.cybersicilian.exile_legends.hooks.PlaceNames;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * How items gather their stories: a skilled maker signs what they craft, notable kills (bosses, and anything with a
 * name of its own) are added to the weapon that made them and to boss-fight armour, and whoever wields a storied
 * item is remembered. After {@link Story#NAME_AFTER} notable kills the item earns a name. Events only; no ticking,
 * and no stat ever changes.
 */
public final class StoriedEvents {
    private StoriedEvents() {}

    /** Tools, weapons and armour: anything that wears with use. */
    public static boolean eligible(ItemStack stack) {
        return !stack.isEmpty() && stack.isDamageableItem();
    }

    static MakerRule.Kind kind(ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor && armor.getMaterial().value() == ArmorMaterials.LEATHER.value()) {
            return MakerRule.Kind.LEATHER_ARMOR;
        }
        if (stack.getItem() instanceof ProjectileWeaponItem) return MakerRule.Kind.RANGED;
        return MakerRule.Kind.OTHER;
    }

    public static Story story(ItemStack stack) {
        Story s = stack.get(StoriedInit.STORY.get());
        return s == null ? Story.EMPTY : s;
    }

    @SubscribeEvent
    public static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getCrafting();
        if (stack.isEmpty()) stack = shiftClicked(player, event.getInventory());
        sign(player, stack);
    }

    /**
     * Made outside the crafting grid (#3049): anything that hands a player a result calls {@code ItemStack.onCraftedBy}
     * ({@code mixin.compat.MadeByMixin}): Core's crafting stumps and work stations, the Tinker Station, the assembly
     * bench (exile-tinkers calls it when a joint locks), a smithing upgrade. A trade or a furnace's output is bought or
     * smelted, not made, so neither is signed. Machines (Create's crafters, presses, deployers) have no hand to sign
     * with: they never call it, and a deployer's fake player holds no skill, so their work stays unsigned.
     */
    public static void craftedBy(ItemStack stack, Player player) {
        if (!(player instanceof ServerPlayer server)) return;
        if (player.containerMenu instanceof MerchantMenu || player.containerMenu instanceof AbstractFurnaceMenu) return;
        sign(server, stack);
    }

    /** Signs {@code stack} with the player's name when it can be signed, is unsigned, and they are skilled enough. */
    public static void sign(ServerPlayer player, ItemStack stack) {
        if (!eligible(stack) || stack.has(StoriedInit.STORY.get())) return;
        Skill skill = Skill.byId(MakerRule.skillFor(kind(stack))).orElse(Skill.SMITHING);
        if (!MakerRule.signs(ExileSkills.level(player, skill))) return;
        long day = ChronicleData.day(player.getServer());
        stack.set(StoriedInit.STORY.get(), Story.EMPTY.made(player.getUUID(), Characters.name(player), day));
    }

    /**
     * A shift-click moves the result into the inventory before the event fires, so the event holds an emptied stack
     * (#175). The grid still holds its inputs then: the recipe names the item, and the moved stack is the unsigned one
     * like it, looked for in the order the menu fills (hotbar from its end, then the pack from its end).
     */
    private static ItemStack shiftClicked(ServerPlayer player, Container grid) {
        if (!(grid instanceof CraftingContainer craft) || !(player.level() instanceof ServerLevel level)) return ItemStack.EMPTY;
        CraftingInput input = craft.asCraftInput();
        ItemStack made = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(h -> h.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
        if (!eligible(made)) return ItemStack.EMPTY;
        List<ItemStack> items = player.getInventory().items;
        int hotbar = Inventory.getSelectionSize();
        for (int n = 0; n < items.size(); n++) {
            int i = n < hotbar ? hotbar - 1 - n : items.size() - 1 - (n - hotbar);
            ItemStack s = items.get(i);
            if (!s.has(StoriedInit.STORY.get()) && ItemStack.isSameItemSameComponents(s, made)) return s;
        }
        return ItemStack.EMPTY;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void killed(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim instanceof Player || !(victim.level() instanceof ServerLevel level)) return;
        if (!(ChronicleHooks.killer(victim, event.getSource()) instanceof ServerPlayer player)) return;
        boolean boss = ChronicleHooks.isBoss(victim);
        if (!boss && !victim.hasCustomName()) return;

        Story.Deed deed = new Story.Deed(BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString(),
                ChronicleHooks.nameOf(victim), ChronicleData.day(level.getServer()), boss);
        ItemStack weapon = event.getSource().getWeaponItem();
        if (weapon == null || weapon.isEmpty()) weapon = player.getMainHandItem();
        if (eligible(weapon)) {
            String itemName = weapon.getHoverName().getString();
            addDeed(level, player, weapon, deed);
            ChronicleData.record(level, "storied_deed", victim.blockPosition(), Map.of(
                    "who", Characters.name(player), "what", deed.name(), "item", itemName,
                    "where", PlaceNames.of(level, victim.blockPosition())), List.of(player.getUUID()), false);
        }
        if (boss) {
            // Whatever they wore when a boss fell was there too.
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
                ItemStack armor = player.getItemBySlot(slot);
                if (eligible(armor)) addDeed(level, player, armor, deed);
            }
        }
    }

    private static void addDeed(ServerLevel level, ServerPlayer player, ItemStack stack, Story.Deed deed) {
        Story s = story(stack).withDeed(deed).withWielder(player.getUUID(), Characters.name(player));
        if (s.readyToName()) {
            String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            String name = StoryNaming.name(s, path, StoriedNames.INSTANCE.table());
            s = s.named(name);
            String was = stack.getHoverName().getString();
            if (!stack.has(DataComponents.CUSTOM_NAME)) {
                stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(st -> st.withItalic(false)));
            }
            ChronicleData.record(level, "storied_named", player.blockPosition(), Map.of(
                    "who", Characters.name(player), "item", was, "name", name), List.of(player.getUUID()), true);
        }
        stack.set(StoriedInit.STORY.get(), s);
    }

    /** A storied item remembers whoever takes it in hand or puts it on. Unstoried items are left alone. */
    @SubscribeEvent
    public static void equipped(LivingEquipmentChangeEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getSlot() == EquipmentSlot.OFFHAND || event.getSlot() == EquipmentSlot.BODY) return;
        ItemStack to = event.getTo();
        Story s = to.get(StoriedInit.STORY.get());
        if (s == null) return;
        Story next = s.withWielder(player.getUUID(), Characters.name(player));
        if (next != s) to.set(StoriedInit.STORY.get(), next);
    }
}
