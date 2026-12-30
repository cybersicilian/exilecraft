package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.compat.irons.IronsArms;
import com.cybersicilian.exile_tinkers.compat.ntgl.NtglGuns;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.tconstruct.library.tools.part.PartCastItem;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import slimeknights.tconstruct.tools.stats.StatlessMaterialStats;

/**
 * Gunsmithing on Tinkers (docs/guns-and-brewing.md): every gun is put together on the assembly bench from three
 * Tinkers parts and its fittings ({@link GunPlans}), carries what it was made of ({@link GunBuild}), and is modified
 * at the gunsmith's vise ({@code vise/}). Each part may be made to a form ({@link GunForms}, docs/gun-forms.md): the
 * lock's form is the gun's house, and the forms' effects change every shot. The parts:
 * <ul>
 *   <li>{@link #BARREL}: head stats, any metal; forged and bored at the anvil (forging row {@code gun_barrel}), or cast
 *   as a blank in the smeltery ({@link #BARREL_SAND_CAST}, {@link #BARREL_CAST}) and finished on the anvil.</li>
 *   <li>{@link #LOCK}: binding; forged small at the anvil (row {@code gun_lock}).</li>
 *   <li>{@link #STOCK}: handle stats, wood or bone; carved on the carving block (row {@code gun_stock}).</li>
 * </ul>
 * Each gun mod is an adapter in {@code compat/}, registered here only when it is loaded. One call, {@link #register}.
 */
public final class Gunsmith {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileTinkers.MODID);
    private static final List<GunAdapter> ADAPTERS = new CopyOnWriteArrayList<>();

    public static final DeferredItem<ToolPartItem> BARREL = ITEMS.register("gun_barrel",
            () -> new ToolPartItem(new Item.Properties(), HeadMaterialStats.ID));
    /**
     * The barrel's smeltery casts (#493): a sand cast pressed from a barrel on a sand or red sand blank (single use, Act 1)
     * and a gold cast poured round one (reusable, Act 2). A barrel poured in a forging metal comes off as a blank for
     * the anvil, where it is drawn out and bored ({@code forge/CastBlank}, row {@code gun_barrel}).
     */
    public static final DeferredItem<PartCastItem> BARREL_SAND_CAST = ITEMS.register("gun_barrel_sand_cast",
            () -> new PartCastItem(new Item.Properties(), BARREL));
    public static final DeferredItem<PartCastItem> BARREL_CAST = ITEMS.register("gun_barrel_cast",
            () -> new PartCastItem(new Item.Properties(), BARREL));
    public static final DeferredItem<ToolPartItem> LOCK = ITEMS.register("gun_lock",
            () -> new ToolPartItem(new Item.Properties(), StatlessMaterialStats.BINDING.getIdentifier()));
    public static final DeferredItem<ToolPartItem> STOCK = ITEMS.register("gun_stock",
            () -> new ToolPartItem(new Item.Properties(), HandleMaterialStats.ID));

    /** On a gun part: the form it was forged or carved to ({@link GunForms}). */
    public static final Supplier<DataComponentType<ResourceLocation>> GUN_FORM = COMPONENTS.registerComponentType(
            "gun_form", b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));

    public static final Supplier<DataComponentType<GunBuild>> GUN_BUILD = COMPONENTS.registerComponentType(
            "gun_build", b -> b.persistent(GunBuild.CODEC).networkSynchronized(GunBuild.STREAM));

    private Gunsmith() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        ToolPlans.register(GunPlans.INSTANCE);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(GunPlans.INSTANCE);
            e.addListener(GunForms.INSTANCE);
        });
        ShotMemory.register();
        com.cybersicilian.exile_core.skills.GunsmithingPerks.lockCheck(GunWear::rough, GunWear::fired);
        GunsmithPerks.init();
        GunPerks.register(modBus);
        com.cybersicilian.exile_tinkers.modifier.GunHats.register();
        Salvage.register(modBus);
        if (ModList.get().isLoaded("irons_artifice")) {
            IronsArms.register();
        }
        if (ModList.get().isLoaded("ntgl")) {
            NtglGuns.register();
        }
    }

    /** Adds a gun mod's adapter. */
    public static void register(GunAdapter adapter) {
        ADAPTERS.add(adapter);
    }

    public static Optional<GunAdapter> adapter(ItemStack gun) {
        return ADAPTERS.stream().filter(a -> a.handles(gun)).findFirst();
    }

    /** The gun a round was fired from, asked of every adapter; empty when no gun mod's round it is (#609). */
    public static ItemStack firedFrom(net.minecraft.world.entity.Entity round) {
        for (GunAdapter a : ADAPTERS) {
            ItemStack gun = a.firedFrom(round);
            if (!gun.isEmpty()) {
                return gun;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Puts a build on a gun, names it from its parts ({@link GunNames}) and lets its mod write the numbers it reads
     * from the stack.
     */
    public static void rebuild(ItemStack gun, GunBuild build, HolderLookup.Provider registries) {
        gun.set(GUN_BUILD.get(), build);
        GunWear.fit(gun, build);
        gun.set(DataComponents.ITEM_NAME, GunNames.name(gun.getItem(), build));
        adapter(gun).ifPresent(a -> a.built(gun, build, registries));
    }
}
