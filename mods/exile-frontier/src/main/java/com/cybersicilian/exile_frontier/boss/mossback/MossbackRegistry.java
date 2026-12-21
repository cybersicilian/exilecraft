package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Mossback shrine's own registers (#2578): the heart plinth that wakes the Engine, Hollow's arch walls, the cog it
 * tosses, and the arena guard's block events ({@link MossbackGuard}). Kept here so the Frontier's main registry does not
 * grow; the Engine itself and its cogvines stay in {@code FrontierRegistries}.
 */
public final class MossbackRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** The parts its gear frame takes, and the crank that turns it (Create's, named by tag so nothing needs Create). */
    static final TagKey<Item> COGWHEELS = TagKey.create(Registries.ITEM, ExileFrontier.id("mossback/cogwheels"));
    static final TagKey<Item> SHAFTS = TagKey.create(Registries.ITEM, ExileFrontier.id("mossback/shafts"));
    static final TagKey<Item> BRONZE = TagKey.create(Registries.ITEM,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ingots/bronze"));
    static final TagKey<Item> CRANKS = TagKey.create(Registries.ITEM, ExileFrontier.id("mossback/cranks"));

    /** The heart plinth: shrine work, unbreakable, no drop; its item is for builders in creative. */
    public static final DeferredBlock<MossbackPlinthBlock> MOSSBACK_PLINTH = BLOCKS.registerBlock("mossback_plinth",
            MossbackPlinthBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_NYLIUM)
                    .strength(-1.0F, 3_600_000.0F).noLootTable().sound(SoundType.COPPER).noOcclusion().lightLevel(s -> 4)
                    .pushReaction(PushReaction.BLOCK));
    /** Hollow's arch walls: grown cogvine in a solid tangle, up for the fight and gone when it ends (no item, no drop). */
    public static final DeferredBlock<Block> MOSSBACK_VINE_WALL = BLOCKS.registerSimpleBlock("mossback_vine_wall",
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(-1.0F, 3_600_000.0F).noLootTable()
                    .sound(SoundType.CAVE_VINES).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> MOSSBACK_PLINTH_ITEM = ITEMS.registerSimpleBlockItem(MOSSBACK_PLINTH);
    public static final Supplier<BlockEntityType<MossbackPlinthBlockEntity>> MOSSBACK_PLINTH_ENTITY =
            BLOCK_ENTITIES.register("mossback_plinth", () -> BlockEntityType.Builder.of(
                    MossbackPlinthBlockEntity::new, MOSSBACK_PLINTH.get()).build(null));

    /** The Cog Toss's cog: a 1-block brass cogwheel hopping along the floor. */
    public static final DeferredHolder<EntityType<?>, EntityType<MossbackCog>> MOSSBACK_COG = ENTITIES.register("mossback_cog",
            () -> EntityType.Builder.<MossbackCog>of(MossbackCog::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).fireImmune().clientTrackingRange(10).updateInterval(2)
                    .build(ExileFrontier.MOD_ID + ":mossback_cog"));

    /** Dissonant's rolling plate: a shed shell that rolls three lanes and topples into a stall (#3100). */
    public static final DeferredHolder<EntityType<?>, EntityType<MossbackPlate>> MOSSBACK_PLATE = ENTITIES.register("mossback_plate",
            () -> EntityType.Builder.<MossbackPlate>of(MossbackPlate::new, MobCategory.MONSTER)
                    .sized(1.2F, 0.9F).fireImmune().clientTrackingRange(10).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":mossback_plate"));

    private MossbackRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(MossbackRegistry::tab);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) ->
                e.put(MOSSBACK_PLATE.get(), MossbackPlate.createAttributes().build()));
        NeoForge.EVENT_BUS.addListener(MossbackGuard::onPlace);
        NeoForge.EVENT_BUS.addListener(MossbackGuard::onBreak);
        NeoForge.EVENT_BUS.addListener(MossbackGuard::onDetonate);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == FrontierRegistries.TAB.get()) event.accept(MOSSBACK_PLINTH_ITEM.get());
    }
}
