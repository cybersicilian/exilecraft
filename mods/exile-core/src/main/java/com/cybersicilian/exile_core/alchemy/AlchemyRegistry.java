package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.resources.ResourceLocation;
import com.mojang.serialization.Codec;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Blocks, items, block entities, data components and the attachment of the alchemy system (Alchemy tab). */
public final class AlchemyRegistry {
    private AlchemyRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    // --- data components ---
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AlchemyComponents.Brew>> BREW =
            COMPONENTS.registerComponentType("alchemy_brew",
                    b -> b.persistent(AlchemyComponents.Brew.CODEC).networkSynchronized(AlchemyComponents.Brew.STREAM));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AlchemyComponents.Coating>> COATING =
            COMPONENTS.registerComponentType("alchemy_coating",
                    b -> b.persistent(AlchemyComponents.Coating.CODEC).networkSynchronized(AlchemyComponents.Coating.STREAM));
    /** A blade's second coating, which only a Poisoner (Throwing) puts on and only a throw carries (#2929). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AlchemyComponents.Coating>> COATING_SECOND =
            COMPONENTS.registerComponentType("alchemy_coating_second",
                    b -> b.persistent(AlchemyComponents.Coating.CODEC).networkSynchronized(AlchemyComponents.Coating.STREAM));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AlchemyComponents.Card>> CARD =
            COMPONENTS.registerComponentType("alchemy_card",
                    b -> b.persistent(AlchemyComponents.Card.CODEC).networkSynchronized(AlchemyComponents.Card.STREAM));
    /** How finely an ingredient is ground, 0 to 1. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> GRIND =
            COMPONENTS.registerComponentType("alchemy_grind",
                    b -> b.persistent(Codec.floatRange(0f, 1f)).networkSynchronized(ByteBufCodecs.FLOAT));

    // --- blocks ---
    /**
     * The Cauldron (Ian, 29 Nov 2026: one cauldron, not a vanilla one beside an alchemist's one): the iron tier of
     * the cauldron family, replacing the vanilla cauldron (whose recipe now makes this, and whose placed blocks
     * convert). It was exile_core:alchemist_cauldron; the alias keeps old worlds and stacks.
     */
    public static final DeferredBlock<AlchemistCauldronBlock> CAULDRON = BLOCKS.registerBlock("cauldron",
            AlchemistCauldronBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .requiresCorrectToolForDrops().strength(2.0f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<AlchemyBenchBlock> BENCH = BLOCKS.registerBlock("alchemy_bench",
            AlchemyBenchBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(2.5f).sound(SoundType.WOOD).noOcclusion());   // a table: the floor under it still draws

    /** The Act 0 vessel: formed from clay, fired in the pit kiln, set over a campfire; water and basic draughts only. */
    public static final DeferredBlock<AlchemistCauldronBlock> CLAY_CAULDRON = BLOCKS.registerBlock("clay_cauldron",
            p -> new AlchemistCauldronBlock(p, AlchemistCauldronBlock.CLAY), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.8f).sound(SoundType.DECORATED_POT).noOcclusion());

    public static final Supplier<BlockEntityType<AlchemistCauldronBlockEntity>> CAULDRON_BE =
            BLOCK_ENTITIES.register("cauldron",
                    () -> BlockEntityType.Builder.of(AlchemistCauldronBlockEntity::new, CAULDRON.get(), CLAY_CAULDRON.get()).build(null));
    /** The Alchemy bench, the apothecary's hub: its entity hosts the recipe-card rack (Ian, 2026-12-03). */
    public static final Supplier<BlockEntityType<AlchemyBenchBlockEntity>> BENCH_BE =
            BLOCK_ENTITIES.register("alchemy_bench",
                    () -> BlockEntityType.Builder.of(AlchemyBenchBlockEntity::new, BENCH.get()).build(null));

    // --- items ---
    public static final DeferredItem<BlockItem> CAULDRON_ITEM = ITEMS.registerSimpleBlockItem(CAULDRON);
    public static final DeferredItem<BlockItem> BENCH_ITEM = ITEMS.registerSimpleBlockItem(BENCH);
    public static final DeferredItem<BlockItem> CLAY_CAULDRON_ITEM = ITEMS.registerSimpleBlockItem(CLAY_CAULDRON);

    public static final DeferredItem<BrewItem> FLASK = ITEMS.register("flask",
            () -> new BrewItem(BrewKind.FLASK, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BrewItem> DRAUGHT = ITEMS.register("draught",
            () -> new BrewItem(BrewKind.DRAUGHT, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<BrewItem> COATING_VIAL = ITEMS.register("coating",
            () -> new BrewItem(BrewKind.COATING, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<RecipeCardItem> RECIPE_CARD = ITEMS.register("recipe_card",
            () -> new RecipeCardItem(new Item.Properties().stacksTo(1)));

    /** The rig (Alchemy tab): paddle stirs, ladle pulls toward the centre, bellows heat, mortar grinds. */
    public static final DeferredItem<Item> PADDLE = ITEMS.registerSimpleItem("paddle", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> LADLE = ITEMS.registerSimpleItem("ladle", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BELLOWS = ITEMS.registerSimpleItem("bellows", new Item.Properties().stacksTo(1));
    public static final DeferredItem<MortarItem> MORTAR = ITEMS.register("mortar_and_pestle",
            () -> new MortarItem(new Item.Properties().stacksTo(1)));
    /** An empty flask body, cast in glass (placeholder until the smeltery casts it). */
    public static final DeferredItem<Item> FLASK_BODY = ITEMS.registerSimpleItem("flask_body", new Item.Properties().stacksTo(16));

    /** Salts (Materials tab chemistry); placeholders until the chemistry thread adds the real ones. */
    public static final DeferredItem<Item> SEA_SALT = ITEMS.registerSimpleItem("sea_salt");
    public static final DeferredItem<Item> BITTERN_RESIDUE = ITEMS.registerSimpleItem("bittern_residue");
    public static final DeferredItem<Item> ROCK_SALT = ITEMS.registerSimpleItem("rock_salt");
    // Saltpeter is ChemLib's potassium nitrate (#c:dusts/saltpeter, the Chemist's lab nitre bed): one item per compound (#1651)
    public static final DeferredItem<Item> ALUM = ITEMS.registerSimpleItem("alum");
    /** Synthetic ultramarine (#1527): the blue rare ink and glazes take in lapis's place, mixed hot from alumina,
     *  quartz, salt, sulfur and charcoal (Guimet's process). A pigment, not a stone: it cuts nothing. */
    public static final DeferredItem<Item> ULTRAMARINE = ITEMS.registerSimpleItem("ultramarine");
    /** Brushed from a living gilded critter (critters/GiltBrushing, #488); the Gilded finish. */
    public static final DeferredItem<Item> GILT = ITEMS.registerSimpleItem("gilt");

    /**
     * The eight keystone herbs (#1310; stormbloom, docs/sky-life.md): each a plant ({@code exile_core:<herb>}, replanted from its item) whose flower
     * opens only at its moment, and the picked flower ({@code exile_core:<herb>_bloom}), the cauldron's ingredient.
     * Flickerroot glows faintly while open, so a cave of it blinks.
     */
    public static final Map<KeystoneHerbBlock.Herb, DeferredBlock<KeystoneHerbBlock>> HERBS = new EnumMap<>(KeystoneHerbBlock.Herb.class);
    public static final Map<KeystoneHerbBlock.Herb, DeferredItem<Item>> HERB_BLOOMS = new EnumMap<>(KeystoneHerbBlock.Herb.class);

    static {
        for (KeystoneHerbBlock.Herb h : KeystoneHerbBlock.Herb.values()) {
            int glow = h == KeystoneHerbBlock.Herb.FLICKERROOT ? 6 : 0;
            DeferredBlock<KeystoneHerbBlock> b = BLOCKS.registerBlock(h.getSerializedName(), p -> new KeystoneHerbBlock(h, p),
                    BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().randomTicks()
                            .sound(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY)
                            .lightLevel(s -> s.getValue(KeystoneHerbBlock.BLOOM).open() ? glow : 0));
            HERBS.put(h, b);
            ITEMS.registerSimpleBlockItem(b);
            HERB_BLOOMS.put(h, ITEMS.registerSimpleItem(h.getSerializedName() + "_bloom"));
        }
    }

    // --- attachment ---
    /** The player's alchemy: Ledger, used elements, active brews. Kept through death; active brews end at death. */
    public static final Supplier<AttachmentType<AlchemyData>> DATA = ATTACHMENTS.register("alchemy",
            () -> AttachmentType.serializable(AlchemyData::new).copyOnDeath().build());

    static void register(IEventBus modBus) {
        OffhandUse.register("exile_core.ledger.offhand.mortar", s -> s.is(MORTAR.get()));
        OffhandUse.register("exile_core.ledger.offhand.cauldron", s ->
                s.is(PADDLE.get()) || s.is(LADLE.get()) || s.is(BELLOWS.get()));
        ResourceLocation old = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "alchemist_cauldron");
        ResourceLocation now = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "cauldron");
        BLOCKS.addAlias(old, now);
        ITEMS.addAlias(old, now);
        BLOCK_ENTITIES.addAlias(old, now);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        Steeping.register(modBus);   // item recipes steeped in water or a finished brew (#3060)
        // the bench's shelf (#1863) is a container like any other
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) ->
                com.cybersicilian.exile_core.storage.TableShelf.lend(e, BENCH_BE.get()));
    }
}
