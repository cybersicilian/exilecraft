package com.cybersicilian.exile_frontier.boss.harrier;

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
import net.minecraft.world.level.block.Block;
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
 * The Iron Harrier's own registers (docs/bosses/15-iron-harrier.md, #3001): the ornithopter, its bomb, the falconer's
 * lure that calls it, the core it drops and its spawn egg. Kept here, as the Leviathan's are, so the Frontier's main
 * registry does not grow; {@code ExileFrontier} calls {@link #register} and {@code client/HarrierClient} draws them.
 */
public final class HarrierRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    /** The ornithopter: its box is its hull; its wings, sails, talons and bay are its part hitboxes. */
    public static final DeferredHolder<EntityType<?>, EntityType<IronHarrierEntity>> IRON_HARRIER =
            ENTITIES.register("iron_harrier", () -> EntityType.Builder.<IronHarrierEntity>of(
                    IronHarrierEntity::new, MobCategory.MONSTER)
                    .sized(4.0F, 4.0F).fireImmune().clientTrackingRange(20).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":iron_harrier"));
    /** Its bomb: a finned iron bomb out of the bay ({@link HarrierBomb}). */
    public static final DeferredHolder<EntityType<?>, EntityType<HarrierBomb>> HARRIER_BOMB =
            ENTITIES.register("harrier_bomb", () -> EntityType.Builder.<HarrierBomb>of(HarrierBomb::new, MobCategory.MISC)
                    .sized(0.5F, 0.8F).fireImmune().clientTrackingRange(10).updateInterval(2)
                    .build(ExileFrontier.MOD_ID + ":harrier_bomb"));

    /** A merlin: the brass ornithopters it launches in phase two ({@link MerlinEntity}), and the Eyrie's muster. */
    public static final DeferredHolder<EntityType<?>, EntityType<MerlinEntity>> MERLIN =
            ENTITIES.register("merlin", () -> EntityType.Builder.<MerlinEntity>of(MerlinEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 0.4F).fireImmune().clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":merlin"));

    /** The Eyrie's own blocks: eyrie stone's rules, none of them breaks or burns. */
    public static final DeferredBlock<FalconersPostBlock> FALCONERS_POST = BLOCKS.registerBlock("falconers_post",
            FalconersPostBlock::new, hangar().noOcclusion());
    public static final DeferredBlock<SignalLampBlock> SIGNAL_LAMP = BLOCKS.registerBlock("signal_lamp",
            SignalLampBlock::new, hangar().lightLevel(SignalLampBlock::light));
    /** The rope safety nets under the third gallery: nothing collides with them; the Eyrie catches who falls to them. */
    public static final DeferredBlock<Block> SAFETY_NET = BLOCKS.registerSimpleBlock("safety_net",
            hangar().noCollission().noOcclusion().sound(SoundType.WOOL));
    public static final DeferredItem<BlockItem> FALCONERS_POST_ITEM = ITEMS.registerSimpleBlockItem(FALCONERS_POST);
    public static final DeferredItem<BlockItem> SIGNAL_LAMP_ITEM = ITEMS.registerSimpleBlockItem(SIGNAL_LAMP);
    public static final DeferredItem<Item> MERLIN_SPAWN_EGG = ITEMS.registerItem("merlin_spawn_egg",
            p -> new DeferredSpawnEggItem(MERLIN, 0xb08a3c, 0x8f9aa0, p), new Item.Properties());

    private static BlockBehaviour.Properties hangar() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F)
                .sound(SoundType.NETHERITE_BLOCK).noLootTable();
    }

    /** Brass and Resonance crystal pressed round a line: swung, it calls the Harrier down. Used up. */
    public static final DeferredItem<FalconersLureItem> FALCONERS_LURE = ITEMS.registerItem("falconers_lure",
            FalconersLureItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    /** Its core, one per player on the first kill (the Stellar Cannon's frame, Ian's card 2026-12-05 on #563). */
    public static final DeferredItem<Item> HARRIER_CORE = ITEMS.registerItem("harrier_core", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /**
     * Chiavellite (#3002, Ian 2026-12-11), the order's key metal: the Harrier's control linkage was cut from it, and its
     * kill gives it. Exile Tinkers makes it a material ({@code exile_tinkers:chiavellite}, the Passkey trait).
     */
    public static final DeferredItem<Item> CHIAVELLITE_INGOT = ITEMS.registerSimpleItem("chiavellite_ingot",
            new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Opens one hangar lock and is spent; two chiavellite ingots cast hot in a Create press (recipe {@code hangar_key}). */
    public static final DeferredItem<Item> HANGAR_KEY = ITEMS.registerSimpleItem("hangar_key",
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    /** Its coupling, dropped on every kill: one of the three the Muster Yard's dais takes to call the Concord (#2074). */
    public static final DeferredItem<Item> JESS_SHACKLE = ITEMS.registerItem("jess_shackle", LoreItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<Item> IRON_HARRIER_SPAWN_EGG = ITEMS.registerItem("iron_harrier_spawn_egg",
            p -> new DeferredSpawnEggItem(IRON_HARRIER, 0x3a3d44, 0xc9a24a, p), new Item.Properties());

    private HarrierRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(IRON_HARRIER.get(), IronHarrierEntity.createAttributes().build());
            e.put(MERLIN.get(), MerlinEntity.attributes().build());
        });
        modBus.addListener(HarrierRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(FALCONERS_LURE.get());
        event.accept(HARRIER_CORE.get());
        event.accept(JESS_SHACKLE.get());
        event.accept(CHIAVELLITE_INGOT.get());
        event.accept(HANGAR_KEY.get());
        event.accept(IRON_HARRIER_SPAWN_EGG.get());
        event.accept(MERLIN_SPAWN_EGG.get());
        event.accept(FALCONERS_POST_ITEM.get());
        event.accept(SIGNAL_LAMP_ITEM.get());
        event.accept(BossOmenBlock.stack(IRON_HARRIER.get())); // its omen plays its drop from the roost (#3001 audit)
    }
}
