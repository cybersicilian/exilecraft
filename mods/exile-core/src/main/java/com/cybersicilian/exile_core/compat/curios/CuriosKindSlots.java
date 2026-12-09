package com.cybersicilian.exile_core.compat.curios;

import com.cybersicilian.exile.rules.SingleKind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.inventory.KindSlots;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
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
 * Single-kind slots as Curios slot types, one per kind: each defined in {@code data/exile_core/curios/slots/<id>.json}
 * at size 0, given to players by {@code data/exile_core/curios/entities/kind_slots.json}, and taking only
 * {@code #curios:<id>} (Curios' default tag validator), so a slot refuses every other item. A perk opens slots with a
 * transient slot modifier sized from its {@code kind_slot.<id>} grants ({@link SingleKind}), re-applied after every
 * login and dropped when the perk goes. Any slot type the player has can be opened this way; the ammo slots keep their
 * own modifier ({@link CuriosAmmo}). Curios syncs the slots itself.
 */
public final class CuriosKindSlots implements KindSlots.Store {
    static final ResourceLocation PERKS = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "kind_slot_perks");

    CuriosKindSlots() {}

    /** Called from {@code ExileCompat} when Curios is loaded. */
    public static void init() {
        KindSlots.install(new CuriosKindSlots());
    }

    @Override
    public Map<String, List<ItemStack>> open(Player player) {
        Map<String, List<ItemStack>> out = new LinkedHashMap<>();
        Map<String, ICurioStacksHandler> curios = CuriosApi.getCuriosInventory(player).map(ICuriosItemHandler::getCurios).orElse(Map.of());
        curios.forEach((id, handler) -> {
            if (!handler.getModifiers().containsKey(PERKS) || handler.getSlots() == 0) return;
            IDynamicStackHandler slots = handler.getStacks();
            List<ItemStack> stacks = new ArrayList<>(slots.getSlots());
            for (int i = 0; i < slots.getSlots(); i++) stacks.add(slots.getStackInSlot(i));
            out.put(id, stacks);
        });
        return out;
    }

    @Override
    public void resize(ServerPlayer player, ToIntFunction<String> wanted) {
        ICuriosItemHandler inv = CuriosApi.getCuriosInventory(player).orElse(null);
        if (inv == null) return;
        for (String id : List.copyOf(inv.getCurios().keySet())) {
            ICurioStacksHandler handler = inv.getCurios().get(id);
            int base = CuriosApi.getSlot(id, player.level()).map(ISlotType::getSize).orElse(0);
            int bonus = SingleKind.bonus(wanted.applyAsInt(id), base);
            AttributeModifier old = handler.getModifiers().get(PERKS);
            if (old == null ? bonus == 0 : (int) old.amount() == bonus) continue;
            if (old != null) inv.removeSlotModifier(id, PERKS);
            if (bonus > 0) inv.addTransientSlotModifier(id, PERKS, bonus, AttributeModifier.Operation.ADD_VALUE);
        }
    }
}
