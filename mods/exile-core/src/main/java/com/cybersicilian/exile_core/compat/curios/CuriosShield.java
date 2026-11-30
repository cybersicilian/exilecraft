package com.cybersicilian.exile_core.compat.curios;

import com.cybersicilian.exile.rules.Accessories;
import com.cybersicilian.exile_core.gear.WornShield;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * The worn shield's slot as a Curios slot type, {@code shield}: defined in {@code data/exile_core/curios/slots/shield.json},
 * given to players by {@code data/exile_core/curios/entities/shield.json}, and taking any item that blocks as a shield
 * (validator {@code exile_core:shield}).
 */
public final class CuriosShield implements WornShield.Store {
    static final ResourceLocation VALIDATOR = ResourceLocation.fromNamespaceAndPath("exile_core", "shield");

    private CuriosShield() {}

    /** Called from {@code ExileCompat} when Curios is loaded. */
    public static void init(IEventBus modBus) {
        CuriosApi.registerCurioPredicate(VALIDATOR, result -> WornShield.isShield(result.stack()));
        WornShield.install(new CuriosShield(), modBus);
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                e.register(com.cybersicilian.exile_core.gear.WornShieldGameTest.class));
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.gear.client.WornShieldClient.init();
    }

    private static IDynamicStackHandler slot(Player player) {
        return CuriosApi.getCuriosInventory(player).flatMap(inv -> inv.getStacksHandler(Accessories.SHIELD))
                .map(ICurioStacksHandler::getStacks).filter(s -> s.getSlots() > 0).orElse(null);
    }

    @Override
    public ItemStack worn(Player player) {
        IDynamicStackHandler slot = slot(player);
        return slot == null ? ItemStack.EMPTY : slot.getStackInSlot(0);
    }

    @Override
    public void wear(Player player, ItemStack stack) {
        IDynamicStackHandler slot = slot(player);
        if (slot != null) slot.setStackInSlot(0, stack);
    }
}
