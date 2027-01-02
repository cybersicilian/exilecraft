package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.world.MarketStallBlockEntity;
import com.cybersicilian.exile_commons.world.TownLedgerBlock;
import com.cybersicilian.exile_core.part.client.Moving;
import com.cybersicilian.exile_core.part.client.Moving.Drive;
import com.cybersicilian.exile_core.part.client.Moving.Motion;
import com.cybersicilian.exile_core.part.client.PartRenderer;
import java.util.List;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid = ExileCommons.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CommonsClient {
    private CommonsClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CommonsRegistries.PAVER.get(), PaverRenderer::new);
        event.registerEntityRenderer(CommonsRegistries.TOWNSPERSON.get(), FolkRenderer::of);
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.ZOMBIE_VILLAGER, ZombieFolkRenderer::new);
        event.registerEntityRenderer(CommonsRegistries.COIN_SHOT.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        VampirismFolkRenderer.register(event);   // its vampires and hunters as folk, when it is loaded (#3059)
    }

    // The town blocks' moving parts (#1838; models by tools/textures/working_blocks.py), hinges in texels facing north.
    private static final String NS = ExileCommons.MOD_ID;
    static final List<Moving> TOWN_LEDGER = List.of(
            Moving.of(NS, "town_ledger", "drawer", TownLedgerBlock.DRAWER, Drive.pulse(4, 12, 6), Motion.slide(0, 0, -5)),
            Moving.of(NS, "town_ledger", "page", TownLedgerBlock.PAGE, Drive.pulse(8, 2, 0.01f),
                    Motion.turn(0, 0.3827f, 0.9239f, 8, 12.39f, 5.93f, 0, 170)));
    static final List<Moving> MARKET_STALL = List.of(
            Moving.of(NS, "market_stall", "blind", MarketStallBlockEntity.BLIND, Drive.ease(20), Motion.unroll(26)));
    /** A shop and an emporium hang their blinds as a stall does; a cellar table has none. */
    static final List<Moving> SHOP_COUNTER = List.of(
            Moving.of(NS, "shop_counter", "blind", MarketStallBlockEntity.BLIND, Drive.ease(20), Motion.unroll(26)));
    static final List<Moving> EMPORIUM_COUNTER = List.of(
            Moving.of(NS, "emporium_counter", "blind", MarketStallBlockEntity.BLIND, Drive.ease(20), Motion.unroll(26)));

    private static List<Moving> shop(net.minecraft.world.level.block.state.BlockState s) {
        return !(s.getBlock() instanceof com.cybersicilian.exile_commons.world.MarketStallBlock b) ? List.of() : switch (b.rank) {
            case CELLAR -> List.of();
            case STALL -> MARKET_STALL;
            case SHOP -> SHOP_COUNTER;
            case EMPORIUM -> EMPORIUM_COUNTER;
        };
    }
    static final List<Moving> TRADE_POST = List.of(
            Moving.of(NS, "trade_post", "beam", 0, Drive.ease(30), Motion.turn(0, 0, 1, 8, 15, 13, 15, -15)),
            Moving.of(NS, "trade_post", "pan_goods", 0, Drive.ease(30), Motion.raise(-1.45f, 1.45f)),
            Moving.of(NS, "trade_post", "pan_coins", 0, Drive.ease(30), Motion.raise(1.45f, -1.45f)));

    @SubscribeEvent
    public static void registerParts(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CommonsRegistries.TOWN_LEDGER_ENTITY.get(), ctx -> new PartRenderer<>(s -> TOWN_LEDGER));
        event.registerBlockEntityRenderer(CommonsRegistries.MARKET_STALL_ENTITY.get(), ctx -> new PartRenderer<>(CommonsClient::shop));
        event.registerBlockEntityRenderer(CommonsRegistries.TRADE_POST_ENTITY.get(), ctx -> new PartRenderer<>(s -> TRADE_POST));
    }

    @SubscribeEvent
    public static void registerPartModels(ModelEvent.RegisterAdditional event) {
        for (List<Moving> parts : List.of(TOWN_LEDGER, MARKET_STALL, SHOP_COUNTER, EMPORIUM_COUNTER, TRADE_POST)) for (Moving m : parts) event.register(m.model());
    }

    /** Face items draw the person's head (#2146). */
    @SubscribeEvent
    public static void registerClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            private FolkFaceRenderer renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new FolkFaceRenderer();
                return renderer;
            }
        }, CommonsRegistries.FOLK_FACE_ITEM.get());
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(LooksLoader.INSTANCE);
    }
}
