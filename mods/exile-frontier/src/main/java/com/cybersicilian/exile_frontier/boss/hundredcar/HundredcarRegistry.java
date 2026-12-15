package com.cybersicilian.exile_frontier.boss.hundredcar;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlock;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Hundredcar's own registers (docs/bosses/30-hundredcar.md, #3078): the head (the boss, which owns the whole
 * train), the two boxes a near car and its coupling get, the Sounding Charge that calls it, and what it leaves:
 * Drawsteel (Exile Tinkers makes it a material, {@code exile_tinkers:drawsteel}, the Disjoint trait), its crown and a
 * car's ruby lens. {@code ExileFrontier} calls {@link #register}; {@code client/HundredcarClient} draws it.
 */
public final class HundredcarRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    /** The head: its box is the cutter crown's; the petals, the maw and the eye are its part hitboxes. */
    public static final DeferredHolder<EntityType<?>, EntityType<HundredcarEntity>> HUNDREDCAR =
            ENTITIES.register("hundredcar", () -> EntityType.Builder.<HundredcarEntity>of(
                    HundredcarEntity::new, MobCategory.MONSTER)
                    .sized(3.0F, 3.0F).fireImmune().clientTrackingRange(20).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":hundredcar"));

    /** A car's box (plating, a quarter of a blow) and a coupling's (its pins, while it stands open). Never saved, never summoned. */
    public static final DeferredHolder<EntityType<?>, EntityType<HundredcarCarEntity>> CAR =
            ENTITIES.register("hundredcar_car", () -> EntityType.Builder.<HundredcarCarEntity>of(
                    HundredcarCarEntity::new, MobCategory.MISC)
                    .sized(1.9F, 2.0F).fireImmune().noSave().noSummon().clientTrackingRange(8).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":hundredcar_car"));
    public static final DeferredHolder<EntityType<?>, EntityType<HundredcarCarEntity>> COUPLING =
            ENTITIES.register("hundredcar_coupling", () -> EntityType.Builder.<HundredcarCarEntity>of(
                    HundredcarCarEntity::new, MobCategory.MISC)
                    .sized(1.1F, 2.2F).fireImmune().noSave().noSummon().clientTrackingRange(8).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":hundredcar_coupling"));

    /** The Sounding Charge: set on the ground and struck. It breaks in a blow and drops itself. */
    public static final DeferredBlock<SoundingChargeBlock> SOUNDING_CHARGE = BLOCKS.registerBlock("sounding_charge",
            SoundingChargeBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.6F, 6.0F)
                    .sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> SOUNDING_CHARGE_ITEM = ITEMS.registerSimpleBlockItem(SOUNDING_CHARGE);

    /** Drawsteel: the drawbar steel the cars are coupled with, drawn and work-hardened. Its kill gives it. */
    public static final DeferredItem<Item> DRAWSTEEL_INGOT = ITEMS.registerSimpleItem("drawsteel_ingot",
            new Item.Properties().fireResistant());
    /** Its crown, six petals: the trophy. It hangs on a wall, its petals as they were at the kill (#3459). */
    public static final DeferredBlock<HundredcarCrownBlock> HUNDREDCAR_CROWN_BLOCK = BLOCKS.registerBlock("hundredcar_crown",
            HundredcarCrownBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F, 1200.0F)
                    .sound(SoundType.NETHERITE_BLOCK).noOcclusion().noCollission().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> HUNDREDCAR_CROWN = ITEMS.registerItem("hundredcar_crown",
            p -> new BlockItem(HUNDREDCAR_CROWN_BLOCK.get(), p),
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    /** A car's ruby lens, whole: a laser's gain rod that needed no lapidary wheel. Once, on the first kill. */
    public static final DeferredItem<Item> RUBY_LENS = ITEMS.registerSimpleItem("hundredcar_ruby_lens",
            new Item.Properties().rarity(Rarity.RARE).fireResistant());

    public static final DeferredItem<Item> HUNDREDCAR_SPAWN_EGG = ITEMS.registerItem("hundredcar_spawn_egg",
            p -> new DeferredSpawnEggItem(HUNDREDCAR, 0x2b2b2e, 0xe0701c, p), new Item.Properties());

    private HundredcarRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) ->
                e.put(HUNDREDCAR.get(), HundredcarEntity.createAttributes().build()));
        modBus.addListener(HundredcarRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(HUNDREDCAR_SPAWN_EGG.get());
        event.accept(SOUNDING_CHARGE_ITEM.get());
        event.accept(DRAWSTEEL_INGOT.get());
        event.accept(HUNDREDCAR_CROWN.get());
        event.accept(RUBY_LENS.get());
        event.accept(BossOmenBlock.stack(HUNDREDCAR.get()));
    }
}
