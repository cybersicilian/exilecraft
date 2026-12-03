package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.role.Task;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * Keeps the town's things where they belong, in this order: what lies loose about the town (a fight's drops, a
 * blast's rubble) goes home into the stores; what a station's out crate holds goes there too; and an in crate with a
 * lid sample gets topped up to a stack of it from the stores (docs/station-work.md, #691). A coin as the sample keeps
 * a worker's wages stocked. What doesn't fit is set down and marked, so no hauler picks it up again.
 */
public final class Hauler extends Work {
    public static final int RANGE = 24;
    /** The drop-off's stores: this far round home (or the town's centre). */
    public static final int STORES = 24;
    /** The stores right at the drop-off, filled before any further out (#784). */
    public static final int NEAR_STORES = 4;
    public static final String UNSTORED = "exile_command.unstored";
    /** Items and crates another hauler is already on its way to. */
    private static final Set<UUID> CLAIMED = new HashSet<>();
    private static final Set<BlockPos> CLAIMED_CRATES = new HashSet<>();

    /** What this trip is for: a loose item, an out crate to empty, or an in crate to stock. */
    private enum Trip { LOOSE, EMPTY, STOCK }

    private Trip trip = Trip.LOOSE;
    @Nullable private ItemEntity target;
    @Nullable private BlockPos crate;
    private ItemStack want = ItemStack.EMPTY;
    private ItemStack carried = ItemStack.EMPTY;

    public Hauler(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        if (!carried.isEmpty()) return true;
        ServerLevel level = (ServerLevel) mob.level();
        // Under an alert crates come first; in battle nothing loose is fetched from about the town (#1922).
        boolean crates = CoreWork.loaded();
        if (duty == Alarm.Duty.CRATES_FIRST || duty == Alarm.Duty.CRATES_ONLY) {
            if (crates && findCrate(level)) return true;
            if (duty == Alarm.Duty.CRATES_ONLY) return false;
        }
        Optional<ItemEntity> nearest = level.getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(RANGE),
                        e -> e.isAlive() && !e.hasPickUpDelay() && e.onGround() && !CLAIMED.contains(e.getUUID())
                                && !e.getPersistentData().getBoolean(UNSTORED) && inTown(level, e.blockPosition()))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr));
        if (nearest.isPresent()) {
            trip = Trip.LOOSE;
            target = nearest.get();
            CLAIMED.add(target.getUUID());
            return true;
        }
        return duty == Alarm.Duty.USUAL && crates && findCrate(level);
    }

    /** An out crate holding something, else an in crate short of its sample that the stores can top up. */
    private boolean findCrate(ServerLevel level) {
        BlockPos drop = dropOff();
        CoreWork.Crate stock = null;
        for (CoreWork.Crate c : CoreWork.crates(level, mob.blockPosition(), RANGE)) {
            if (CLAIMED_CRATES.contains(c.pos()) || !inTown(level, c.pos())) continue;
            if (c.out() && c.holds()) return claim(Trip.EMPTY, c.pos(), ItemStack.EMPTY);
            if (stock == null && c.missing() > 0 && CoreStores.count(level, drop, STORES, c.sample().getItem()) > 0) stock = c;
        }
        return stock != null && claim(Trip.STOCK, stock.pos(), stock.sample().copyWithCount(stock.missing()));
    }

    private boolean claim(Trip t, BlockPos at, ItemStack wanted) {
        trip = t;
        crate = at;
        want = wanted;
        CLAIMED_CRATES.add(at);
        return true;
    }

    private static boolean inTown(ServerLevel level, BlockPos p) {
        return !ModList.get().isLoaded("exile_commons") || CommonsRoles.inTown(level, p);
    }

    @Override
    public boolean tick() {
        return carried.isEmpty() ? fetch() : deliver();
    }

    /** Walks to what this trip picks up and picks it up; false when there is nothing to pick up after all. */
    private boolean fetch() {
        ServerLevel level = (ServerLevel) mob.level();
        switch (trip) {
            case LOOSE -> {
                if (target == null || !target.isAlive()) return false;
                if (!walk(target.blockPosition(), 1.6)) return true;
                carried = target.getItem().copy();
                CLAIMED.remove(target.getUUID());
                target.discard();
                target = null;
            }
            case EMPTY -> {
                if (crate == null) return false;
                if (!walk(crate, 2.0)) return true;
                carried = CoreWork.takeOut(level, crate);
            }
            case STOCK -> {
                BlockPos drop = dropOff();
                if (!walk(drop, 2.5)) return true;
                ItemStack sample = want.copy();
                carried = CoreStores.take(level, drop, STORES, s -> ItemStack.isSameItem(s, sample), want.getCount());
            }
        }
        if (carried.isEmpty()) return false;
        hold(carried.copyWithCount(1));
        return true;
    }

    /** Carries what it holds to where this trip ends: the stores, or the in crate it is stocking. */
    private boolean deliver() {
        ServerLevel level = (ServerLevel) mob.level();
        if (trip == Trip.STOCK && crate != null) {
            if (!walk(crate, 2.0)) return true;
            ItemStack rest = CoreWork.fill(level, crate, carried);
            if (!rest.isEmpty()) setDown(rest);
        } else {
            BlockPos drop = dropOff();
            if (!walk(drop, 2.5)) return true;
            // Fill the stores at the drop-off before more distant ones.
            ItemStack rest = CoreStores.put(level, drop, NEAR_STORES, carried);
            if (!rest.isEmpty()) rest = CoreStores.put(level, drop, STORES, rest);
            if (!rest.isEmpty()) setDown(rest);
        }
        carried = ItemStack.EMPTY;
        hold(ItemStack.EMPTY);
        release();
        return false;
    }

    private BlockPos dropOff() {
        if (ModList.get().isLoaded("exile_commons")) {
            Optional<BlockPos> home = CommonsRoles.home(mob);
            if (home.isPresent()) return home.get();
            Optional<BlockPos> center = CommonsRoles.townCenter((ServerLevel) mob.level(), mob.blockPosition());
            if (center.isPresent()) return center.get();
        }
        return mob.blockPosition();
    }

    private void setDown(ItemStack stack) {
        ItemEntity e = mob.spawnAtLocation(stack);
        if (e != null) e.getPersistentData().putBoolean(UNSTORED, true);
    }

    private void release() {
        if (target != null) CLAIMED.remove(target.getUUID());
        if (crate != null) CLAIMED_CRATES.remove(crate);
        target = null;
        crate = null;
        want = ItemStack.EMPTY;
    }

    @Override
    public void stop() {
        super.stop();
        release();
        if (!carried.isEmpty()) setDown(carried);
        carried = ItemStack.EMPTY;
    }

    @Override
    public Task task() {
        return Task.HAULING;
    }
}
