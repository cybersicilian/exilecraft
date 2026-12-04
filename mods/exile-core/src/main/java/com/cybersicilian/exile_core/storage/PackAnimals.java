package com.cybersicilian.exile_core.storage;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;

/**
 * Pack animals as storage you bring with you (Ian, 2026-11-29: mounts and pack animals should be more useful). A tamed
 * donkey, mule or llama wearing chests counts as a container wherever nearby storage is read: the nearby panel (take,
 * search, stack to nearby), the stump's craft-from-nearby, and anything else on {@code StockpileAccess}. Lead one to the
 * work site, or ride it, and its packs are in reach.
 *
 * <p>Packs are not items-only: a pack animal carries blocks as well as items, like your own inventory, so before carts
 * it is how you haul stone and logs. Only the chest slots are read; the saddle slot is never touched.
 */
public final class PackAnimals {
    private PackAnimals() {}

    /** Tamed, living, chested pack animals whose bodies touch the block box from {@code min} to {@code max}. */
    public static List<AbstractChestedHorse> near(Level level, BlockPos min, BlockPos max) {
        if (level.isClientSide()) return List.of();
        AABB box = AABB.encapsulatingFullBlocks(min, max);
        return level.getEntitiesOfClass(AbstractChestedHorse.class, box, PackAnimals::carries);
    }

    /** Whether this animal has packs to read. */
    public static boolean carries(AbstractChestedHorse animal) {
        return animal.isAlive() && animal.isTamed() && animal.hasChest()
                && animal.getInventory().getContainerSize() > AbstractChestedHorse.INV_BASE_COUNT;
    }

    /** The animal's chest slots, without the saddle slot. */
    public static IItemHandler packs(AbstractChestedHorse animal) {
        int size = animal.getInventory().getContainerSize();
        return new RangedWrapper(new InvWrapper(animal.getInventory()), AbstractChestedHorse.INV_BASE_COUNT, size);
    }

    /** The packs of every pack animal in the box. */
    public static List<IItemHandler> handlers(Level level, BlockPos min, BlockPos max) {
        List<AbstractChestedHorse> animals = near(level, min, max);
        List<IItemHandler> out = new ArrayList<>(animals.size());
        for (AbstractChestedHorse a : animals) out.add(packs(a));
        return out;
    }
}
