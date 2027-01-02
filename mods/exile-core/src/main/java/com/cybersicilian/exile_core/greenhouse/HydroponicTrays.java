package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import net.minecraft.world.item.ItemStack;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The hydroponic tray's registration and growth rule (#2348). The block and its item register themselves on the mod
 * bus ({@link RegisterEvent}), so {@code ExileCore} needs no line for them. On the game bus: a crop standing on a tray
 * with no nutrient does not grow; a stage grown on a fed tray spends one dose.
 */
public final class HydroponicTrays {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hydroponic_tray");
    public static final DeferredHolder<Block, HydroponicTrayBlock> TRAY = DeferredHolder.create(Registries.BLOCK, ID);
    public static final DeferredHolder<Item, BlockItem> TRAY_ITEM = DeferredHolder.create(Registries.ITEM, ID);
    /** {@code exile_core:hydroponic_nutrients}: what the loop doses trays with (the reclaimer's fertiliser). */
    public static final TagKey<Item> NUTRIENTS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hydroponic_nutrients"));

    /**
     * {@code exile_core:hydroponic_plants}: plants that are not crops or stems but stand in a tray all the same
     * (a berry bush, nether wart, #2632). Their growth asks the tray as a crop's does.
     */
    public static final TagKey<Block> PLANTS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hydroponic_plants"));

    private HydroponicTrays() {}

    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void register(RegisterEvent e) {
            e.register(Registries.BLOCK, helper -> helper.register(ID, new HydroponicTrayBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_WHITE).strength(1.5f).sound(SoundType.METAL).noOcclusion())));
            e.register(Registries.ITEM, helper -> helper.register(ID, new BlockItem(TRAY.get(), new Item.Properties())));
        }
    }

    @EventBusSubscriber(modid = ExileCore.MODID)
    public static final class GameEvents {
        private GameEvents() {}

        @SubscribeEvent
        public static void onPre(CropGrowEvent.Pre e) {
            if (!(e.getLevel() instanceof ServerLevel level) || e.getResult() == CropGrowEvent.Pre.Result.DO_NOT_GROW) return;
            BlockState soil = level.getBlockState(e.getPos().below());
            if (soil.getBlock() instanceof HydroponicTrayBlock && soil.getValue(HydroponicTrayBlock.NUTRIENT) == 0)
                e.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
        }

        @SubscribeEvent
        public static void onPost(CropGrowEvent.Post e) {
            if (!(e.getLevel() instanceof ServerLevel level)) return;
            BlockPos below = e.getPos().below();
            BlockState soil = level.getBlockState(below);
            if (!(soil.getBlock() instanceof HydroponicTrayBlock)) return;
            int n = soil.getValue(HydroponicTrayBlock.NUTRIENT);
            if (n <= 0 || !level.setBlock(below, soil.setValue(HydroponicTrayBlock.NUTRIENT, n - 1), Block.UPDATE_CLIENTS)) return;
            var house = GreenhouseIndex.get(level).at(below);
            if (house != null && level.isLoaded(house.master())
                    && level.getBlockEntity(house.master()) instanceof FormedMasterBlockEntity master
                    && Greenhouses.GROUP.equals(master.spec().group())) {
                MachineActivity.emit(master, "tray_spend", 10, below, e.getPos(), ItemStack.EMPTY, 1, -1, n - 1);
                master.changed();
            }
        }
    }
}
