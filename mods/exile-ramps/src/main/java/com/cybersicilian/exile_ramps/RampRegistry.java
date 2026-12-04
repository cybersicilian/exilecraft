package com.cybersicilian.exile_ramps;

import com.cybersicilian.exile_ramps.ExileRamps;
import com.cybersicilian.exile_ramps.client.RampModels;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Ramps (Ian, 29 Nov 2026: "ramps like in Eco that are smooth for vehicles", four blocks long, for "any thing that has
 * a stair"). One block and one item, {@code exile_ramps:ramp}, whose material is the stairs it was made from
 * ({@link RampMaterial}); two matching stairs craft one ramp ({@link RampRecipe}). The creative "Ramps" tab lists one
 * per stairs block. ExileCore calls {@link #init} once.
 */
public final class RampRegistry {
    private RampRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileRamps.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileRamps.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileRamps.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileRamps.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileRamps.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ExileRamps.MODID);

    /** The stairs a ramp item or piece is made of. */
    public static final Supplier<DataComponentType<Block>> MATERIAL = COMPONENTS.registerComponentType("material",
            b -> b.persistent(BuiltInRegistries.BLOCK.byNameCodec()).networkSynchronized(ByteBufCodecs.registry(Registries.BLOCK)));

    /** Strength, sound and the rest come from the material per position (see {@link RampBlock}); these are fallbacks. */
    public static final DeferredBlock<RampBlock> RAMP = BLOCKS.registerBlock("ramp", RampBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f, 3.0f).sound(SoundType.WOOD));
    public static final DeferredItem<RampItem> RAMP_ITEM = ITEMS.registerItem("ramp", p -> new RampItem(RAMP.get(), p));
    public static final Supplier<BlockEntityType<RampBlockEntity>> RAMP_BE = BLOCK_ENTITIES.register("ramp",
            () -> BlockEntityType.Builder.of(RampBlockEntity::new, RAMP.get()).build(null));
    public static final Supplier<RecipeSerializer<RampRecipe>> RECIPE = SERIALIZERS.register("ramp",
            () -> new SimpleCraftingRecipeSerializer<>(RampRecipe::new));

    public static final Supplier<CreativeModeTab> TAB = TABS.register("ramps", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.exile_ramps.ramps"))
            .icon(() -> RampItem.of(Blocks.STONE_BRICK_STAIRS))
            .displayItems((params, out) -> RampMaterial.allStairs().forEach(stairs ->
                    out.accept(RampItem.of(((BlockItem) stairs).getBlock()))))
            .build());

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
        TABS.register(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) RampModels.init(modBus);
    }

    /** For tests and code: a stack of ramps made of {@code stairs}. */
    public static ItemStack stack(Block stairs, int count) {
        ItemStack stack = RampItem.of(stairs);
        stack.setCount(count);
        return stack;
    }
}
