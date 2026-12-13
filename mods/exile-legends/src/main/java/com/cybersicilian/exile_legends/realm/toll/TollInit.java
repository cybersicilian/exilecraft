package com.cybersicilian.exile_legends.realm.toll;

import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.realm.toll.client.TollClient;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The realms' law on the roads, in the world (#1914, docs/realms.md R3): the toll post and its boom, raised by the
 * realms where town roads cross their borders ({@link RealmTollPosts}). Not crafted: a realm's post is the realm's.
 */
public final class TollInit {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileLegends.MOD_ID);

    public static final DeferredBlock<TollPostBlock> POST = BLOCKS.registerBlock("toll_post", TollPostBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F, 6F).sound(SoundType.WOOD)
                    .noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK).ignitedByLava());
    public static final DeferredBlock<TollBarBlock> BAR = BLOCKS.registerBlock("toll_bar", TollBarBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 6F).sound(SoundType.WOOD)
                    .noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK).ignitedByLava());
    public static final DeferredItem<BlockItem> POST_ITEM = ITEMS.registerSimpleBlockItem(POST);
    public static final Supplier<BlockEntityType<TollPostEntity>> POST_ENTITY = BLOCK_ENTITIES.register("toll_post",
            () -> BlockEntityType.Builder.of(TollPostEntity::new, POST.get()).build(null));

    private TollInit() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(POST_ITEM.get());
        });
        NeoForge.EVENT_BUS.addListener(RealmTollPosts::onTick);
        NeoForge.EVENT_BUS.addListener(RealmTollPosts::onStopped);
        NeoForge.EVENT_BUS.addListener(BorderDodge::onTick);   // a border crossed off the road, laden (#1501)
        if (FMLEnvironment.dist == Dist.CLIENT) TollClient.init(modBus);
    }
}
