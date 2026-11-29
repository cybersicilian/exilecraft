package com.cybersicilian.exile_legends.vermin;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Vermin and the food chain (Living world idea 10): rats, the rat trap, cats that hunt them, wolves after herds. */
public final class VerminInit {
    private VerminInit() {}

    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileLegends.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<RatEntity>> RAT = ENTITIES.register("rat",
            () -> EntityType.Builder.<RatEntity>of(RatEntity::new, MobCategory.MONSTER)
                    .sized(0.5F, 0.35F).clientTrackingRange(8).build(ExileLegends.MOD_ID + ":rat"));

    public static final DeferredBlock<RatTrapBlock> RAT_TRAP = BLOCKS.registerBlock("rat_trap", RatTrapBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5F).sound(SoundType.WOOD).noCollission().noOcclusion());
    public static final DeferredItem<BlockItem> RAT_TRAP_ITEM = ITEMS.registerSimpleBlockItem(RAT_TRAP);
    public static final DeferredItem<Item> RAT_SPAWN_EGG = ITEMS.register("rat_spawn_egg",
            () -> new DeferredSpawnEggItem(RAT, 0x6B5A4A, 0xC9A08A, new Item.Properties()));

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(RAT.get(), RatEntity.createAttributes().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(RAT_TRAP_ITEM.get());
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(RAT_SPAWN_EGG.get());
        });
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((PlayerTickEvent.Post e) -> VerminSpawner.playerTick(e));
        game.addListener((LivingDeathEvent e) -> VerminSpawner.livingDeath(e));
        // Cats hunt rats: one extra target goal on every cat as it enters a level.
        game.addListener((EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof Cat cat) {
                cat.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(cat, RatEntity.class, false));
            }
        });
    }
}
