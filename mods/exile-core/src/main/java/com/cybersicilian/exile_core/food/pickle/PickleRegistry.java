package com.cybersicilian.exile_core.food.pickle;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.client.PicklingCrockRenderer;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Pickling (docs/food-systems.md § Keeping it, #980; rules in {@link com.cybersicilian.exile.rules.Pickling}). Vinegar
 * poured into an empty crock makes it a {@link PicklingCrockBlock}; produce tagged {@link #PICKLABLE} goes in, the lid
 * goes on, and a few days later the batch comes out stamped {@link #PICKLED}. The pickling crock has no item: it drops
 * the plain crock it was. {@link #init} is the one line ExileFood calls.
 */
public final class PickleRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** Produce that pickles: cucumbers, onions, cabbage, eggs, raw fish (data: {@code tags/item/picklable.json}). */
    public static final TagKey<Item> PICKLABLE = itemTag("picklable");
    /** What makes a crock brine: the pack's vinegar (data: {@code tags/item/vinegar.json}). */
    public static final TagKey<Item> VINEGAR = itemTag("vinegar");

    /** On pickled food: keeps {@link com.cybersicilian.exile.rules.Pickling#PRESERVATION} times as long, safe raw. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> PICKLED =
            COMPONENTS.registerComponentType("pickled", b -> b.persistent(Codec.unit(Unit.INSTANCE))
                    .networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    public static final DeferredBlock<PicklingCrockBlock> PICKLING_CROCK = BLOCKS.registerBlock("pickling_crock",
            PicklingCrockBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.8f)
                    .sound(SoundType.DECORATED_POT).noOcclusion());

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<PicklingCrockBlockEntity>> PICKLING_CROCK_BE =
            BLOCK_ENTITIES.register("pickling_crock", () -> BlockEntityType.Builder.of(
                    PicklingCrockBlockEntity::new, PICKLING_CROCK.get()).build(null));

    private PickleRegistry() {}

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(PicklingCrockBlock::pourIntoCrock);
        if (FMLEnvironment.dist == Dist.CLIENT) PicklingCrockRenderer.init(modBus);
    }
}
