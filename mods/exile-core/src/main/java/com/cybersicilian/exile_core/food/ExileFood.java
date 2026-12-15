package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.event.EntityTicks;
import net.minecraft.world.entity.projectile.FishingHook;
import com.cybersicilian.exile.rules.FoodConfig;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.client.FoodClient;
import com.cybersicilian.exile_core.food.kitchen.CooksTableBlock;
import com.cybersicilian.exile_core.food.kitchen.CooksTableBlockEntity;
import com.cybersicilian.exile_core.food.kitchen.KitchenRecipes;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The food system (Design tab: Calories and cuisine; Flora, fauna and food tab): calories in place of hunger, the
 * four food tiers, spoilage by batch day, variety hearts, table effects and the built kitchen around a Cook's Table.
 * {@link #init} is the one line ExileCore calls.
 */
public final class ExileFood {
    public static final FoodConfig CFG = FoodConfig.DEFAULTS;

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    static final DeferredRegister<net.minecraft.world.level.storage.loot.functions.LootItemFunctionType<?>> LOOT_FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, ExileCore.MODID);
    /** {@code exile_core:spoil}: loot food aged to a stage of spoilage ({@link SpoilLoot}). */
    public static final DeferredHolder<net.minecraft.world.level.storage.loot.functions.LootItemFunctionType<?>,
            net.minecraft.world.level.storage.loot.functions.LootItemFunctionType<SpoilLoot>> SPOIL_LOOT =
            LOOT_FUNCTIONS.register("spoil", () -> new net.minecraft.world.level.storage.loot.functions.LootItemFunctionType<>(SpoilLoot.CODEC));

    /** A food stack's batch day, grade and cook level. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FoodStamp>> STAMP =
            COMPONENTS.registerComponentType("food_stamp",
                    b -> b.persistent(FoodStamp.CODEC).networkSynchronized(FoodStamp.STREAM_CODEC));

    /** On a spoiling food fluid's stack: its averaged batch ({@link FoodFluids}, #1051). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FluidBatch>> FLUID_BATCH =
            COMPONENTS.registerComponentType("fluid_batch",
                    b -> b.persistent(FluidBatch.CODEC).networkSynchronized(FluidBatch.STREAM_CODEC));

    /** A salted cut cured on a larder (#706): keeps {@link com.cybersicilian.exile.rules.Curing#KEEPS} times as long, safe raw. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.util.Unit>> CURED =
            COMPONENTS.registerComponentType("cured", b -> b.persistent(com.mojang.serialization.Codec.unit(net.minecraft.util.Unit.INSTANCE))
                    .networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE)));

    /**
     * A crop's produce that tastes better (#1014): stamped by Exile Genomics when the crop shows the savoury flavor gene;
     * a dish with savoury ingredients grades higher ({@link Cooking#withFlavor}).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.util.Unit>> SAVOURY =
            COMPONENTS.registerComponentType("savoury", b -> b.persistent(com.mojang.serialization.Codec.unit(net.minecraft.util.Unit.INSTANCE))
                    .networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE)));

    /**
     * A meat or sausage rubbed with spice mix at a smoking station ({@link Spicing}, #1402): it flavours the dish it goes
     * into like a savoury ingredient ({@link Cooking#withFlavor}).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.util.Unit>> SPICED =
            COMPONENTS.registerComponentType("spiced", b -> b.persistent(com.mojang.serialization.Codec.unit(net.minecraft.util.Unit.INSTANCE))
                    .networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE)));

    /**
     * The mercury and arsenic a food carries out of smog ({@link GrownWhere}, #2385). Read by #981 for the body, the tell
     * and the cure; tainted stacks merge keeping the worse load ({@link FoodStacks}).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.cybersicilian.exile.rules.Toxins.Load>> TOXINS =
            COMPONENTS.registerComponentType("toxins",
                    b -> b.persistent(GrownWhere.LOAD_CODEC).networkSynchronized(GrownWhere.LOAD_STREAM));

    /** A dish's cook-chosen table effects and, for a signature dish, its name ({@link SignatureDish}, #1822). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SignatureDish>> SIGNATURE =
            COMPONENTS.registerComponentType("signature_dish",
                    b -> b.persistent(SignatureDish.CODEC).networkSynchronized(SignatureDish.STREAM_CODEC));

    /** The food system's player state; kept through death like PlayerData. */
    public static final Supplier<AttachmentType<FoodState>> STATE =
            ATTACHMENTS.register("food", () -> AttachmentType.serializable(FoodState::new).copyOnDeath().build());

    /** On a {@link Vessels} block entity: the character who last used it (its id), credited when a batch finishes. */
    public static final Supplier<AttachmentType<java.util.UUID>> VESSEL_COOK = ATTACHMENTS.register("vessel_cook",
            () -> AttachmentType.builder(() -> net.minecraft.Util.NIL_UUID).serialize(net.minecraft.core.UUIDUtil.CODEC).build());

    /** What rotten food becomes; compost turns it back into soil (Design tab: food spoils). */
    public static final DeferredItem<Item> ROT = ITEMS.registerSimpleItem("rot", new Item.Properties());

    /** Act 9's food for a voyage (#926): sealed at a Cook's Table with a cold store, it never spoils (foods row). */
    public static final DeferredItem<Item> SPACE_RATION = ITEMS.registerSimpleItem("space_ration", new Item.Properties()
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(8).saturationModifier(0.6f).build()));

    /** The late tables (docs/late-tables.md): the Deep Table's two dishes (Act 6) and the Void Table's two (Act 8). */
    public static final DeferredItem<Item> LAMPLIT_CHOWDER = lateDish("lamplit_chowder", 10, 0.8f);
    public static final DeferredItem<Item> BLOOM_BERRY_TART = lateDish("bloom_berry_tart", 7, 0.6f);
    public static final DeferredItem<Item> CHORUS_DUMPLINGS = lateDish("chorus_dumplings", 10, 0.8f);
    public static final DeferredItem<Item> CHORUS_BRITTLE = lateDish("chorus_brittle", 5, 0.4f);

    private static DeferredItem<Item> lateDish(String id, int nutrition, float saturation) {
        return ITEMS.registerSimpleItem(id, new Item.Properties().food(
                new net.minecraft.world.food.FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build()));
    }

    /** The spice kitchen's intermediate (#1373): spices ground under the pestle on the Prep Table, milled by Create. */
    public static final DeferredItem<Item> SPICE_MIX = ITEMS.registerSimpleItem("spice_mix", new Item.Properties());

    public static final DeferredBlock<CooksTableBlock> COOKS_TABLE = BLOCKS.registerBlock("cooks_table", CooksTableBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> COOKS_TABLE_ITEM = ITEMS.registerSimpleBlockItem(COOKS_TABLE);

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<CooksTableBlockEntity>> COOKS_TABLE_BE = BLOCK_ENTITIES.register("cooks_table",
            () -> BlockEntityType.Builder.of(CooksTableBlockEntity::new, COOKS_TABLE.get()).build(null));

    /** The larder (#706, docs/food-systems.md): four hooks where salted cuts cure in a cool room. */
    public static final DeferredBlock<com.cybersicilian.exile_core.food.larder.LarderBlock> LARDER = BLOCKS.registerBlock("larder",
            com.cybersicilian.exile_core.food.larder.LarderBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> LARDER_ITEM = ITEMS.registerSimpleBlockItem(LARDER);

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<com.cybersicilian.exile_core.food.larder.LarderBlockEntity>> LARDER_BE =
            BLOCK_ENTITIES.register("larder", () -> BlockEntityType.Builder.of(
                    com.cybersicilian.exile_core.food.larder.LarderBlockEntity::new, LARDER.get()).build(null));

    private ExileFood() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        StoredFood.register();   // its settled-day attachment joins ATTACHMENTS (#84)
        ATTACHMENTS.register(modBus);
        // the cook's table's shelf (#1863) is a container like any other
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) ->
                com.cybersicilian.exile_core.storage.TableShelf.lend(e, COOKS_TABLE_BE.get()));
        LOOT_FUNCTIONS.register(modBus);
        GrownWhere.LOOT_MODIFIERS.register(modBus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(GrownWhere::onFished);   // fish carry the water's load (#2456)
        com.cybersicilian.exile_core.food.campfire.CampfireRegistry.init(modBus);
        Beverages.init(modBus);
        com.cybersicilian.exile_core.food.husbandry.Livestock.init(modBus);
        com.cybersicilian.exile_core.food.pickle.PickleRegistry.init(modBus);
        com.cybersicilian.exile_core.food.larder.KegWork.register();   // Brewin's keg, a station a brewer works (#2806)
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(COOKS_TABLE_ITEM.get());
                e.accept(LARDER_ITEM.get());
            }
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(ROT.get());
                e.accept(SPICE_MIX.get());
            }
            if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
                e.accept(SPACE_RATION.get());
                e.accept(LAMPLIT_CHOWDER.get());
                e.accept(BLOOM_BERRY_TART.get());
                e.accept(CHORUS_DUMPLINGS.get());
                e.accept(CHORUS_BRITTLE.get());
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT) FoodClient.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.food.client.BowDrillClient.init(modBus);

        IEventBus game = NeoForge.EVENT_BUS;
        game.register(new FoodEvents());
        game.register(new KeenNose());
        EntityTicks.server(FishingHook.class, TautLine::onTick);
        game.register(new TableVerbs());   // the cuisine table effects (#2191)
        game.register(new Vessels());
        game.register(new Spicing());   // spice mix rubbed in at the smoking station (#1402)
        game.register(new StoredFood());   // containers age food at the room's rate and merge stacks (#84)
        game.addListener((AddReloadListenerEvent e) -> {
            e.addListener(KitchenRecipes.INSTANCE);
            e.addListener(com.cybersicilian.exile_core.food.kitchen.Handwork.INSTANCE);
            e.addListener(Beverages.INSTANCE);
            e.addListener(FoodEffectStrip.INSTANCE);
        });
        game.addListener((RegisterCommandsEvent e) -> FoodCommand.register(e.getDispatcher()));
    }
}
