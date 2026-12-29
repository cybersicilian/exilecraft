package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_commons.town.MoodModifiers;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_legends.ExileLegends;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Rhev Boul's Emporium of Mystical Supplies and Sundries (docs/emporium.md): the shopkeeper, his curios, the door
 * hook and the shop's rules. {@code /legends emporium status} and {@code /legends emporium open} (ops; opens the
 * shop behind the door you look at, past the week and the dice) are for testing.
 */
public final class EmporiumInit {
    private EmporiumInit() {}

    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileLegends.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<RhevBoulEntity>> RHEV_BOUL = ENTITIES.register("rhev_boul",
            () -> EntityType.Builder.<RhevBoulEntity>of(RhevBoulEntity::new, MobCategory.MISC)
                    .sized(0.5F, 1.0F).clientTrackingRange(8).build(ExileLegends.MOD_ID + ":rhev_boul"));

    static final DeferredHolder<EntityType<?>, EntityType<Meatboy>> MEATBOY = ENTITIES.register("meatboy",
            () -> EntityType.Builder.of(Meatboy::new, MobCategory.MISC)
                    .sized(1.24F, 1.55F).clientTrackingRange(8).build(ExileLegends.MOD_ID + ":meatboy"));

    public static final DeferredBlock<Curios.LawnFlamingoBlock> LAWN_FLAMINGO = BLOCKS.registerBlock("lawn_flamingo",
            Curios.LawnFlamingoBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK)
                    .strength(0.3F).sound(SoundType.BAMBOO_WOOD).noOcclusion().noCollission());
    public static final DeferredItem<BlockItem> LAWN_FLAMINGO_ITEM = ITEMS.registerSimpleBlockItem(LAWN_FLAMINGO);

    public static final DeferredBlock<Curios.DiscoBallBlock> DISCO_BALL = BLOCKS.registerBlock("disco_ball",
            Curios.DiscoBallBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.5F)
                    .sound(SoundType.GLASS).noOcclusion()
                    .lightLevel(st -> st.getValue(Curios.DiscoBallBlock.LIT) ? 12 : 0));
    public static final DeferredItem<BlockItem> DISCO_BALL_ITEM = ITEMS.registerSimpleBlockItem(DISCO_BALL);

    static final DeferredItem<FinePrint> FINE_PRINT = ITEMS.register("fine_print",FinePrint::new);
    public static final DeferredItem<Curios.KazooItem> KAZOO = ITEMS.register("kazoo",
            () -> new Curios.KazooItem(new Item.Properties().stacksTo(1)));

    public static void init(IEventBus modBus) {
        modBus.addListener(BoulMarket::register);
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(RHEV_BOUL.get(), RhevBoulEntity.createAttributes().build()));
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(MEATBOY.get(), Meatboy.attributes().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(LAWN_FLAMINGO_ITEM.get());
                e.accept(DISCO_BALL_ITEM.get());
            }
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(KAZOO.get());
        });
        IEventBus game = NeoForge.EVENT_BUS;
        RhevSnap.install(game);
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(RhevSnapGameTest.class));
        game.addListener((AddReloadListenerEvent e) -> e.addListener(EmporiumSettings.INSTANCE));
        game.addListener((ServerTickEvent.Post e) -> {
            EmporiumVisits.tick(e.getServer());
            Curios.KazooItem.tick(e.getServer());
        });
        game.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, EmporiumInit::useBlock);
        game.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) EmporiumVisits.loggedIn(p);
        });
        ShopWards.install(game);
        game.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p) BoulSnags.tick(p);
        });
        game.addListener((RegisterCommandsEvent e) -> commands(e.getDispatcher()));
        MoodModifiers.register(Curios.DiscoBallBlock::mood);
        if (FMLEnvironment.dist == Dist.CLIENT) EmporiumClient.init(modBus);
    }

    /** Doors: the shop's own lets you out; any other closed door you open may be the shop's this time. */
    private static void useBlock(PlayerInteractEvent.RightClickBlock e) {
        if (EmporiumVisits.isLevel(e.getLevel())) {
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(e.getLevel().isClientSide));
            if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)) return;
            if (EmporiumRoom.isExit(e.getPos())) EmporiumVisits.leave(p);
            else if (MeatLabRoom.LAB.contains(p.position())) MeatLab.use(p, e.getPos());
            else if (RhevTalk.counter(e.getPos())) RhevTalk.browse(p, e.getHitVec().getLocation());
            else ShopWards.story(p, e.getPos());
            return;
        }
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer player)
                || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockState st = level.getBlockState(e.getPos());
        if (!(st.getBlock() instanceof DoorBlock door) || !door.type().canOpenByHand()) return;
        if (!st.getValue(DoorBlock.OPEN) && !player.isSecondaryUseActive()) EmporiumVisits.opening(player, level, e.getPos(), st);
    }

    private static void commands(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("legends").then(Commands.literal("emporium").requires(s -> s.hasPermission(2))
                .then(Commands.literal("status").executes(c -> {
                    c.getSource().sendSuccess(() -> EmporiumVisits.status(c.getSource().getServer()), false);
                    return 1;
                }))
                .then(Commands.literal("open").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    HitResult hit = p.pick(6, 0, false);
                    if (!(hit instanceof BlockHitResult bh) || !(p.serverLevel().getBlockState(bh.getBlockPos()).getBlock() instanceof DoorBlock)) {
                        c.getSource().sendFailure(Component.literal("Look at a door."));
                        return 0;
                    }
                    if (EmporiumData.get(p.getServer()).open()) {
                        c.getSource().sendFailure(Component.literal("The Emporium is already open behind another door."));
                        return 0;
                    }
                    var at = EmporiumVisits.door(p.serverLevel(), bh.getBlockPos(), p.serverLevel().getBlockState(bh.getBlockPos()));
                    EmporiumVisits.open(p, p.serverLevel(), at, WorldCalendar.today(p.getServer()));
                    c.getSource().sendSuccess(() -> Component.literal("The Emporium opens behind that door."), true);
                    return 1;
                }))));
    }
}
