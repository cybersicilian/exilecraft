package com.cybersicilian.exile_frontier.boss.lichlord;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.registry.LoreItem;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Lich Lord's own registers (docs/bosses/33-lich-lord.md): he and the prisoners of his court, his throne, the Pale
 * Court's blocks, his lieutenants' three Signets, and his drops (the Unmourned Crown, Kithbone, the Empty Cup). Kept
 * here so the Frontier's main registry does not grow.
 */
public final class LichLordRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** Any lieutenant's Signet: what the throne takes. */
    public static final TagKey<Item> SIGNETS = TagKey.create(Registries.ITEM, ExileFrontier.id("lich_signets"));

    private static BlockBehaviour.Properties court(MapColor colour, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(colour).strength(-1.0F, 3_600_000.0F).noLootTable().sound(sound)
                .pushReaction(PushReaction.BLOCK);
    }

    /** The throne in the sanctum of the Fortress of Solitude: a Signet in its arm calls him. */
    public static final DeferredBlock<LichThroneBlock> LICH_THRONE = BLOCKS.registerBlock("lich_throne", LichThroneBlock::new,
            court(MapColor.COLOR_PURPLE, SoundType.DEEPSLATE_BRICKS).noOcclusion());
    /** The Pale Court's floor. */
    public static final DeferredBlock<Block> PALE_TILE = BLOCKS.registerSimpleBlock("pale_tile", court(MapColor.QUARTZ, SoundType.CALCITE));
    /** The court's ribs: its bridges and pillars. */
    public static final DeferredBlock<Block> COURT_RIB = BLOCKS.registerSimpleBlock("court_rib", court(MapColor.SAND, SoundType.BONE_BLOCK));
    /** A rib of Sunder's wall: a few blows break it, and it gives nothing. */
    public static final DeferredBlock<Block> RIB_WALL = BLOCKS.registerSimpleBlock("rib_wall", BlockBehaviour.Properties.of()
            .mapColor(MapColor.SAND).strength(0.9F, 2.0F).noLootTable().sound(SoundType.BONE_BLOCK).pushReaction(PushReaction.BLOCK));
    /** A gibbet at the court's rim. */
    public static final DeferredBlock<GibbetBlock> GIBBET = BLOCKS.registerBlock("gibbet", GibbetBlock::new,
            court(MapColor.METAL, SoundType.CHAIN).noOcclusion());

    public static final DeferredItem<BlockItem> LICH_THRONE_ITEM = ITEMS.registerSimpleBlockItem(LICH_THRONE);
    public static final DeferredItem<BlockItem> PALE_TILE_ITEM = ITEMS.registerSimpleBlockItem(PALE_TILE);
    public static final DeferredItem<BlockItem> COURT_RIB_ITEM = ITEMS.registerSimpleBlockItem(COURT_RIB);
    public static final DeferredItem<BlockItem> RIB_WALL_ITEM = ITEMS.registerSimpleBlockItem(RIB_WALL);
    public static final DeferredItem<BlockItem> GIBBET_ITEM = ITEMS.registerSimpleBlockItem(GIBBET);

    private static DeferredItem<Item> relic(String name) {
        return ITEMS.registerItem(name, LoreItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    }

    /** The lieutenants' Signets: each drops his own; any one, pressed into the throne, calls the Lich Lord. */
    public static final DeferredItem<Item> CONFESSORS_SIGNET = relic("confessors_signet");
    public static final DeferredItem<Item> CUPBEARERS_SIGNET = relic("cupbearers_signet");
    public static final DeferredItem<Item> CASTELLANS_SIGNET = relic("castellans_signet");
    /** The Unmourned Crown: his core, for his bestiary page and the Recurrence. */
    public static final DeferredItem<Item> UNMOURNED_CROWN = relic("unmourned_crown");
    /** The Empty Cup, the cup nobody brought him (his trophy). */
    public static final DeferredItem<Item> EMPTY_CUP = relic("empty_cup");
    /** Kithbone, bone of the court. Exile Tinkers turns it into plating, Kinship; until then it is plain. */
    public static final DeferredItem<Item> KITHBONE = ITEMS.registerItem("kithbone", LoreItem::new, new Item.Properties());

    public static final DeferredHolder<EntityType<?>, EntityType<LichLordEntity>> LICH_LORD = ENTITIES.register("lich_lord",
            () -> EntityType.Builder.<LichLordEntity>of(LichLordEntity::new, MobCategory.MONSTER)
                    .sized(1.9F, 7.0F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":lich_lord"));
    public static final DeferredHolder<EntityType<?>, EntityType<CourtPrisoner>> COURT_PRISONER = ENTITIES.register("court_prisoner",
            () -> EntityType.Builder.<CourtPrisoner>of(CourtPrisoner::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).noSave().clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":court_prisoner"));
    public static final DeferredItem<Item> LICH_LORD_SPAWN_EGG = ITEMS.registerItem("lich_lord_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(LICH_LORD, 0x2a2233, 0xd9d2c0, p), new Item.Properties());

    private LichLordRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(LichLordRegistry::tab);
        modBus.addListener(LichLordRegistry::attributes);
        Lieutenant.init();
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(LICH_LORD.get(), LichLordEntity.createAttributes().build());
        event.put(COURT_PRISONER.get(), CourtPrisoner.createAttributes().build());
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        List.of(CONFESSORS_SIGNET, CUPBEARERS_SIGNET, CASTELLANS_SIGNET, UNMOURNED_CROWN, EMPTY_CUP, KITHBONE,
                LICH_LORD_SPAWN_EGG).forEach(i -> event.accept(i.get()));
        List.of(LICH_THRONE_ITEM, PALE_TILE_ITEM, COURT_RIB_ITEM, RIB_WALL_ITEM, GIBBET_ITEM).forEach(i -> event.accept(i.get()));
    }
}
