package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile.rules.ChargeCell;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Charge cells, the third ammunition (#1173; rules in exile-rules {@link ChargeCell}). The cell holds FE as the item
 * component {@code exile_core:cell_charge} and exposes it as an item energy store that only takes charge in, so any FE
 * item charger fills it (Crafts &amp; Additions' tesla coil from Act 3) and nothing drains it as a battery. A gun that
 * {@link #firesCells fires cells} loads from the charge of the cells carried, bullet slots first, then the bag, and
 * never from bullets; which guns do is registered by the gun's mod ({@link #feedsFromCells}: Exile Tinkers' Coil
 * barrel). Iron's Arms reloads through {@code compat/guns/IronsArmsAmmo}.
 */
public final class ChargeCells {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** FE in a cell, 0 to {@link ChargeCell#CAPACITY}. Always present on a cell (default 0). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CHARGE =
            COMPONENTS.registerComponentType("cell_charge",
                    b -> b.persistent(Codec.intRange(0, ChargeCell.CAPACITY)).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredItem<ChargeCellItem> CELL = ITEMS.registerItem("charge_cell",
            p -> new ChargeCellItem(p.stacksTo(1).component(CHARGE.get(), 0)));

    private static Predicate<ItemStack> cellFed = s -> false;

    private ChargeCells() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, ctx) -> new ComponentEnergyStorage(stack, CHARGE.get(), ChargeCell.CAPACITY, ChargeCell.MAX_RECEIVE, 0),
                CELL.get()));
    }

    /** A gun's mod says which of its guns load from cells (each caller adds its own). */
    public static void feedsFromCells(Predicate<ItemStack> gun) {
        cellFed = cellFed.or(gun);
    }

    /** Whether this gun loads from cells, not bullets. */
    public static boolean firesCells(ItemStack gun) {
        return !gun.isEmpty() && cellFed.test(gun);
    }

    public static boolean isCell(ItemStack s) {
        return s.is(CELL.get());
    }

    public static int charge(ItemStack cell) {
        return isCell(cell) ? cell.getOrDefault(CHARGE.get(), 0) : 0;
    }

    public static void setCharge(ItemStack cell, int energy) {
        if (isCell(cell)) cell.set(CHARGE.get(), Math.max(0, Math.min(ChargeCell.CAPACITY, energy)));
    }

    /** The cells a player carries, in the order a gun draws on them: the bullet slots, then the bag. */
    static List<ItemStack> carried(Player player) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : AmmoSlots.stacks(player, Ammo.Kind.BULLETS)) if (isCell(s)) out.add(s);
        for (ItemStack s : player.getInventory().items) if (isCell(s)) out.add(s);
        return out;
    }

    /** Shots the cells a player carries hold. */
    public static int rounds(Player player) {
        int n = 0;
        for (ItemStack s : carried(player)) n += ChargeCell.rounds(charge(s));
        return n;
    }

    /** Spends up to {@code wanted} shots of charge from the carried cells, in order; returns how many it spent. */
    public static int spend(Player player, int wanted) {
        int spent = 0;
        for (ItemStack s : carried(player)) {
            if (spent >= wanted) break;
            int energy = charge(s);
            int k = ChargeCell.shots(energy, wanted - spent);
            setCharge(s, ChargeCell.afterShots(energy, k));
            spent += k;
        }
        return spent;
    }
}
