package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.core.registries.Registries;
import java.util.function.Supplier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import com.cybersicilian.exile_core.ask.Asks;
import java.util.Collection;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The reeve's asks (Living world, idea 9): the Notice Board, the messages of what is pinned on it, and the daily reeve, asks and bounties. */
public final class ReeveInit {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);

    public static final DeferredBlock<NoticeBoardBlock> NOTICE_BOARD = BLOCKS.registerBlock("notice_board",
            NoticeBoardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F)
                    .sound(SoundType.WOOD).ignitedByLava().noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> NOTICE_BOARD_ITEM = ITEMS.registerSimpleBlockItem(NOTICE_BOARD);

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileLegends.MOD_ID);
    public static final Supplier<BlockEntityType<NoticeBoardBlockEntity>> NOTICE_BOARD_ENTITY = BLOCK_ENTITIES.register(
            "notice_board", () -> BlockEntityType.Builder.of(NoticeBoardBlockEntity::new, NOTICE_BOARD.get()).build(null));

    private ReeveInit() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_legends.reeve.client.NoticeClient.init(modBus);
        modBus.addListener(ReeveInit::creativeTab);
        TownEvents.register(ReeveHooks.INSTANCE);
        com.cybersicilian.exile_core.skills.TownGossip.register(new TownReports());
        TownEvents.register(Bounties.INSTANCE);   // rare-creature bounties (#1177)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Bounties::onDeath);
        TownEvents.register(Posters.INSTANCE);   // wanted posters' retainers (#1501)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, Posters::onAsk);   // Ask Around, before a townsperson's own talk
        BringIn.init();   // Bring Them In: a beaten leader roped and walked to the watch
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Posters::onTick);   // Wanted: a poster's leader on the compass
        // Great hunts (#1472): their data, the quarry spawned as its hunter nears, the purse on its death.
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.AddReloadListenerEvent e) -> e.addListener(GreatHunts.INSTANCE));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(GreatHunts::onTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(GreatHunts::onDeath);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.bus.api.EventPriority.LOWEST, true, GreatHunts::bondedKill);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(NoticePayloads.View.TYPE, NoticePayloads.View.CODEC, (m, ctx) -> ctx.enqueueWork(
                        () -> com.cybersicilian.exile_legends.reeve.client.NoticeClient.open(m)))
                .playToClient(NoticePayloads.Pinned.TYPE, NoticePayloads.Pinned.CODEC, (m, ctx) -> ctx.enqueueWork(
                        () -> com.cybersicilian.exile_legends.reeve.client.NoticeClient.pin(m)))
                .playToServer(NoticePayloads.Pick.TYPE, NoticePayloads.Pick.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) NoticeBoard.pick(sp, m);
                })));
        // Asks taken on at a board follow their takers in the quest tracker; the reeve's "!" is TalkInit's.
        Asks.register(new Asks.Source() {
            @Override
            public Collection<com.cybersicilian.exile.rules.ask.Ask> of(ServerPlayer player, Entity giver) {
                return List.of();
            }

            @Override
            public Collection<Asks.Held> held(ServerPlayer player) {
                return NoticeBoard.held(player);
            }
        });
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(NOTICE_BOARD_ITEM.get());
    }
}
