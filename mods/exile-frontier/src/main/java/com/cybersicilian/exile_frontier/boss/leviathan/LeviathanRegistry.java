package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlock;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.registry.LoreItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Sapper Leviathan's own registers (docs/bosses/13-sapper-leviathan.md, #2999): the worm, its gorge clod, the
 * gorging cask that wakes it, the Stall's feed chute, its plate lice and goad-hands, the core it drops and its spawn egg. Kept here, as the Mossback's are, so the Frontier's
 * main registry does not grow; {@code ExileFrontier} calls {@link #register} and {@code client/LeviathanClient} draws them.
 */
public final class LeviathanRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    /** The Stall's feed chute: the cask is rolled into it. Hangar plate's rules: it does not break or burn. */
    public static final DeferredBlock<FeedChuteBlock> FEED_CHUTE = BLOCKS.registerBlock("feed_chute", FeedChuteBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.NETHERITE_BLOCK).noLootTable());
    public static final DeferredItem<BlockItem> FEED_CHUTE_ITEM = ITEMS.registerSimpleBlockItem(FEED_CHUTE);
    /** A plate louse: two scuttle out of a seam when a plate breaks ({@link PlateLouseEntity}). */
    public static final DeferredHolder<EntityType<?>, EntityType<PlateLouseEntity>> PLATE_LOUSE =
            ENTITIES.register("plate_louse", () -> EntityType.Builder.<PlateLouseEntity>of(PlateLouseEntity::new, MobCategory.MONSTER)
                    .sized(0.5F, 0.3F).fireImmune().clientTrackingRange(8).build(ExileFrontier.MOD_ID + ":plate_louse"));
    /** A goad-hand: the Stall's muster, a two-pole automaton handler ({@link GoadHandEntity}). No part in the fight. */
    public static final DeferredHolder<EntityType<?>, EntityType<GoadHandEntity>> GOAD_HAND =
            ENTITIES.register("goad_hand", () -> EntityType.Builder.<GoadHandEntity>of(GoadHandEntity::new, MobCategory.MONSTER)
                    .sized(0.75F, 1.75F).fireImmune().clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":goad_hand"));

    /** The worm: its box is the collar and head; its 48-block body is its part hitboxes ({@link LeviathanRig#PARTS}). */
    public static final DeferredHolder<EntityType<?>, EntityType<SapperLeviathanEntity>> SAPPER_LEVIATHAN =
            ENTITIES.register("sapper_leviathan", () -> EntityType.Builder.<SapperLeviathanEntity>of(
                    SapperLeviathanEntity::new, MobCategory.MONSTER)
                    .sized(5.0F, 4.5F).fireImmune().clientTrackingRange(20).build(ExileFrontier.MOD_ID + ":sapper_leviathan"));
    /** Its retch: a clod of chewed spoil glistening with carbide grit ({@link GorgeClod}). */
    public static final DeferredHolder<EntityType<?>, EntityType<GorgeClod>> GORGE_CLOD =
            ENTITIES.register("gorge_clod", () -> EntityType.Builder.<GorgeClod>of(GorgeClod::new, MobCategory.MISC)
                    .sized(0.6F, 0.6F).fireImmune().clientTrackingRange(10).updateInterval(2)
                    .build(ExileFrontier.MOD_ID + ":gorge_clod"));

    /** Sixteen raw meat and a bronze hoop, packed in a Create mixer: rolled ahead, it wakes the worm. Used up. */
    public static final DeferredItem<GorgingCaskItem> GORGING_CASK = ITEMS.registerItem("gorging_cask",
            GorgingCaskItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    /** Its core, one per player on the first kill (the Stellar Cannon's frame, Ian's card 2026-12-05 on #563). */
    public static final DeferredItem<Item> LEVIATHAN_CORE = ITEMS.registerItem("leviathan_core", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** Its coupling, dropped on every kill: one of the three the Muster Yard's dais takes to call the Concord (#2074). */
    public static final DeferredItem<Item> YOKE_PIN = ITEMS.registerItem("yoke_pin", LoreItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<Item> SAPPER_LEVIATHAN_SPAWN_EGG = ITEMS.registerItem("sapper_leviathan_spawn_egg",
            p -> new DeferredSpawnEggItem(SAPPER_LEVIATHAN, 0x5b2a24, 0x5f8a6e, p), new Item.Properties());

    public static final DeferredItem<Item> GOAD_HAND_SPAWN_EGG = ITEMS.registerItem("goad_hand_spawn_egg",
            p -> new DeferredSpawnEggItem(GOAD_HAND, 0x2a2622, 0xb08a3c, p), new Item.Properties());

    private LeviathanRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(SAPPER_LEVIATHAN.get(), SapperLeviathanEntity.createAttributes().build());
            e.put(PLATE_LOUSE.get(), PlateLouseEntity.attributes().build());
            e.put(GOAD_HAND.get(), GoadHandEntity.attributes().build());
        });
        modBus.addListener(LeviathanRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(GORGING_CASK.get());
        event.accept(LEVIATHAN_CORE.get());
        event.accept(YOKE_PIN.get());
        event.accept(SAPPER_LEVIATHAN_SPAWN_EGG.get());
        event.accept(GOAD_HAND_SPAWN_EGG.get());
        event.accept(FEED_CHUTE_ITEM.get());
        event.accept(BossOmenBlock.stack(SAPPER_LEVIATHAN.get())); // its omen plays its rise (#2999 audit)
    }
}
