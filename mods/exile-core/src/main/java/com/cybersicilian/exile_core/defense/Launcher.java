package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.Turrets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What a turret fires ({@link TurretBlockEntity} picks the target and finds the ammo; exile-rules {@link Turrets} keeps
 * the shared rules). One launcher per ammo kind: the arrow turret's {@link ArrowLauncher}, the coin turret's
 * {@link CoinLauncher}, the musket turret's {@link GunLauncher} (Iron's Arms bullets, #478), and {@link CannonFireControl},
 * which fires a Create Big Cannons mount by redstone.
 */
public interface Launcher {
    /** Range, interval and the round's ballistics. */
    Turrets.Profile profile();

    /** Whether {@code stack} is a round this launcher draws from the stores touching the turret. */
    boolean accepts(ItemStack stack);

    /** Where its shots leave from, for sight lines and aim; {@code null} when it can't fire now (no cannon on it). */
    Vec3 muzzle(ServerLevel level, BlockPos pos);

    /**
     * Fires at {@code target} along {@code aim}; {@code target} is {@code null} when fire control shells a spot a spotter
     * called ({@link TurretBlockEntity#call}). {@code round} is one round drawn from the stores, or empty for a launcher
     * that loads its own ({@link #drawsRounds()} false). Returns whether it fired; a round it didn't fire goes back.
     */
    boolean fire(ServerLevel level, BlockPos pos, Vec3 muzzle, @javax.annotation.Nullable LivingEntity target, Turrets.Aim aim,
                 ItemStack round);

    /** Called on each re-aim with no target in sight: stop firing. */
    default void idle(ServerLevel level, BlockPos pos) {}

    /**
     * What goes back to the stores after {@code round} was fired: empty for a round the shot used up (an arrow, a
     * bullet), the round itself, spent a little, for one that is kept (a charge cell, #3237).
     */
    default ItemStack afterShot(ItemStack round) { return ItemStack.EMPTY; }

    /** Shots a stack in the stores holds for this launcher, for the dial: its count, or a cell's charge in shots. */
    default int shotsIn(ItemStack stack) { return stack.getCount(); }

    /** Whether each shot draws one round from the stores (the arrow turret) or the launcher loads itself (fire control). */
    default boolean drawsRounds() { return true; }
}
