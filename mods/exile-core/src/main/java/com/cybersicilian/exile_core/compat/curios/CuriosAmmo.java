package com.cybersicilian.exile_core.compat.curios;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.ISlotType;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * The ammo slots as Curios slot types, one per {@link Ammo.Kind} ({@code ammo}, {@code bullets}): each defined in
 * {@code data/exile_core/curios/slots/<id>.json} (size {@link Ammo#BASE}), given to players by
 * {@code data/exile_core/curios/entities/ammo.json}, filled from {@code #curios:<id>}. Growth is a transient slot
 * modifier, so it is re-applied after every login and follows perks. Curios syncs slot changes itself: it compares each
 * slot with its previous stack every tick.
 */
public final class CuriosAmmo implements AmmoSlots.Store {
    static final ResourceLocation GROWTH = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ammo_growth");

    CuriosAmmo() {}

    /** Called from {@code ExileCompat} when Curios is loaded. */
    public static void init() {
        AmmoSlots.install(new CuriosAmmo());
    }

    @Override
    public List<ItemStack> stacks(Player player, Ammo.Kind kind) {
        IDynamicStackHandler slots = CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.getStacksHandler(kind.slot())).map(ICurioStacksHandler::getStacks).orElse(null);
        if (slots == null) return List.of();
        List<ItemStack> out = new ArrayList<>(slots.getSlots());
        for (int i = 0; i < slots.getSlots(); i++) out.add(slots.getStackInSlot(i));
        return out;
    }

    @Override
    public int put(Player player, Ammo.Kind kind, int index, ItemStack stack) {
        IDynamicStackHandler slots = CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.getStacksHandler(kind.slot())).map(ICurioStacksHandler::getStacks).orElse(null);
        if (stack.isEmpty() || slots == null || index < 0 || index >= slots.getSlots()
                || !slots.getStackInSlot(index).isEmpty() || !slots.isItemValid(index, stack)) return 0;
        int offered = Math.min(stack.getCount(), Math.min(stack.getMaxStackSize(), slots.getSlotLimit(index)));
        if (offered <= 0) return 0;
        slots.setStackInSlot(index, stack.copyWithCount(offered));
        ItemStack retained = slots.getStackInSlot(index);
        return ItemStack.isSameItemSameComponents(retained, stack) ? Math.min(offered, retained.getCount()) : 0;
    }

    @Override
    public int limit(Player player, Ammo.Kind kind, int index, ItemStack stack) {
        IDynamicStackHandler slots = CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.getStacksHandler(kind.slot())).map(ICurioStacksHandler::getStacks).orElse(null);
        return slots == null || index < 0 || index >= slots.getSlots() ? 0 : slots.getSlotLimit(index);
    }

    @Override
    public void resize(ServerPlayer player, Ammo.Kind kind, int wanted) {
        ICuriosItemHandler inv = CuriosApi.getCuriosInventory(player).orElse(null);
        ICurioStacksHandler handler = inv == null ? null : inv.getStacksHandler(kind.slot()).orElse(null);
        if (handler == null) return;
        int base = CuriosApi.getSlot(kind.slot(), player.level()).map(ISlotType::getSize).orElse(Ammo.BASE);
        int bonus = Ammo.bonus(wanted, base);
        AttributeModifier old = handler.getModifiers().get(GROWTH);
        if (old == null ? bonus == 0 : (int) old.amount() == bonus) return;
        if (old != null) inv.removeSlotModifier(kind.slot(), GROWTH);
        if (bonus > 0) inv.addTransientSlotModifier(kind.slot(), GROWTH, bonus, AttributeModifier.Operation.ADD_VALUE);
    }
}
