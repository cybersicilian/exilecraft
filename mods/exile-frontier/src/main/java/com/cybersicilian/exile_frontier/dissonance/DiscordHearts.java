package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Dissonance's Discord Hearts (#3004), on registers of their own so the Frontier's main registry does not grow: the
 * heart block ({@link DiscordHeartBlock}), its item, and the Splinter Matriarch's call ({@link HeartCall}) ticking on
 * the server. The hollows they grow in are the Dissonance's worldgen (#3003).
 */
public final class DiscordHearts {
    private DiscordHearts() {
    }

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /** Glass-hard, glowing faintly; mined with a pick, it drops itself. */
    public static final DeferredBlock<DiscordHeartBlock> DISCORD_HEART = BLOCKS.registerBlock("discord_heart",
            DiscordHeartBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0F, 6.0F)
                    .sound(SoundType.AMETHYST).lightLevel(state -> 5));
    public static final DeferredItem<BlockItem> DISCORD_HEART_ITEM = ITEMS.registerSimpleBlockItem(DISCORD_HEART,
            new Item.Properties().rarity(Rarity.UNCOMMON));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(DiscordHearts::tab);
        NeoForge.EVENT_BUS.addListener(HeartCall::tick);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == FrontierRegistries.TAB.get()) event.accept(DISCORD_HEART_ITEM.get());
    }
}
