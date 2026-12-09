package com.cybersicilian.exile_core.hunt.pelt;

import com.cybersicilian.exile.rules.hunt.PeltRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import com.cybersicilian.exile_core.hunt.pelt.client.PeltClient;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Pelts (#1236; docs/mob-uses-and-factions.md § 1): every species in {@code #exile_core:pelted} drops a pelt to its
 * player killer ({@link PeltModifier}, odds in {@link PeltRules}). The pelt names its species ({@link #SPECIES}, as
 * {@link HuntTrophies#TROPHY} does a trophy's) and has two uses: it is a raw hide ({@code #exile_core:raw_hides}), so
 * it tans into leather; or, rubbed with salt ({@link SaltRecipe}) and hung whole on a drying rack, it dries into a
 * {@link PeltRugBlock pelt rug}. The rug carries {@link HuntTrophies#TROPHY}, so the furniture table scores it on the
 * hunt row and a museum takes it as a donation, with no code of theirs; it does not ward (block tag
 * {@code exile_core:hunt/no_ward}): the ward stays the 50th kill's.
 */
public final class Pelts {
    private Pelts() {}

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);
    static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExileCore.MODID);

    /** The species a pelt was taken from, an entity type id. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> SPECIES =
            COMPONENTS.registerComponentType("pelt_species",
                    b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));
    /** A pelt rubbed with salt, ready to dry whole. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> SALTED =
            COMPONENTS.registerComponentType("salted",
                    b -> b.persistent(Codec.unit(Unit.INSTANCE)).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    /** A salted raw meat cut rubbed with saltpeter too (the pink cure, #2455): once cured it keeps twice as long. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> NITRE =
            COMPONENTS.registerComponentType("nitre",
                    b -> b.persistent(Codec.unit(Unit.INSTANCE)).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    /** Species that drop a pelt. */
    public static final TagKey<EntityType<?>> PELTED = TagKey.create(Registries.ENTITY_TYPE, id("pelted"));

    public static final DeferredItem<PeltItem> PELT = ITEMS.register("pelt", () -> new PeltItem(new Item.Properties().stacksTo(16)));
    public static final DeferredBlock<PeltRugBlock> RUG = BLOCKS.registerBlock("pelt_rug", PeltRugBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.2f).sound(SoundType.WOOL).noOcclusion()
                    .pushReaction(PushReaction.DESTROY).ignitedByLava());
    public static final DeferredItem<PeltRugItem> RUG_ITEM = ITEMS.register("pelt_rug",
            () -> new PeltRugItem(RUG.get(), new Item.Properties().stacksTo(16)));
    public static final Supplier<BlockEntityType<PeltRugBlockEntity>> RUG_ENTITY = BLOCK_ENTITIES.register("pelt_rug",
            () -> BlockEntityType.Builder.of(PeltRugBlockEntity::new, RUG.get()).build(null));
    public static final Supplier<RecipeSerializer<SaltRecipe>> SALTING = SERIALIZERS.register("pelt_salting",
            () -> new SimpleCraftingRecipeSerializer<>(SaltRecipe::new));
    public static final Supplier<RecipeSerializer<NitreRecipe>> NITRING = SERIALIZERS.register("nitre_curing",
            () -> new SimpleCraftingRecipeSerializer<>(NitreRecipe::new));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
        LOOT_MODIFIERS.register("pelts", () -> PeltModifier.CODEC);
        LOOT_MODIFIERS.register(modBus);
        modBus.addListener(Pelts::creativeTab);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(PeltGameTest.class));
        if (FMLEnvironment.dist == Dist.CLIENT) PeltClient.init(modBus);
    }

    /** A pelt of this species. */
    public static ItemStack peltOf(EntityType<?> type) {
        ItemStack pelt = new ItemStack(PELT.get());
        pelt.set(SPECIES.get(), BuiltInRegistries.ENTITY_TYPE.getKey(type));
        return pelt;
    }

    /** A rug of this species: a trophy to every system that reads {@link HuntTrophies#TROPHY}. */
    public static ItemStack rugOf(ResourceLocation species) {
        ItemStack rug = new ItemStack(RUG_ITEM.get());
        rug.set(HuntTrophies.TROPHY.get(), species);
        return rug;
    }

    /**
     * What a drying rack hands back for {@code input}: a rug dried from a pelt is that pelt's species' rug; anything
     * else is {@code output} unchanged. Called by {@code mixin/DryingRackKeepsMixin} as the rack finishes.
     */
    public static ItemStack dried(ItemStack input, ItemStack output) {
        ResourceLocation species = input.get(SPECIES.get());
        if (species == null || !output.is(RUG_ITEM.get())) return output;
        ItemStack rug = output.copy();
        rug.set(HuntTrophies.TROPHY.get(), species);
        return rug;
    }

    /** The entity type a pelt or rug names, if it is still registered. */
    public static Optional<EntityType<?>> type(ResourceLocation species) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(species);
    }

    /** The rug pattern a species takes ({@link PeltRules#pattern}). */
    public static RugPattern patternOf(ResourceLocation species) {
        return RugPattern.byName(PeltRules.pattern(species.toString()));
    }

    /** A pelt and a rug of every pelted species, for creative players. */
    private static void creativeTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() != CreativeModeTabs.INGREDIENTS && e.getTabKey() != CreativeModeTabs.FUNCTIONAL_BLOCKS) return;
        boolean pelts = e.getTabKey() == CreativeModeTabs.INGREDIENTS;
        BuiltInRegistries.ENTITY_TYPE.getTag(PELTED).ifPresent(tag -> tag.forEach(h ->
                e.accept(pelts ? peltOf(h.value()) : rugOf(BuiltInRegistries.ENTITY_TYPE.getKey(h.value())))));
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }
}
