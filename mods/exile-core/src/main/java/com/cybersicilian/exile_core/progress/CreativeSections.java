package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The item owners still provide their own variants through BuildCreativeModeTabContentsEvent. */
public final class CreativeSections {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ExileCore.MODID);

    // NeoForge links the last vanilla tab to the first registered mod tab. Constrain only
    // predecessors so the ordering remains acyclic when Exile Core registers first.
    public static final ResourceKey<CreativeModeTab> STORAGE = section("storage", "Storage",
            () -> icon("oak_crate"), CreativeModeTabs.FUNCTIONAL_BLOCKS);
    public static final ResourceKey<CreativeModeTab> WORKSHOPS = section("workshops", "Workshops",
            () -> icon("workbench"), STORAGE);
    public static final ResourceKey<CreativeModeTab> MACHINERY = section("machinery", "Machinery & Parts",
            () -> icon("factory_controller"), WORKSHOPS);
    public static final ResourceKey<CreativeModeTab> POWER = section("power", "Power & Wiring",
            () -> icon("resonance_coil"), MACHINERY);
    public static final ResourceKey<CreativeModeTab> FARMING = section("farming", "Farming & Fishing",
            () -> new ItemStack(Items.WHEAT), POWER);
    public static final ResourceKey<CreativeModeTab> TRAVEL = section("travel", "Travel & Exploration",
            () -> new ItemStack(Items.SPYGLASS), FARMING);
    public static final ResourceKey<CreativeModeTab> APPAREL = section("apparel", "Clothing & Accessories",
            () -> icon("clothes/beret"), TRAVEL);
    public static final ResourceKey<CreativeModeTab> MUSIC = section("music", "Music & Records",
            () -> new ItemStack(Items.MUSIC_DISC_CAT), APPAREL);

    private CreativeSections() {}

    private static ItemStack icon(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path)));
    }

    private static ResourceKey<CreativeModeTab> section(String id, String label, Supplier<ItemStack> icon,
            ResourceKey<CreativeModeTab> previous) {
        return TABS.register(id, () -> CreativeModeTab.builder()
                .title(Component.translatableWithFallback("itemGroup.exile_core." + id, label))
                .icon(icon).withTabsBefore(previous).build()).getKey();
    }

    public static void init(IEventBus bus) {
        TABS.register(bus);
    }
}
