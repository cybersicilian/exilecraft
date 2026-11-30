package com.cybersicilian.exile_legends.book;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Chronicle as a book: the item, and the payload that carries its pages to the client. */
public final class ChronicleBookInit {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);

    public static final DeferredItem<ChronicleItem> CHRONICLE = ITEMS.registerItem("chronicle",
            ChronicleItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    private ChronicleBookInit() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(
                ChroniclePages.TYPE, ChroniclePages.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile_legends.book.client.ChronicleBookClient.open(msg))));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(CHRONICLE.get());
        });
    }
}
