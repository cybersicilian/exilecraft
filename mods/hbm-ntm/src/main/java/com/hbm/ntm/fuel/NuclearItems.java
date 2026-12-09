package com.hbm.ntm.fuel;

import com.hbm.ntm.HbmNtm;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The fuel cycle's solids (#2523). Upstream these were {@code ModItems.powder_yellowcake}, {@code fluorite},
 * {@code billet_u235}-style billets and {@code ingot_u238}; here each is one plain item. Real materials the pack
 * already has (uranium, sulfuric acid, hydrogen) are never registered again (plan § 2, "Materials that come with them").
 */
public final class NuclearItems {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HbmNtm.MODID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, HbmNtm.MODID);

    /** Ammonium diuranate leached out of crushed uranium with sulfuric acid, then dried: U3O8 in trade. */
    public static final DeferredItem<Item> YELLOWCAKE = ITEMS.registerSimpleItem("yellowcake");
    /** Acid-grade fluorspar (CaF2) crushed from fluorite: the fluorine for hydrogen fluoride. */
    public static final DeferredItem<Item> FLUORSPAR = ITEMS.registerSimpleItem("fluorspar");
    public static final DeferredItem<Item> REACTOR_GRADE_URANIUM = ITEMS.registerSimpleItem("reactor_grade_uranium");
    public static final DeferredItem<Item> WEAPONS_GRADE_URANIUM = ITEMS.registerSimpleItem("weapons_grade_uranium",
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> DEPLETED_URANIUM = ITEMS.registerSimpleItem("depleted_uranium");

    /** The solid each grade deconverts to; natural is ChemLib's uranium, so it has none here. */
    public static final Map<UraniumGrade, DeferredItem<Item>> BY_GRADE = Map.of(
            UraniumGrade.DEPLETED, DEPLETED_URANIUM,
            UraniumGrade.REACTOR, REACTOR_GRADE_URANIUM,
            UraniumGrade.WEAPONS, WEAPONS_GRADE_URANIUM);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("nuclear", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.hbm.nuclear"))
            .icon(() -> new ItemStack(YELLOWCAKE.get()))
            .displayItems((params, out) -> {
                for (DeferredItem<Item> i : List.of(FLUORSPAR, YELLOWCAKE, REACTOR_GRADE_URANIUM, WEAPONS_GRADE_URANIUM, DEPLETED_URANIUM)) out.accept(i.get());
                NuclearFluids.ALL.forEach(f -> out.accept(f.bucket().get()));
            })
            .build());

    private NuclearItems() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
