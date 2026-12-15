package com.cybersicilian.exile_legends.thanok;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Mines of Thanok's people and fittings (docs/places/mines-of-thanok.md, #2267). Exile Wilderness makes the
 * place and stands these in it by id; the play is here:
 *
 * <ul>
 *   <li>the <b>magma hearth</b> ({@link MagmaHearthBlock}): blazing heat for a day by the overseers' fee, or freely
 *   once Thanok is free;</li>
 *   <li>the <b>shackle post</b> in each gang cell of the warrens: break it and the gang is unchained;</li>
 *   <li>the <b>shaft winch</b> in the Gilded Hall: cut it, with gangs enough unchained, and the rising is won
 *   ({@link ThanokRising});</li>
 *   <li>the <b>overseers</b>, their <b>factors</b> who keep the counter, and the collared <b>bondsmen</b>.</li>
 * </ul>
 *
 * {@link #init} is the one line ExileLegends calls.
 */
public final class ThanokInit {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileLegends.MOD_ID);

    public static final DeferredBlock<MagmaHearthBlock> HEARTH = BLOCKS.registerBlock("magma_hearth", MagmaHearthBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NETHER).strength(50F, 1200F).sound(SoundType.NETHER_BRICKS)
                    .noLootTable().pushReaction(PushReaction.BLOCK)
                    .lightLevel(s -> s.getValue(MagmaHearthBlock.LIT) ? 15 : 3));
    public static final DeferredBlock<ShacklePostBlock> SHACKLE = BLOCKS.registerBlock("shackle_post", ShacklePostBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3F, 6F).sound(SoundType.CHAIN)
                    .noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<Block> WINCH = BLOCKS.registerSimpleBlock("shaft_winch",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(4F, 6F).sound(SoundType.WOOD)
                    .noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> HEARTH_ITEM = ITEMS.registerSimpleBlockItem(HEARTH);
    public static final DeferredItem<BlockItem> SHACKLE_ITEM = ITEMS.registerSimpleBlockItem(SHACKLE);
    public static final DeferredItem<BlockItem> WINCH_ITEM = ITEMS.registerSimpleBlockItem(WINCH);

    public static final DeferredHolder<EntityType<?>, EntityType<OverseerEntity>> OVERSEER =
            ENTITIES.register("overseer", () -> EntityType.Builder.<OverseerEntity>of(OverseerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ExileLegends.MOD_ID + ":overseer"));
    /** The overseers' factor: an overseer who keeps their counter ({@link OverseerShop}, #3460). */
    public static final DeferredHolder<EntityType<?>, EntityType<OverseerEntity>> FACTOR =
            ENTITIES.register("factor", () -> EntityType.Builder.<OverseerEntity>of(OverseerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ExileLegends.MOD_ID + ":factor"));
    public static final DeferredHolder<EntityType<?>, EntityType<BondsmanEntity>> BONDSMAN =
            ENTITIES.register("bondsman", () -> EntityType.Builder.<BondsmanEntity>of(BondsmanEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.6F).clientTrackingRange(10).build(ExileLegends.MOD_ID + ":bondsman"));

    private ThanokInit() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(OVERSEER.get(), OverseerEntity.createAttributes().build());
            e.put(FACTOR.get(), OverseerEntity.createAttributes().build());
            e.put(BONDSMAN.get(), BondsmanEntity.createAttributes().build());
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(HEARTH_ITEM.get());
                e.accept(SHACKLE_ITEM.get());
                e.accept(WINCH_ITEM.get());
            }
        });
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(ThanokGameTest.class));
        NeoForge.EVENT_BUS.addListener(ThanokRising::onBreak);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(ThanokWares.INSTANCE));
    }
}
