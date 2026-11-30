package com.cybersicilian.exile_core.compat.pack;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.BackSlot;
import com.cybersicilian.exile_core.inventory.ExileInventory;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;

/**
 * A worn Sophisticated backpack hosts the inventory ({@link PackInventoryMenu}): the inventory key, the accessory
 * mod's key and Sophisticated's own open key all open the backpack's menu with the body in it, and Sophisticated's
 * ways back to the worn pack (from its settings, from a backpack inside it) come back to the same place
 * ({@code mixin/compat/pack/BackpackOpenPayloadMixin}). Loaded only with Sophisticated Backpacks.
 */
public final class PackHosting {
    /** How Sophisticated names the Curios back slot (its Curios compat's handler, the slot type, the index). */
    public static final String CURIOS_HANDLER = "curios", BACK = "back";

    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ExileCore.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<PackInventoryMenu>> MENU =
            MENUS.register("pack_inventory", () -> IMenuTypeExtension.create(PackInventoryMenu::fromBuffer));

    private PackHosting() {}

    public static void init(IEventBus modBus) {
        MENUS.register(modBus);
        ExileInventory.host(PackHosting::open);
    }

    /** A Sophisticated backpack is on the player's back. */
    public static boolean wornPack(Player player) {
        return BackSlot.get(player).getItem() instanceof BackpackItem;
    }

    private static boolean open(ServerPlayer player, List<AccessorySlots.Place> column) {
        if (!wornPack(player)) return false;
        BackpackContext context = PackInventoryMenu.worn();
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new PackInventoryMenu(id, p, context, column),
                context.getDisplayName(player)), buf -> {
            AccessorySlots.Place.LIST.encode(buf, column);
            context.toBuffer(buf, player);
        });
        return true;
    }

    /** True when Sophisticated is about to open the worn pack as a plain backpack: the inventory opens instead. */
    public static boolean opensWorn(Player player, BackpackContext context, String handler, String identifier) {
        return player instanceof ServerPlayer sp && !sp.isCreative() && !sp.isSpectator()
                && context.getClass() == BackpackContext.Item.class && CURIOS_HANDLER.equals(handler)
                && BACK.equals(identifier) && ((BackpackContext.Item) context).getBackpackSlotIndex() == 0;
    }

    /** Opens the inventory, hosted by the worn pack, for a survival player wearing one. */
    public static boolean openWorn(Player player) {
        if (!(player instanceof ServerPlayer sp) || sp.isCreative() || sp.isSpectator() || !wornPack(sp)) return false;
        ExileInventory.open(sp);
        return true;
    }
}
