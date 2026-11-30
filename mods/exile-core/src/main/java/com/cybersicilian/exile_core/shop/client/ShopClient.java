package com.cybersicilian.exile_core.shop.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Swaps vanilla's trade screen for {@link ShopScreen} as it opens, on the same menu, so every merchant (villagers,
 * wandering traders, road peddlers, any mod's {@code Merchant}) gets the shop. A mod's own subclass of the trade
 * screen, or a menu with extra slots, is left alone.
 */
public final class ShopClient {
    static final int VANILLA_SLOTS = 39 + com.cybersicilian.exile_core.shop.ShopCounter.SIZE; // vanilla's and the counter

    private ShopClient() {}

    /** Mod-bus registrations (client only): the coin price line in shop tooltips. */
    public static void initMod(net.neoforged.bus.api.IEventBus modBus) {
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent e) ->
                e.register(CoinLine.class, CoinLine.Client::new));
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ShopClient::open);
    }

    static void open(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof MerchantScreen vanilla) || vanilla.getClass() != MerchantScreen.class) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || vanilla.getMenu().slots.size() != VANILLA_SLOTS) return;
        event.setNewScreen(new ShopScreen(vanilla.getMenu(), mc.player.getInventory(), vanilla.getTitle()));
    }
}
