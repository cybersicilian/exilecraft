package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowRift;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Echoes' fight block (docs/bosses/21-echoes.md § Summon and arena; #3111): shard stone, the Hollow Star's shell,
 * which the three shards and the First Voice's sounding boards are made of. It cannot be mined, pushed or blown up, has
 * no item and drops nothing; {@link EchoShard} lays it and takes it away. Also the three Starwatch charts that raise
 * the Echoes ({@link StarwatchChartItem}, #3454) and the way back from their shards.
 */
public final class EchoRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    public static final DeferredBlock<Block> SHARD_STONE = BLOCKS.registerSimpleBlock("echo_shard_stone",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3_600_000.0F).noLootTable()
                    .sound(SoundType.DEEPSLATE).pushReaction(PushReaction.BLOCK));

    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /** The three Starwatch charts (#3454), one an Echo: unrolled on the Landing, each carries the group to its shard. */
    public static final DeferredItem<StarwatchChartItem> CHART_FALL = chart("starwatch_chart_fall", EchoesRig.Echo.FALL);
    public static final DeferredItem<StarwatchChartItem> CHART_CHORD = chart("starwatch_chart_chord", EchoesRig.Echo.CHORD);
    public static final DeferredItem<StarwatchChartItem> CHART_VOICE = chart("starwatch_chart_voice", EchoesRig.Echo.VOICE);

    private static DeferredItem<StarwatchChartItem> chart(String name, EchoesRig.Echo echo) {
        return ITEMS.registerItem(name, p -> new StarwatchChartItem(echo, p), new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    }

    /** Players sneaking at a shard's well, by the ticks they have: the way back to the Landing. */
    private static final java.util.Map<java.util.UUID, Integer> LEAVING = new java.util.HashMap<>();

    private EchoRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(EchoRegistry::tab);
        NeoForge.EVENT_BUS.addListener(EchoRegistry::onServerTick);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(CHART_FALL.get());
        event.accept(CHART_CHORD.get());
        event.accept(CHART_VOICE.get());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel realm = HollowRift.realm(event.getServer());
        if (realm != null && !realm.players().isEmpty()) StarwatchChartItem.tickWells(realm, LEAVING);
    }
}
