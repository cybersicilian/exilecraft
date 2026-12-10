package com.cybersicilian.exile_frontier.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * A boss's home ground (#891, first slice of {@code docs/bosses/README.md}'s BossArena): its centre and leash. A boss
 * dragged past the leash drops its target, walks home and heals a hundredth of its health a second; the boss skips
 * its attacks while it does. A boss with no centre set (one spawned from an egg) is never leashed. The centre is saved
 * as {@code Arena}, the key the Keeper and the Regent already wrote, so old saves keep their arenas.
 *
 * <p>The leash is per boss (#2650): the constructor's figure is the default, and a boss whose ground is sized when it
 * rises (the Ooze Regent's island, rim + 4) sets its own with {@link #setLeash}. A leash set that way is saved as
 * {@code ArenaLeash}; a save without the key keeps the constructor's figure, so older saves load unchanged.
 */
public final class BossArena {
    private static final String KEY = "Arena";
    private static final String LEASH_KEY = "ArenaLeash";
    private final double defaultLeash;
    private double leash;
    private BlockPos centre = BlockPos.ZERO;

    public BossArena(double leash) {
        this.defaultLeash = leash;
        this.leash = leash;
    }

    /** Sets this boss's own leash (its ground was sized when it rose); saved with the centre. */
    public void setLeash(double leash) {
        this.leash = leash;
    }

    public void setCentre(BlockPos centre) {
        this.centre = centre;
    }

    public BlockPos centre() {
        return centre;
    }

    public double leash() {
        return leash;
    }

    /**
     * Whether {@code at} lies at least {@code margin} inside the leash, seen from above: a spot a boss may jump or be
     * thrown to without its leash pulling it home. Anywhere, while it has no centre.
     */
    public boolean within(Vec3 at, double margin) {
        if (centre.equals(BlockPos.ZERO)) return true;
        double reach = Math.max(0.0, leash - margin);
        return Mth.square(at.x - (centre.getX() + 0.5)) + Mth.square(at.z - (centre.getZ() + 0.5)) <= reach * reach;
    }

    /**
     * Whether a player at {@code at} is in the fight's ground: within the leash seen from above, and no more than
     * {@code below} under nor {@code above} over {@code floorY}. Anywhere, while it has no centre.
     */
    public boolean holds(Vec3 at, double floorY, double below, double above) {
        return within(at, 0.0) && at.y >= floorY - below && at.y <= floorY + above;
    }

    /** Whether the boss is out past its leash; if so it has dropped its target, set off home and maybe healed. */
    public boolean pullHome(Mob boss) {
        if (centre.equals(BlockPos.ZERO) || boss.distanceToSqr(Vec3.atBottomCenterOf(centre)) <= leash * leash) {
            return false;
        }
        boss.setTarget(null);
        boss.getNavigation().moveTo(centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5, 1.2);
        if (boss.tickCount % 20 == 0) {
            boss.heal(boss.getMaxHealth() * 0.01F);
        }
        return true;
    }

    public void save(CompoundTag tag) {
        tag.putLong(KEY, centre.asLong());
        if (leash != defaultLeash) tag.putDouble(LEASH_KEY, leash);
    }

    public void load(CompoundTag tag) {
        centre = BlockPos.of(tag.getLong(KEY));
        leash = tag.contains(LEASH_KEY) ? tag.getDouble(LEASH_KEY) : defaultLeash;
    }
}
