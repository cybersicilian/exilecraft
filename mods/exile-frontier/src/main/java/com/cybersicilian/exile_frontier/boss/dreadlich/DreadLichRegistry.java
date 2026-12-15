package com.cybersicilian.exile_frontier.boss.dreadlich;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.registry.LoreItem;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Sepulchre's own registers (docs/bosses/28-dread-lich.md; #3201): the grave lid and the lectern, the Sexton's
 * Register that calls the Dread Lich and the mausoleum chest it is found in, the Roll Call's wraith, and his drops
 * (Gravewax, the Sexton's Hood, the Register shut). Kept here so the Frontier's main registry does not grow; the Lich
 * and his Cold Skull stay in {@code FrontierRegistries}.
 */
public final class DreadLichRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** Ice and Fire's mausoleum chest: where the Register is found (never crafted). */
    static final ResourceLocation MAUSOLEUM_CHEST = ResourceLocation.fromNamespaceAndPath("iceandfire", "chest/mausoleum_chest");
    /** One mausoleum chest in four holds a Register. */
    static final float REGISTER_CHANCE = 0.25F;

    /** A grave's lid: court work, unbreakable, no drop; its item is for builders in creative. */
    public static final DeferredBlock<GraveLidBlock> GRAVE_LID = BLOCKS.registerBlock("grave_lid", GraveLidBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(-1.0F, 3_600_000.0F).noLootTable()
                    .sound(SoundType.STONE).noOcclusion().pushReaction(PushReaction.BLOCK));
    /** The Sepulchre's lectern, where the Register is laid open. */
    public static final DeferredBlock<SextonsLecternBlock> SEXTONS_LECTERN = BLOCKS.registerBlock("sextons_lectern",
            SextonsLecternBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1.0F, 3_600_000.0F)
                    .noLootTable().sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> GRAVE_LID_ITEM = ITEMS.registerSimpleBlockItem(GRAVE_LID);
    public static final DeferredItem<BlockItem> SEXTONS_LECTERN_ITEM = ITEMS.registerSimpleBlockItem(SEXTONS_LECTERN);

    /** The Sexton's Register: the roll of everyone buried in the Dread Land. Laid open on the lectern, it calls him. */
    public static final DeferredItem<Item> SEXTONS_REGISTER = ITEMS.registerItem("sextons_register", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** The Register, shut: his core, for his bestiary page and the Recurrence. */
    public static final DeferredItem<Item> REGISTER_SHUT = ITEMS.registerItem("register_shut", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** Gravewax, the wax of the Sexton's candles. Exile Tinkers turns it into heads and bindings, Hush; until then it is plain. */
    public static final DeferredItem<Item> GRAVEWAX = ITEMS.registerItem("gravewax", LoreItem::new, new Item.Properties());
    /** The Sexton's Hood, grey funeral linen gone to rags (his trophy). */
    public static final DeferredItem<Item> SEXTONS_HOOD = ITEMS.registerItem("sextons_hood", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    /** A wraith of the Roll Call: no blow, no health, answered by its lid. */
    public static final DeferredHolder<EntityType<?>, EntityType<DreadWraithEntity>> DREAD_WRAITH = ENTITIES.register("dread_wraith",
            () -> EntityType.Builder.<DreadWraithEntity>of(DreadWraithEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.2F).fireImmune().noSave().clientTrackingRange(10).updateInterval(2)
                    .build(ExileFrontier.MOD_ID + ":dread_wraith"));

    private DreadLichRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(DreadLichRegistry::tab);
        NeoForge.EVENT_BUS.addListener(DreadLichRegistry::mausoleumLoot);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        List.of(SEXTONS_REGISTER, REGISTER_SHUT, GRAVEWAX, SEXTONS_HOOD, GRAVE_LID_ITEM, SEXTONS_LECTERN_ITEM)
                .forEach(i -> event.accept(i.get()));
    }

    /** The Register rides in Ice and Fire's mausoleum chests, as a pool of its own. */
    private static void mausoleumLoot(LootTableLoadEvent event) {
        if (!MAUSOLEUM_CHEST.equals(event.getName())) return;
        event.getTable().addPool(LootPool.lootPool()
                .add(LootItem.lootTableItem(SEXTONS_REGISTER.get()))
                .when(LootItemRandomChanceCondition.randomChance(REGISTER_CHANCE))
                .build());
    }
}
