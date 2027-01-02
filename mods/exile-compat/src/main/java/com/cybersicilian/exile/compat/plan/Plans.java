package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Optional journal tools installed when Core and MineTorio are both present. */
public final class Plans {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCompat.MOD_ID);
    public static final DeferredItem<PlanItem> PLAN = ITEMS.registerItem("multiblock_plan", PlanItem::new, new Item.Properties().stacksTo(1));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCompat.MOD_ID);
    public static final net.neoforged.neoforge.registries.DeferredBlock<BlueprintWorkbench> BENCH =
            BLOCKS.registerBlock("blueprint_workbench", BlueprintWorkbench::new,
                    net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.CARTOGRAPHY_TABLE));
    private static final DeferredItem<net.minecraft.world.item.BlockItem> TABLE = ITEMS.registerSimpleBlockItem(BENCH);

    private Plans() {}

    public static boolean active() {
        ModList mods = ModList.get();
        return mods.isLoaded("exile_core") && mods.isLoaded("minetorio");
    }

    public static void install(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT)
            com.cybersicilian.exile.compat.plan.client.PlanPreview.install();
        DroneOrders.install(modBus);
        modBus.addListener(PlanNetwork::register);
        com.cybersicilian.exile_core.progress.Acts.listen(BlueprintSharing::sync);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(BlueprintSharing::login);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(TABLE.get());
        });
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(PlanGameTest.class);
            e.register(FrameOrdersGameTest.class);
        });
    }
}
