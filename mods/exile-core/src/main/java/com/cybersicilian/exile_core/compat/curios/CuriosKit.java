package com.cybersicilian.exile_core.compat.curios;

import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.compat.CuriosAccessories;
import com.cybersicilian.exile_core.gear.KitSwap;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * Curios' slots in a kit swap at an armour stand ({@link KitSwap}, #2192): every slot type the player has, the pool,
 * the shield, the back, the ammo rows and the rest, but the hidden {@code fused} one, whose stacks mirror a combined
 * accessory's parts and come back with it. Loaded only with Curios.
 */
public final class CuriosKit implements KitSwap.Slots {
    private CuriosKit() {}

    /** Called from {@code ExileCompat} when Curios is loaded. */
    public static void init() {
        KitSwap.provide(new CuriosKit());
    }

    /** The first stack {@code test} takes in any of the entity's Curios slots, or empty (for example the neural jack). */
    public static ItemStack firstWorn(LivingEntity entity, Predicate<ItemStack> test) {
        return CuriosApi.getCuriosInventory(entity).flatMap(h -> h.findFirstCurio(test)).map(SlotResult::stack).orElse(ItemStack.EMPTY);
    }

    private static IDynamicStackHandler stacks(Player player, String kind) {
        return CuriosApi.getCuriosInventory(player).flatMap(h -> h.getStacksHandler(kind))
                .map(ICurioStacksHandler::getStacks).orElse(null);
    }

    @Override
    public List<String> kinds(Player player) {
        return CuriosApi.getCuriosInventory(player).map(h -> h.getCurios().keySet().stream()
                .filter(k -> !k.equals(AccessoryPool.FUSED)).sorted().toList()).orElse(List.of());
    }

    @Override
    public int size(Player player, String kind) {
        IDynamicStackHandler s = stacks(player, kind);
        return s == null ? 0 : s.getSlots();
    }

    @Override
    public ItemStack get(Player player, String kind, int index) {
        IDynamicStackHandler s = stacks(player, kind);
        return s == null || index >= s.getSlots() ? ItemStack.EMPTY : s.getStackInSlot(index);
    }

    @Override
    public void set(Player player, String kind, int index, ItemStack stack) {
        IDynamicStackHandler s = stacks(player, kind);
        if (s != null && index < s.getSlots()) s.setStackInSlot(index, stack);
    }

    @Override
    public boolean fits(Player player, String kind, int index, ItemStack stack) {
        return CuriosAccessories.accepts(new SlotContext(kind, player, index, false, true), stack);
    }
}
