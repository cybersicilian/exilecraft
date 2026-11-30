package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.Task;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * Picks up what lies loose about the town (a fight's drops, a blast's rubble) and carries it home, into the stores
 * there. What doesn't fit is set down at the drop-off and marked, so no hauler picks it up again.
 */
public final class Hauler extends Work {
    public static final int RANGE = 24;
    /** The drop-off's stores: this far round home (or the town's centre). */
    public static final int STORES = 24;
    /** The stores right at the drop-off, filled before any further out (#784). */
    public static final int NEAR_STORES = 4;
    public static final String UNSTORED = "exile_command.unstored";
    /** Items another hauler is already walking to. */
    private static final Set<UUID> CLAIMED = new HashSet<>();

    private ItemEntity target;
    private ItemStack carried = ItemStack.EMPTY;

    public Hauler(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        if (!carried.isEmpty()) return true;
        ServerLevel level = (ServerLevel) mob.level();
        Optional<ItemEntity> nearest = level.getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(RANGE),
                        e -> e.isAlive() && !e.hasPickUpDelay() && e.onGround() && !CLAIMED.contains(e.getUUID())
                                && !e.getPersistentData().getBoolean(UNSTORED) && inTown(level, e.blockPosition()))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr));
        if (nearest.isEmpty()) return false;
        target = nearest.get();
        CLAIMED.add(target.getUUID());
        return true;
    }

    private static boolean inTown(ServerLevel level, BlockPos p) {
        return !ModList.get().isLoaded("exile_commons") || CommonsRoles.inTown(level, p);
    }

    @Override
    public boolean tick() {
        if (carried.isEmpty()) {
            if (target == null || !target.isAlive()) return false;
            if (!walk(target.blockPosition(), 1.6)) return true;
            carried = target.getItem().copy();
            CLAIMED.remove(target.getUUID());
            target.discard();
            target = null;
            hold(carried.copyWithCount(1));
            return true;
        }
        BlockPos drop = dropOff();
        if (!walk(drop, 2.5)) return true;
        // The nearest stores first: a wide box fills its containers lowest and northmost first, wherever they are.
        ItemStack rest = CoreStores.put(mob.level(), drop, NEAR_STORES, carried);
        if (!rest.isEmpty()) rest = CoreStores.put(mob.level(), drop, STORES, rest);
        if (!rest.isEmpty()) setDown(rest);
        carried = ItemStack.EMPTY;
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

    @Override
    public void stop() {
        super.stop();
        if (target != null) CLAIMED.remove(target.getUUID());
        target = null;
        if (!carried.isEmpty()) setDown(carried);
        carried = ItemStack.EMPTY;
    }

    @Override
    public Task task() {
        return Task.HAULING;
    }
}
