package com.cybersicilian.exile_tinkers.jewel;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.vise.Vise;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import slimeknights.tconstruct.tools.stats.StatlessMaterialStats;

/**
 * Tinkers-inspired, diegetic jewelry (#684; docs/gemcutting-and-jewelry.md):
 * <ul>
 *   <li>Three Tinkers parts on existing stat types: {@link #BAND} (binding, forged small or cast copper in a clay
 *       mould), {@link #SETTING} (head, holds one cut gem at the vise via {@link SettingFitter}), and {@link #CHAIN}
 *       (binding, forged small).</li>
 *   <li>Three wearable accessory jewels assembled on the bench ({@link JewelPlans}): {@link #RING} (Act 1, 1 socket),
 *       {@link #PENDANT} (Act 2, 1 socket), and {@link #CIRCLET} (Act 4, 3 sockets).</li>
 *   <li>Band traits from material roles ({@link JewelTraits}): Silver wards against undead, Electrum carries
 *       Resonance for Iron's spell gems.</li>
 * </ul>
 */
public final class Jewelry {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileTinkers.MODID);

    public static final DeferredItem<ToolPartItem> BAND = ITEMS.register("jewel_band",
            () -> new ToolPartItem(new Item.Properties(), StatlessMaterialStats.BINDING.getIdentifier()));
    public static final DeferredItem<ToolPartItem> SETTING = ITEMS.register("jewel_setting",
            () -> new ToolPartItem(new Item.Properties(), HeadMaterialStats.ID));
    public static final DeferredItem<ToolPartItem> CHAIN = ITEMS.register("jewel_chain",
            () -> new ToolPartItem(new Item.Properties(), StatlessMaterialStats.BINDING.getIdentifier()));

    public static final DeferredItem<JewelItem> RING = ITEMS.register("ring",
            () -> new JewelItem(new Item.Properties().stacksTo(1), 1));
    public static final DeferredItem<JewelItem> PENDANT = ITEMS.register("pendant",
            () -> new JewelItem(new Item.Properties().stacksTo(1), 1));
    public static final DeferredItem<JewelItem> CIRCLET = ITEMS.register("circlet",
            () -> new JewelItem(new Item.Properties().stacksTo(1), 3));

    /** On a finished jewel: its parts' materials and grades, its fit, and overall grade. */
    public static final Supplier<DataComponentType<JewelBuild>> JEWEL_BUILD = COMPONENTS.registerComponentType(
            "jewel_build", b -> b.persistent(JewelBuild.CODEC).networkSynchronized(JewelBuild.STREAM));

    /** On a {@link #SETTING} part clamped in the vise: the single cut Apotheosis gem set inside it before assembly. */
    public static final Supplier<DataComponentType<ItemStack>> SET_GEM = COMPONENTS.registerComponentType(
            "set_gem", b -> b.persistent(ItemStack.SINGLE_ITEM_CODEC).networkSynchronized(ItemStack.STREAM_CODEC));

    private Jewelry() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        ToolPlans.register(JewelPlans.INSTANCE);
        Vise.register(SettingFitter.INSTANCE);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(JewelPlans.INSTANCE));
        JewelTraits.register();
    }
}
