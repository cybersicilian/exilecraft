package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.ThermalShock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Foundry Keeper's heat meter at work (#2164, split out of {@link FoundryKeeperEntity}): the glow players read it
 * by, the quench when cold reaches it ({@link ColdContact}), what each turn of the meter does ({@link ThermalShock}),
 * and the blowout when it is left white-hot: six marked lines of molten iron from its feet. The meter itself is the
 * Keeper's ({@link FoundryKeeperEntity#heat()}); the Keeper ticks this from its AI step.
 */
final class KeeperHeat {
    /** The blowout: molten iron jets along this many lines from its feet, this long, hitting this near either side. */
    private static final int BLOWOUT_LINES = 6;
    private static final double BLOWOUT_LENGTH = 7.0;
    private static final double BLOWOUT_HALF_WIDTH = 0.9;

    private final FoundryKeeperEntity keeper;
    /** The facing the blowout's six lines are laid from, set as it plants. */
    private float blowoutYaw;

    KeeperHeat(FoundryKeeperEntity keeper) {
        this.keeper = keeper;
    }

    /** The meter's tick, and the glow players read it by: flames at quench heat, white sparks and a whistle above. */
    void tick(ServerLevel level) {
        ThermalShock heat = keeper.heat();
        on(level, heat.tick(keeper.phase()));
        keeper.showHeat(heat.heat());
        Vec3 at = keeper.position();
        if (heat.state() == ThermalShock.State.BLOWING) {
            if (heat.stateTicks() % 4 == 0) {
                // The six spark lines: where the jets will run, a bar along each meeting its end as they go.
                double progress = heat.stateTicks() / (double) ThermalShock.BLOWOUT_TELL;
                for (int i = 0; i < BLOWOUT_LINES; i++) {
                    new GroundLane(at, at.add(blowoutLine(i).scale(BLOWOUT_LENGTH)), BLOWOUT_HALF_WIDTH,
                            FoundryKeeperEntity.FX.get("mark")).draw(level, progress);
                }
            }
            if (heat.stateTicks() % 10 == 0) {
                keeper.playSound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 3.0F, 1.0F + heat.stateTicks() / 40.0F);
            }
        } else if (heat.whiteHot()) {
            if (keeper.tickCount % 3 == 0) {
                level.sendParticles(FoundryKeeperEntity.FX.get("glint"), at.x, at.y + 2.5, at.z, 2, 0.6, 0.6, 0.6, 0.02);
            }
            if (keeper.tickCount % 40 == 0) {
                keeper.playSound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 2.0F, 1.8F); // the kettle whistle
            }
        } else if (heat.quenchable() && keeper.tickCount % 6 == 0) {
            level.sendParticles(FoundryKeeperEntity.FX.get("flare"), at.x, at.y + 2.0, at.z, 3, 0.5, 0.8, 0.5, 0.01);
        } else if (heat.state() == ThermalShock.State.BRITTLE && keeper.tickCount % 10 == 0) {
            level.sendParticles(FoundryKeeperEntity.FX.get("soot"), at.x, at.y + 2.0, at.z, 4, 0.5, 0.8, 0.5, 0.01);
        }
    }

    /** Cold reached it: it boils the cold off, and steams or cracks. */
    void douse(ServerLevel level) {
        ThermalShock.Event event = keeper.heat().douse();
        if (event != ThermalShock.Event.NONE) {
            ColdContact.boilOff(keeper);
            keeper.showHeat(keeper.heat().heat());
            on(level, event);
        }
    }

    /** Heat drawn from the crucible by a move: a pour, the torch, the whirligigs, a phase turn's boil-over. */
    void add(ServerLevel level, int amount) {
        on(level, keeper.heat().pour(amount));
    }

    private void on(ServerLevel level, ThermalShock.Event event) {
        double x = keeper.getX();
        double y = keeper.getY();
        double z = keeper.getZ();
        switch (event) {
            case WHITE_HOT -> {
                keeper.playSound(SoundEvents.FIRECHARGE_USE, 3.0F, 0.6F);
                level.sendParticles(FoundryKeeperEntity.FX.get("glint"), x, y + 2, z, 30, 1, 1, 1, 0.05);
            }
            case BLOWOUT_TELL -> {
                keeper.pours().clear();
                keeper.combos().stop();
                blowoutYaw = keeper.yBodyRot;
                keeper.cue(FoundryKeeperEntity.BLOWOUT_CUE); // it plants and its parting lines split white, the jets leaving on the clip's 2.0 s
                keeper.playSound(SoundEvents.ANVIL_LAND, 3.0F, 0.5F);
            }
            case BLOWOUT -> blowout(level);
            case STEAMED -> {
                keeper.playSound(SoundEvents.FIRE_EXTINGUISH, 2.0F, 1.0F);
                level.sendParticles(FoundryKeeperEntity.FX.get("steam"), x, y + 1.5, z, 15, 0.6, 1.0, 0.6, 0.02);
            }
            case QUENCHED -> {
                // A crack like a bell: the iron goes from white heat to cold all at once.
                keeper.pours().clear();
                keeper.combos().stop();
                keeper.cue(FoundryKeeperEntity.QUENCH_CUE); // it recoils and shudders through the stagger
                BossImpact.shake(level, keeper.position(), 24.0, 0.5F, 14);
                keeper.finisher().free(); // its verb lets go of anyone in its tongs (docs/bosses/finishers.md)
                keeper.playSound(SoundEvents.FIRE_EXTINGUISH, 4.0F, 0.6F);
                keeper.playSound(SoundEvents.ANVIL_DESTROY, 3.0F, 0.6F);
                level.sendParticles(FoundryKeeperEntity.FX.get("steam"), x, y + 1.5, z, 80, 1.5, 1.5, 1.5, 0.05);
            }
            case BRITTLE -> keeper.playSound(SoundEvents.IRON_GOLEM_DAMAGE, 2.0F, 0.5F);
            default -> {
            }
        }
    }

    /**
     * Left white-hot, it blows out: molten iron jets along the six lines it showed for two seconds. Between two lines
     * is safe, and the gaps widen outward, so the way out is to back off along one.
     */
    private void blowout(ServerLevel level) {
        keeper.playSound(SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.7F);
        BossImpact.shake(level, keeper.position(), 28.0, 0.7F, 20);
        Vec3 from = keeper.position();
        for (int i = 0; i < BLOWOUT_LINES; i++) {
            Vec3 along = blowoutLine(i);
            for (double d = 0.5; d <= BLOWOUT_LENGTH; d += 0.75) {
                level.sendParticles(FoundryKeeperEntity.FX.get("spatter"), from.x + along.x * d, from.y + 0.2,
                        from.z + along.z * d, 2, 0.15, 0.1, 0.15, 0.1);
                level.sendParticles(FoundryKeeperEntity.FX.get("flare"), from.x + along.x * d, from.y + 0.3,
                        from.z + along.z * d, 2, 0.2, 0.3, 0.2, 0.02);
            }
        }
        for (Player player : level.getEntitiesOfClass(Player.class,
                keeper.getBoundingBox().inflate(BLOWOUT_LENGTH, 2.0, BLOWOUT_LENGTH),
                pl -> !pl.isCreative() && !pl.isSpectator() && onBlowoutLine(pl.position()))) {
            player.hurt(BossDamage.blow(keeper, "foundry_keeper_blowout"), 14.0F);
            player.igniteForSeconds(3.0F);
        }
    }

    /** The blowout's line {@code i}, a flat unit direction: six of them 60 degrees apart from its facing as it planted. */
    private Vec3 blowoutLine(int i) {
        return Vec3.directionFromRotation(0.0F, blowoutYaw + i * (360.0F / BLOWOUT_LINES));
    }

    /** Whether {@code at} stands on one of the blowout's lines: within its half width of one, out to its length. */
    boolean onBlowoutLine(Vec3 at) {
        double dx = at.x - keeper.getX();
        double dz = at.z - keeper.getZ();
        for (int i = 0; i < BLOWOUT_LINES; i++) {
            Vec3 along = blowoutLine(i);
            double t = Mth.clamp(dx * along.x + dz * along.z, 0.0, BLOWOUT_LENGTH);
            if (Mth.square(dx - along.x * t) + Mth.square(dz - along.z * t) <= BLOWOUT_HALF_WIDTH * BLOWOUT_HALF_WIDTH) {
                return true;
            }
        }
        return false;
    }
}
