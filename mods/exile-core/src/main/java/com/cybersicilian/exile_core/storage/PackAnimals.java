package com.cybersicilian.exile_core.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.Container;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.resources.ResourceLocation;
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
 *
 * <p>Other storage that moves joins through {@link #addSource}: a Create contraption's chests and vaults (#73,
 * {@code compat.ContraptionStores}) count wherever the contraption stands, riding or parked.
 */
public final class PackAnimals {
    /** Carts and barrows whose own inventory counts as nearby storage: AstikorCarts' supply and hand carts, the wheelbarrow. */
    public static final TagKey<EntityType<?>> MOBILE_STORAGE =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("exile_core", "mobile_storage"));
    public record MobileStorage(Entity entity, IItemHandler handler) {}

    /** A carrier unloading into nearby stores must not count itself as one of its own destinations. */
    public interface Unloading {
        boolean unloading();
    }

    /** Another kind of moving storage: adds what stands in {@code box} to {@code out}. Called on the server only. */
    @FunctionalInterface
    public interface Source {
        void collect(Level level, AABB box, List<MobileStorage> out);
    }

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

    /** Registers a moving-storage source (compat modules, at mod construction). */
    public static void addSource(Source source) { SOURCES.add(source); }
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
        List<IItemHandler> out = new ArrayList<>();
        for (MobileStorage storage : mobileStorage(level, min, max)) {
            if (storage.entity() instanceof Unloading source && source.unloading()) continue;
            out.add(storage.handler());
        }
        return out;
    }

    /** Pack animals, {@link #MOBILE_STORAGE} carts and the {@link #addSource} kinds, with their position for the nearby-search highlight. */
    public static List<MobileStorage> mobileStorage(Level level, BlockPos min, BlockPos max) {
        List<MobileStorage> out = new ArrayList<>();
        for (AbstractChestedHorse animal : near(level, min, max)) out.add(new MobileStorage(animal, packs(animal)));
        if (!level.isClientSide()) {
            AABB box = AABB.encapsulatingFullBlocks(min, max);
            for (Entity entity : level.getEntities((Entity) null, box,
                    e -> e.isAlive() && e.getType().is(MOBILE_STORAGE))) {
                if (entity instanceof Container inventory) out.add(new MobileStorage(entity, new InvWrapper(inventory)));
            }
            for (Source source : SOURCES) source.collect(level, box, out);
        }
        return out;
    }

    /** Blocks out a led beast or boat is looked for: a lead snaps past ten. */
    public static final double LEAD_REACH = 10;

    /**
     * The storage that travels with {@code p} (#1940): what they ride and what that rides (a chested mount, a chest
     * boat or minecart, a contraption's seat), what they lead on a lead, and the carts they or any of those draw.
     */
    public static List<MobileStorage> hauled(Player p) {
        List<Entity> with = new ArrayList<>();
        for (Entity v = p.getVehicle(); v != null; v = v.getVehicle()) with.add(v);
        with.addAll(p.level().getEntities(p, p.getBoundingBox().inflate(LEAD_REACH),
                e -> e instanceof Leashable led && led.getLeashHolder() == p && !with.contains(e)));
        List<Entity> drawers = new ArrayList<>(with);
        drawers.add(p);
        for (Entity drawer : drawers) Vehicles.drawing(drawer).filter(c -> !with.contains(c)).ifPresent(with::add);
        List<MobileStorage> out = new ArrayList<>();
        for (Entity e : with) storage(e).ifPresent(out::add);
        return out;
    }

    /**
     * One entity's moving storage: a pack animal's packs, any container entity (chest boats, chest minecarts, carts),
     * or what an {@link #addSource} kind reads for it (a contraption's stores); empty for the rest.
     */
    public static Optional<MobileStorage> storage(Entity e) {
        if (e instanceof AbstractChestedHorse animal) {
            return carries(animal) ? Optional.of(new MobileStorage(animal, packs(animal))) : Optional.empty();
        }
        if (e instanceof Container inventory) return Optional.of(new MobileStorage(e, new InvWrapper(inventory)));
        if (e.level().isClientSide()) return Optional.empty();
        List<MobileStorage> found = new ArrayList<>();
        for (Source source : SOURCES) source.collect(e.level(), e.getBoundingBox(), found);
        return found.stream().filter(m -> m.entity() == e).findFirst();
    }
}
