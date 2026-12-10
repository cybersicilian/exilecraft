package com.cybersicilian.exile_core.defense;

import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The pitch arrow (Act 5, #2980): an arrow dipped in the Cinder Host's cinder pitch, the arrow kind's fire round (the
 * gun's is the Incendiary Tip). It leaves the bow, the dispenser or the arrow turret alight, as a Flame bow's arrow does,
 * and vanilla's arrow sets what it hits burning for 5 s. Picked up again it is still a pitch arrow.
 */
public final class PitchArrowItem extends ArrowItem {
    /** How long the shot burns in flight, as long as a Flame bow's arrow. */
    private static final float BURN_SECONDS = 100.0f;

    public PitchArrowItem(Properties properties) {
        super(properties);
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack ammo, LivingEntity shooter, @Nullable ItemStack weapon) {
        return lit(super.createArrow(level, ammo, shooter, weapon));
    }

    /** The dispenser's and the arrow turret's shot ({@link ArrowLauncher}). */
    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        Projectile shot = super.asProjectile(level, pos, stack, direction);
        shot.igniteForSeconds(BURN_SECONDS);
        return shot;
    }

    private static AbstractArrow lit(AbstractArrow arrow) {
        arrow.igniteForSeconds(BURN_SECONDS);
        return arrow;
    }
}
