package com.cybersicilian.exile_frontier.boss.foreman;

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
 * The Crane Foreman's own registers (docs/bosses/14-crane-foreman.md, #3000): the crane, its girder, the work order that
 * calls it, the tally board it is hung on, the core it drops and its spawn egg. {@code ExileFrontier} calls {@link #register}; {@code
 * client/ForemanClient} draws them.
 */
public final class ForemanRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    /** The crane: its box is its chassis; its booms, hoses, heads and furnace are its part hitboxes ({@link ForemanRig#PARTS}). */
    public static final DeferredHolder<EntityType<?>, EntityType<CraneForemanEntity>> CRANE_FOREMAN =
            ENTITIES.register("crane_foreman", () -> EntityType.Builder.<CraneForemanEntity>of(
                    CraneForemanEntity::new, MobCategory.MONSTER)
                    .sized(7.0F, 6.5F).fireImmune().clientTrackingRange(20).build(ExileFrontier.MOD_ID + ":crane_foreman"));
    public static final DeferredHolder<EntityType<?>, EntityType<GirderShot>> GIRDER =
            ENTITIES.register("girder", () -> EntityType.Builder.<GirderShot>of(GirderShot::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).fireImmune().clientTrackingRange(10).updateInterval(2)
                    .build(ExileFrontier.MOD_ID + ":girder"));

    /** A rigger: a knee-high brass automaton that splices the Foreman's knots ({@link RiggerEntity}). */
    public static final DeferredHolder<EntityType<?>, EntityType<RiggerEntity>> RIGGER =
            ENTITIES.register("rigger", () -> EntityType.Builder.<RiggerEntity>of(RiggerEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.25F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":rigger"));

    /** The Raising Yard's tally board: yard stone's rules, it never breaks or burns. The work order is hung on it. */
    public static final DeferredBlock<TallyBoardBlock> TALLY_BOARD = BLOCKS.registerBlock("tally_board",
            TallyBoardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F).sound(SoundType.WOOD).noLootTable());
    public static final DeferredItem<BlockItem> TALLY_BOARD_ITEM = ITEMS.registerSimpleBlockItem(TALLY_BOARD);

    /** A titanium-alloy sheet stamped in a Create press: hung up, it calls the Foreman out. Used up. */
    public static final DeferredItem<WorkOrderItem> WORK_ORDER = ITEMS.registerItem("work_order",
            WorkOrderItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    /** Its core, one per player on the first kill (the Stellar Cannon's frame, Ian's card 2026-12-05 on #563). */
    public static final DeferredItem<Item> FOREMAN_CORE = ITEMS.registerItem("foreman_core", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** Its coupling, dropped on every kill: one of the three the Muster Yard's dais takes to call the Concord (#2074). */
    public static final DeferredItem<Item> SLEW_RING = ITEMS.registerItem("slew_ring", LoreItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<Item> CRANE_FOREMAN_SPAWN_EGG = ITEMS.registerItem("crane_foreman_spawn_egg",
            p -> new DeferredSpawnEggItem(CRANE_FOREMAN, 0x1f2a3a, 0xf2b01e, p), new Item.Properties());

    private ForemanRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) ->
                e.put(CRANE_FOREMAN.get(), CraneForemanEntity.createAttributes().build()));
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(RIGGER.get(), RiggerEntity.attributes().build()));
        modBus.addListener(ForemanRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(WORK_ORDER.get());
        event.accept(FOREMAN_CORE.get());
        event.accept(SLEW_RING.get());
        event.accept(CRANE_FOREMAN_SPAWN_EGG.get());
        event.accept(TALLY_BOARD_ITEM.get());
        event.accept(BossOmenBlock.stack(CRANE_FOREMAN.get()));
    }
}
