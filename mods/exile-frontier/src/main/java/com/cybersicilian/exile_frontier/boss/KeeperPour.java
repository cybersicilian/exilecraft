package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.ThermalShock;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the Foundry Keeper's crucible gives (#2164, split out of {@link FoundryKeeperEntity}): the pour, a line of molten
 * metal across the floor toward you that glows a second first (in the Dissonant third a cross); the cast copy of what
 * you hold, thrown from the left tongs in phase two; and in a Hollow world the pool poured under whoever stands still.
 * The Keeper ticks it from its AI step; the pours wait while the torch burns, since the two share the crucible.
 */
final class KeeperPour {
    private static final int POUR_PERIOD = 110;
    /** Ticks from the pour's cue to the metal landing: its clip tips the crucible full over at 1.2 s. */
    private static final int POUR_TELEGRAPH = 24;
    private static final int POUR_LENGTH = 14;
    private static final int WHITE_HOT_POUR_PERIOD = 70;
    /** Ticks between cast copies in phase two. */
    private static final int THROW_PERIOD = 60;
    /** How far from it a player is under its boil-over's spit, and the most it hangs a drop over. */
    private static final double SPIT_REACH = 24.0;
    private static final int SPIT_MOST = 4;

    private final FoundryKeeperEntity keeper;
    private int pourTimer;
    private final List<Vec3> pourLine = new ArrayList<>();
    private int castTimer;
    /** Hollow: where the target stood a few seconds ago, and how long it has been far away. */
    private Vec3 lastSeenAt = Vec3.ZERO;
    private int farTicks;

    KeeperPour(FoundryKeeperEntity keeper) {
        this.keeper = keeper;
    }

    /** A line is marked or glowing: the pour is under way. */
    boolean pouring() {
        return !pourLine.isEmpty();
    }

    /** The marked line is dropped (a phase turn, a quench, the blowout, no target); the clock runs on. */
    void clear() {
        pourLine.clear();
    }

    /** The line dropped and the clock back to the start (out of its hall, fallen, the crucible cold). */
    void stop() {
        pourLine.clear();
        pourTimer = 0;
    }

    private int period() {
        return keeper.heat().whiteHot() ? WHITE_HOT_POUR_PERIOD : POUR_PERIOD;
    }

    /**
     * The pour clock and the cast throw. The pour waits while the torch burns and, short of its tell, while a string of
     * blows runs; the line glows from the tell until the metal lands. The cast comes in phase two between strings.
     */
    void tick(ServerLevel level, LivingEntity target, boolean stringing, boolean burning) {
        int period = period();
        if (!burning && (!stringing || pourTimer >= period - POUR_TELEGRAPH)) {
            pourTimer++; // the torch and the pours share the crucible: the pour waits while the torch burns
        }
        if (pourTimer == period - POUR_TELEGRAPH) {
            if (pourLine.isEmpty()) {
                plan(target);
            }
            if (!pourLine.isEmpty()) {
                keeper.cue(FoundryKeeperEntity.POUR_CUE); // it tips its crucible as the line glows
            }
        }
        if (!pourLine.isEmpty() && pourTimer < period && pourTimer % 4 == 0) {
            for (Vec3 p : pourLine) {
                level.sendParticles(FoundryKeeperEntity.FX.get("mark"), p.x, p.y + 0.05, p.z, 1, 0.2, 0.0, 0.2, 0.0);
            }
        }
        if (pourTimer >= period) {
            pour(level);
            pourTimer = 0;
        }

        if (keeper.phase() >= 2 && FoundryKeeperEntity.LIMBS.can(keeper.parts(), "cast_throw") && ++castTimer >= THROW_PERIOD
                && !keeper.windingUp() && !burning && !stringing) {
            castTimer = 0;
            keeper.cue(FoundryKeeperEntity.THROW_CUE); // the left tongs dip into the crucible for the copy
            keeper.windup(FoundryKeeperEntity.THROW_RELEASE, this::releaseCast);
        }
    }

    /** Marks out a straight line along the floor from the Keeper toward the target. */
    private void plan(LivingEntity target) {
        pourLine.clear();
        Vec3 from = keeper.position();
        Vec3 dir = new Vec3(target.getX() - from.x, 0, target.getZ() - from.z);
        if (dir.lengthSqr() < 1.0E-4) {
            return;
        }
        dir = dir.normalize();
        for (int i = 1; i <= POUR_LENGTH; i++) {
            pourLine.add(from.add(dir.scale(i)));
        }
        if (keeper.phase() >= 3) {
            // A second line across the first, through where the target stands.
            Vec3 across = new Vec3(-dir.z, 0, dir.x);
            Vec3 at = new Vec3(target.getX(), from.y, target.getZ());
            for (int i = -POUR_LENGTH / 2; i <= POUR_LENGTH / 2; i++) {
                pourLine.add(at.add(across.scale(i)));
            }
        }
        keeper.playSound(SoundEvents.LAVA_AMBIENT, 2.0F, 0.6F);
    }

