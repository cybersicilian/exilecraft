package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The crime skills' own things (#1552): Arson's {@link Firebomb} and the ethanol line Fuse Trail pours
 * ({@link FuseTrail}), and Plundering's {@link PlunderSack}. Ethanol is the pack's, from Create Diesel
 * Generators (the still is cut, #762): {@link #ETHANOL} names its bucket.
 */
public final class CrimeItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileCore.MODID);

    /** A bucket of ethanol: what a firebomb is filled from and Fuse Trail pours. */
    public static final TagKey<Item> ETHANOL = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ethanol"));

    public static final DeferredItem<Firebomb.Bottle> FIREBOMB = ITEMS.registerItem("firebomb", Firebomb.Bottle::new,
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<PlunderSack> PLUNDER_SACK = ITEMS.registerItem("plunder_sack", PlunderSack::new,
            new Item.Properties().stacksTo(1));
    public static final DeferredHolder<EntityType<?>, EntityType<Firebomb>> THROWN_FIREBOMB = ENTITIES.register("firebomb",
            () -> EntityType.Builder.<Firebomb>of(Firebomb::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build("firebomb"));
    public static final DeferredBlock<FuseTrail> ETHANOL_TRAIL = BLOCKS.registerBlock("ethanol_trail", FuseTrail::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).noCollission().instabreak().noOcclusion()
                    .sound(SoundType.HONEY_BLOCK).pushReaction(PushReaction.DESTROY).replaceable());

    private CrimeItems() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(CrimeItems::tab);
        NeoForge.EVENT_BUS.register(new FuseTrail.Pouring());
        NeoForge.EVENT_BUS.register(new PlunderSack.Load());
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.crime.client.CrimeClient.init(modBus);
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) e.accept(FIREBOMB.get());
        if (e.getTabKey() == CreativeSections.STORAGE) e.accept(PLUNDER_SACK.get());
    }
}
