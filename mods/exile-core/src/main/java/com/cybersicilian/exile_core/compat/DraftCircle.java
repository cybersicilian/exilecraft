package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.phys.AABB;

/** One per crank. Cache only the clearance of the full sweep, never feeding or the leash. */
public final class DraftCircle {
    private int worker = -1;
    private long checked;
    private boolean open;

    public static boolean ready(Mob mob, BlockPos crank) {
        return mob instanceof Animal animal && animal.isAlive() && !animal.isBaby()
                && !animal.isVehicle() && !animal.isPassenger()
                && !(animal instanceof TamableAnimal pet && pet.isOrderedToSit())
                && animal.getLeashHolder() instanceof LeashFenceKnotEntity knot
                && knot.isAlive() && knot.blockPosition().equals(crank) && Livestock.fed(animal);
    }

    public boolean clear(Mob mob, BlockPos crank, double x, double y, double z) {
        var level = mob.level();
        long now = level.getGameTime();
        if (worker != mob.getId() || checked > now || now - checked >= 20) {
            worker = mob.getId();
            checked = now;
            open = sweep(mob, crank, x, z);
        }
        if (!open) return false;
        // A newly placed obstacle must stop this step even between sweeps.
        var next = mob.getBoundingBox().move(x - mob.getX(), y - mob.getY(), z - mob.getZ());
        var floor = BlockPos.containing(x, y - 1, z);
        if (level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()
                || level.getBlockCollisions(mob, next).iterator().hasNext()) {
            open = false;
            return false;
        }
        return true;
    }

    private static boolean sweep(Mob mob, BlockPos crank, double x, double z) {
        double cx = crank.getX() + 0.5, cz = crank.getZ() + 0.5;
        double dx = x - cx, dz = z - cz;
        double radius2 = dx * dx + dz * dz;
        double half = mob.getBbWidth() / 2;
        double reach = Math.sqrt(radius2) + half;
        var area = new AABB(cx - reach, crank.getY(), cz - reach, cx + reach, crank.getY() + mob.getBbHeight(), cz + reach);
        for (var shape : mob.level().getBlockCollisions(mob, area)) {
            for (var box : shape.toAabbs()) {
                if (box.maxY > area.minY && box.minY < area.maxY && crosses(box, cx, cz, radius2, half)) return false;
            }
        }
        return true;
    }

    /** Expand a solid by the animal's footprint. Its circle must lie outside or entirely around that rectangle. */
    static boolean crosses(AABB box, double cx, double cz, double radius2, double half) {
        double minX = box.minX - cx - half, maxX = box.maxX - cx + half;
        double minZ = box.minZ - cz - half, maxZ = box.maxZ - cz + half;
        double nearX = Math.max(0, Math.max(minX, -maxX)), nearZ = Math.max(0, Math.max(minZ, -maxZ));
        double farX = Math.max(Math.abs(minX), Math.abs(maxX)), farZ = Math.max(Math.abs(minZ), Math.abs(maxZ));
        return nearX * nearX + nearZ * nearZ < radius2 && farX * farX + farZ * farZ > radius2;
    }
}