    private void pour(ServerLevel level) {
        if (pourLine.isEmpty()) {
            return;
        }
        keeper.playSound(SoundEvents.LAVA_POP, 3.0F, 0.5F);
        BossImpact.shake(level, pourLine.get(pourLine.size() / 2), 16.0, 0.3F, 8);
        keeper.heatTurns().add(level, ThermalShock.POUR_HEAT);
        float damage = keeper.phase() == 1 ? 9.0F : 12.0F; // the third phase adds lines, not damage
        for (Vec3 p : pourLine) {
            level.sendParticles(FoundryKeeperEntity.FX.get("spatter"), p.x, p.y + 0.2, p.z, 3, 0.2, 0.0, 0.2, 0.12);
            for (Player player : level.getEntitiesOfClass(Player.class, new AABB(p, p).inflate(0.9, 1.0, 0.9),
                    pl -> !pl.isCreative() && !pl.isSpectator())) {
                if (player.invulnerableTime == 0) {
                    player.hurt(BossDamage.blow(keeper, "foundry_keeper_pour"), damage);
                    player.igniteForSeconds(4.0F);
                }
            }
        }
        pourLine.clear();
    }

    /**
     * Hollow: the Keeper reads how you fight it. Every three seconds it checks the target. If they've barely
     * moved, it plans a pool under their feet for the next pour; if they've kept more than 10 blocks off for
     * three seconds, its Tong Vault comes due at once (a marked leap, never an untold one: {@link KeeperVault}).
     */
    void learn(LivingEntity target) {
        if (keeper.distanceToSqr(target) > 10.0 * 10.0) {
            if (++farTicks >= 60) {
                farTicks = 0;
                keeper.vault().due();
            }
        } else {
            farTicks = 0;
        }
        if (keeper.tickCount % 60 == 0) {
            if (lastSeenAt.distanceToSqr(target.position()) < 2.0 * 2.0 && pourLine.isEmpty()
                    && pourTimer < period() - POUR_TELEGRAPH) {
                // Standing still: skip ahead to a pour around them.
                pourTimer = period() - POUR_TELEGRAPH - 1;
                pourLine.clear();
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        pourLine.add(new Vec3(target.getX() + dx, target.getY(), target.getZ() + dz));
                    }
                }
                keeper.playSound(SoundEvents.LAVA_AMBIENT, 2.0F, 0.6F);
            }
            lastSeenAt = target.position();
        }
    }

    /**
     * Its phase turn's boil-over (#1482): the iron it spits up out of the pot hangs over each player in its hall, cast
     * in the shape of what they hold (a scorchsteel ingot for an empty hand, or for what vanilla's spawner would throw
     * as itself), an ominous drop that chimes and then falls where they stood as a hot cast ({@link OminousDrop}). Its
     * reel through the stamp is the time to read the drops and step out from under them.
     */
    void spit(ServerLevel level) {
        int hung = 0;
        for (Player player : level.getEntitiesOfClass(Player.class, keeper.getBoundingBox().inflate(SPIT_REACH),
                p -> !p.isCreative() && !p.isSpectator())) {
            ItemStack held = player.getMainHandItem();
            ItemStack shown = OminousDrop.shows(held) ? held : new ItemStack(FrontierRegistries.SCORCHSTEEL_INGOT.get());
            if (OminousDrop.hang(level, keeper, player, shown, OminousDrop.Shot.CAST_COPY) && ++hung >= SPIT_MOST) return;
        }
    }

    /**
     * The cast copy leaves the left tongs, where the throw clip draws them on its release frame, a copy of what the
     * target holds now, thrown with no spread at where they stand: the wind-up was the warning, and a strafe beats it.
     */
    private void releaseCast() {
        LivingEntity target = keeper.getTarget();
        if (!(keeper.level() instanceof ServerLevel level) || target == null || !target.isAlive()
                || keeper.heat().stands() || !FoundryKeeperEntity.LIMBS.can(keeper.parts(), "cast_throw")) {
            return;
        }
        Vec3 from = keeper.parts().boneAt("cast_throw", FoundryKeeperEntity.THROW_RELEASE, "left_tongs");
        if (from == null) from = new Vec3(keeper.getX(), keeper.getEyeY() - 0.2, keeper.getZ());
        CastCopyProjectile cast = new CastCopyProjectile(level, keeper);
        ItemStack held = target.getMainHandItem();
        if (!held.isEmpty()) {
            cast.setItem(held.copyWithCount(1));
        }
        cast.setPos(from.x, from.y, from.z);
        double dx = target.getX() - from.x;
        double dy = target.getY(0.5) - from.y;
        double dz = target.getZ() - from.z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        cast.shoot(dx, dy + flat * 0.15, dz, 1.3F, 0.0F);
        level.addFreshEntity(cast);
        keeper.playSound(SoundEvents.BLAZE_SHOOT, 1.5F, 0.6F);
    }
}
