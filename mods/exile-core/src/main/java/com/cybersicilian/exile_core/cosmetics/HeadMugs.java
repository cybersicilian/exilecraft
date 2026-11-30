package com.cybersicilian.exile_core.cosmetics;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cosmetics.client.HeadMugClient;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Head mugs, a cosmetic: any mob or player head plus a clay ball, on a crafting stump, makes a coffee mug shaped like
 * that head (a player head keeps its skin); the mug alone in your own grid gives the head back. Any block item whose
 * block is an {@link AbstractSkullBlock} counts as a head, so modded heads work with no data. The room scanner
 * counts a mug as a trophy (furniture/vanilla.json). ExileCore calls {@link #init} once.
 */
public final class HeadMugs {
    private HeadMugs() {}

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);

    /** The head item a mug was made from; its skull type picks the model, and uncrafting gives it back. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Holder<Item>>> HEAD =
            COMPONENTS.registerComponentType("mug_head", b -> b.persistent(BuiltInRegistries.ITEM.holderByNameCodec())
                    .networkSynchronized(ByteBufCodecs.holderRegistry(Registries.ITEM)));

    public static final DeferredBlock<HeadMugBlock> BLOCK = BLOCKS.registerBlock("head_mug", HeadMugBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.5f)
                    .sound(SoundType.DECORATED_POT).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<HeadMugItem> ITEM = ITEMS.register("head_mug",
            () -> new HeadMugItem(BLOCK.get(), new Item.Properties().stacksTo(16)));
    public static final Supplier<BlockEntityType<HeadMugBlockEntity>> BLOCK_ENTITY = BLOCK_ENTITIES.register("head_mug",
            () -> BlockEntityType.Builder.of(HeadMugBlockEntity::new, BLOCK.get()).build(null));
    public static final Supplier<RecipeSerializer<HeadMugRecipe>> RECIPE = SERIALIZERS.register("head_mug",
            () -> new SimpleCraftingRecipeSerializer<>(HeadMugRecipe::new));

    /** The skull block behind a head item, or null when the item is not a head (mugs themselves are not heads). */
    @Nullable
    public static AbstractSkullBlock skullOf(Item item) {
        return item instanceof BlockItem bi && bi.getBlock() instanceof AbstractSkullBlock skull ? skull : null;
    }

    /** A mug made from {@code head}, carrying the head's player profile when it has one. */
    public static ItemStack mugOf(ItemStack head) {
        ItemStack mug = new ItemStack(ITEM.get());
        mug.set(HEAD.get(), head.getItemHolder());
        mug.set(DataComponents.PROFILE, head.get(DataComponents.PROFILE));
        return mug;
    }

    /** The head a mug was made from (with its profile), or empty for a mug that has none. */
    public static ItemStack headOf(ItemStack mug) {
        Holder<Item> head = mug.get(HEAD.get());
        if (head == null) return ItemStack.EMPTY;
        ItemStack out = new ItemStack(head);
        out.set(DataComponents.PROFILE, mug.get(DataComponents.PROFILE));
        return out;
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
        modBus.addListener(HeadMugs::creativeTab);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(HeadMugGameTest.class));
        if (FMLEnvironment.dist == Dist.CLIENT) HeadMugClient.init(modBus);
    }

    /** One mug per registered head, so creative players can see the whole set. */
    private static void creativeTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() != CreativeModeTabs.FUNCTIONAL_BLOCKS) return;
        for (Item item : BuiltInRegistries.ITEM) {
            if (skullOf(item) != null) e.accept(mugOf(new ItemStack(item)));
        }
    }
}
