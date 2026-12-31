package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.town.MoodModifiers;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.mojang.brigadier.context.CommandContext;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Townsfolk with likes, memories and ties (Living world, idea 3): the Census Board, traits.json, Commons' mood
 * and town-event hooks, talking and gifts, and {@code /legends folk}.
 */
public final class FolkInit {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);

    public static final DeferredBlock<CensusBoardBlock> CENSUS_BOARD = BLOCKS.registerBlock("census_board",
            CensusBoardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F)
                    .sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredItem<BlockItem> CENSUS_BOARD_ITEM = ITEMS.registerSimpleBlockItem(CENSUS_BOARD);

    private FolkInit() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(FolkInit::creativeTab);

        TownEvents.register(FolkHooks.INSTANCE);
        MoodModifiers.register(FolkHooks::moodOffset);
        com.cybersicilian.exile_commons.world.Tenancies.housemates(FolkContacts::introduce);
        com.cybersicilian.exile_commons.town.WorkerContacts.register(FolkContacts::read);
        Settlement.WORK = AgeHooks::work;   // elders work at half (#1898)
        Relationship.witness = WordHooks::felt;   // deeds become word of the player (§ Word gets around)
        com.cybersicilian.exile_legends.tale.TaleTalk.init();   // peace half made, on the quest tracker
        WantHooks.init();   // a hoped-for dish becomes an errand (#1899)
        // A refusal's Ledger line names the person and a gift they like (Commons' RefusalNotes).
        com.cybersicilian.exile_commons.world.RefusalNotes.folk = new com.cybersicilian.exile_commons.world.RefusalNotes.Folk() {
            public java.util.Optional<String> name(net.minecraft.server.MinecraftServer server, java.util.UUID person) {
                return java.util.Optional.ofNullable(FolkData.get(server).folk.get(person)).map(f -> f.name);
            }

            public java.util.Optional<String> liked(net.minecraft.server.MinecraftServer server, java.util.UUID person) {
                return java.util.Optional.ofNullable(FolkData.get(server).folk.get(person)).map(f -> f.likes)
                        .map(l -> !l.foodName().isEmpty() ? l.foodName() : l.materialName()).filter(s -> !s.isEmpty());
            }
        };

        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((AddReloadListenerEvent e) -> e.addListener(FolkTraits.INSTANCE));
        game.addListener(FolkHooks::onInteract);
        game.addListener(FolkHooks::onJoin);
        game.addListener(FolkHooks::onDeath);
        BreakHooks.init(game);
        game.addListener(Chats::onServerTick);   // tied townsfolk stop to talk at market and evening (#1903)
        game.addListener(FolkInit::commands);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(CENSUS_BOARD_ITEM.get());
    }

    /** {@code /legends folk census} reads the board where you stand; {@code /legends folk die} (ops) is a playtest death. */
    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("legends").then(Commands.literal("folk")
                .then(Commands.literal("census").executes(c -> {
                    CommandSourceStack src = c.getSource();
                    if (src.getPlayer() == null) return 0;
                    FolkHooks.showCensus(src.getPlayer(), src.getLevel(), BlockPos.containing(src.getPosition()));
                    return 1;
                }))
                .then(Commands.literal("die").requires(s -> s.hasPermission(2)).executes(FolkInit::playtestDeath))));
    }

    /** The unhappiest person in the town here dies of a fever, so burial and shades can be tried without an entity. */
    private static int playtestDeath(CommandContext<CommandSourceStack> c) {
        CommandSourceStack src = c.getSource();
        ServerLevel level = src.getLevel();
        BlockPos at = BlockPos.containing(src.getPosition());
        Optional<SettlementData.Town> town = SettlementData.get(src.getServer()).townAt(level, at);
        if (town.isEmpty()) {
            src.sendFailure(Component.translatable("exile_legends.census.no_town"));
            return 0;
        }
        Settlement s = town.get().settlement;
        Optional<Townsperson> who = s.people.stream().min(Comparator.comparingDouble(p -> p.needs.mood()));
        if (who.isEmpty()) {
            src.sendFailure(Component.translatable("exile_legends.folk.nobody"));
            return 0;
        }
        String name = FolkData.get(src.getServer()).name(who.get().id);
        FolkHooks.die(src.getServer(), new Towns.Found(town.get(), who.get()), "of a wasting fever", at);
        src.sendSuccess(() -> Component.translatable("exile_legends.folk.died", name), true);
        return 1;
    }
}
