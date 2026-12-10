package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.ThermalShock;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Foundry Keeper's two answers to a player who keeps off (#2045; docs/bosses/06 § Attacks), both fed from its
 * crucible, so neither runs while it is cold:
 * <ul>
 *   <li><b>the Mould Torch</b> (Ian, 2026-12-03: "one arm should be able to turn into a flamethrower"): at a target 4.5
 *   to 10 blocks off, its right jaws peel open and a nozzle slides out of the forearm, the lane burns on the floor for
 *   {@link #TORCH_IGNITE} ticks, then a {@link FlameJet} plays for {@link #TORCH_JET} ticks, turning after the target
 *   at 30 degrees a second, slower than a walking player circles it at 6 blocks (41);</li>
 *   <li><b>the Whirligigs</b> (Ian, 2026-12-03: "a helicopter firework attack"), phase two on: the right tongs whip
 *   three rotors (five in the Dissonant phase) up out of the crucible, each chasing a player in turn and bursting on
 *   its fuse ({@link Whirligigs}).</li>
 * </ul>
 * The Keeper ticks this from its AI step; the pours wait while the torch burns, since the two share the crucible.
 */
final class KeeperRanged {
    private static final int TORCH_PERIOD = 200;
    private static final double TORCH_NEAR = 4.5;
    private static final double TORCH_FAR = 10.0;
    static final double TORCH_LENGTH = 9.0;
    static final double TORCH_HALF_WIDTH = 1.0;
    static final float TORCH_TURN = 1.5F;
    /** Ticks from the torch's cue to the jet lighting (its clip's 1.0 s), and how long it burns. */
    static final int TORCH_IGNITE = 20;
    private static final int TORCH_JET = 50;
    private static final float TORCH_DAMAGE = 3.0F;
    private static final int TORCH_HEAT = 15;
    /** Where the nozzle sits from its feet as it fires (the flame_arm clip's aim): right, ahead and up, in blocks. */
    private static final double TORCH_SIDE = 0.8;
    private static final double TORCH_AHEAD = 1.4;
    private static final double TORCH_NOZZLE_HEIGHT = 2.6;

    private static final int WHIRL_PERIOD = 220;
    /** Ticks from the whirligig cue to the rotors leaving the crucible (its clip's 0.8 s). */
    static final int WHIRL_RELEASE = 16;
    static final double WHIRL_HOVER = 2.5;
    static final double WHIRL_SPEED = 0.12;
    static final int WHIRL_FUSE = 80;
    static final int WHIRL_HOLD = 20;
    static final double WHIRL_RADIUS = 2.0;
    private static final float WHIRL_DAMAGE = 6.0F;
    private static final int WHIRL_HEAT = 10;
    private static final String WHIRL_CLIP = "whirligig";

    private final FoundryKeeperEntity keeper;
    private final FlameJet torch = mouldTorch();
    private final Whirligigs whirligigs = whirligigs();
    private int torchTimer;
    private int whirlTimer;

    KeeperRanged(FoundryKeeperEntity keeper) {
        this.keeper = keeper;
    }

    /** The Mould Torch's jet, in the Keeper's own particles: a blue-white torch flame, soot and molten spatter. */
    static FlameJet mouldTorch() {
        BossParticles.Set fx = FoundryKeeperEntity.FX;
        return new FlameJet(TORCH_LENGTH, TORCH_HALF_WIDTH, TORCH_TURN,
                new FlameJet.Look(fx.get("torch"), fx.get("soot"), fx.get("spatter")));
    }

    /** The Whirligigs, in the Keeper's own particles: flame blades, an iron-spark hub, gold stars and a gold burst. */
    static Whirligigs whirligigs() {
        BossParticles.Set fx = FoundryKeeperEntity.FX;
        return new Whirligigs(WHIRL_HOVER, WHIRL_SPEED, WHIRL_FUSE, WHIRL_HOLD, WHIRL_RADIUS,
                new Whirligigs.Look(fx.get("flare"), fx.get("spark"), fx.get("star"), fx.get("mark"), fx.get("burst"),
                        fx.get("steam")));
    }

    /** Whether the limb that makes {@code move} is still on it (a move begun before it broke lands only if so). */
    private boolean can(String move) {
        return FoundryKeeperEntity.LIMBS.can(keeper.parts(), move);
    }

    /** Whether the torch is burning: it stands, swings at nobody and holds its pours. */
    boolean burning() {
        return torch.burning();
    }

    /** One AI step with a target, while it is free to act: the torch burns or may start, and the rotors may fly. */
    void tick(ServerLevel level, LivingEntity target) {
        ThermalShock heat = keeper.heat();
        if (torch.burning()) {
            burn(level, target);
        } else if (++torchTimer >= TORCH_PERIOD && !keeper.windingUp() && heat.canPour() && can("flame_arm")) {
            double d = keeper.distanceTo(target);
            if (d >= TORCH_NEAR && d <= TORCH_FAR && keeper.hasLineOfSight(target)) {
                torchTimer = 0;
                aim(target);
            }
        }
        if (keeper.phase() >= 2 && ++whirlTimer >= WHIRL_PERIOD && !keeper.windingUp() && !torch.burning()
                && heat.canPour() && can("whirligig")) {
            whirlTimer = 0;
            keeper.cue(FoundryKeeperEntity.WHIRL_CUE); // the right tongs dip into the crucible and whip the rotors up
            keeper.windup(WHIRL_RELEASE, this::fling);
        }
    }

    // The Mould Torch.
    /** It turns to the target, the right arm comes up and the nozzle slides out; the jet's lane burns on the floor. */
    private void aim(LivingEntity target) {
        float yaw = (float) (Mth.atan2(target.getZ() - keeper.getZ(), target.getX() - keeper.getX()) * Mth.RAD_TO_DEG)
                - 90.0F;
        face(yaw);
        Vec3 from = floorUnderNozzle(yaw);
        GroundLane lane = new GroundLane(from, from.add(Vec3.directionFromRotation(0.0F, yaw).scale(TORCH_LENGTH)),
                TORCH_HALF_WIDTH, FoundryKeeperEntity.FX.get("mark"));
        keeper.cue(FoundryKeeperEntity.TORCH_CUE);
        keeper.windup(TORCH_IGNITE, lane, () -> {
            ThermalShock heat = keeper.heat();
            if (!heat.stands() && heat.canPour() && can("flame_arm") && keeper.level() instanceof ServerLevel level) {
                torch.light(yaw, TORCH_JET);
                keeper.addHeat(level, TORCH_HEAT); // it burns from the crucible
                keeper.playSound(SoundEvents.FIRECHARGE_USE, 2.5F, 0.7F);
            }
        });
    }

    /** A tick of the jet: it stands, turns after the target, burns everyone in the jet out to the first block. */
    private void burn(ServerLevel level, LivingEntity target) {
        keeper.getNavigation().stop();
        keeper.getMoveControl().setWantedPosition(keeper.getX(), keeper.getY(), keeper.getZ(), 0.0);
        torch.turnToward(keeper.position(), target.position());
        float yaw = torch.yaw();
        face(yaw);
        Vec3 ahead = keeper.position().add(torch.along().scale(4.0));
        keeper.getLookControl().setLookAt(ahead.x, keeper.getEyeY(), ahead.z);
        Vec3 floor = floorUnderNozzle(yaw);
        double reach = torch.reach(keeper, floor);
        torch.draw(level, floor.add(0.0, TORCH_NOZZLE_HEIGHT, 0.0), floor, reach);
        AABB box = keeper.getBoundingBox().inflate(TORCH_LENGTH + 1.0, 3.0, TORCH_LENGTH + 1.0);
        for (Player player : level.getEntitiesOfClass(Player.class, box,
                pl -> !pl.isCreative() && !pl.isSpectator() && torch.covers(floor, reach, pl.position()))) {
            if (player.hurt(BossDamage.blow(keeper, "foundry_keeper_torch"), TORCH_DAMAGE)) {
                player.igniteForSeconds(3.0F);
            }
        }
        if (keeper.tickCount % 5 == 0) {
            keeper.playSound(SoundEvents.BLAZE_BURN, 2.5F, 0.6F);
        }
        torch.tick();
    }

    /** Puts the torch out, with a hiss if it was burning: quenched, cold, or dragged from its hall. */
    void douse(ServerLevel level) {
        if (!torch.burning()) return;
        torch.douse();
        keeper.playSound(SoundEvents.FIRE_EXTINGUISH, 2.0F, 1.2F);
        Vec3 at = floorUnderNozzle(torch.yaw()).add(0.0, TORCH_NOZZLE_HEIGHT, 0.0);
        level.sendParticles(FoundryKeeperEntity.FX.get("steam"), at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.02);
    }

    private void face(float yaw) {
        keeper.setYRot(yaw);
        keeper.setYBodyRot(yaw);
        keeper.setYHeadRot(yaw);
    }

    /** The ground under the nozzle facing {@code yaw}: out past its right shoulder, ahead of its body. */
    private Vec3 floorUnderNozzle(float yaw) {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, yaw);
        Vec3 right = new Vec3(-ahead.z, 0.0, ahead.x).scale(TORCH_SIDE);
        return keeper.position().add(right).add(ahead.scale(TORCH_AHEAD));
    }

    // The Whirligigs.
    /** The rotors leave the crucible's mouth whirling, one for each player in turn, the target first. */
    private void fling() {
        ThermalShock heat = keeper.heat();
        if (!(keeper.level() instanceof ServerLevel level) || heat.stands() || !heat.canPour() || !can("whirligig")) {
            return;
        }
        Vec3 from = keeper.parts().boneAt(WHIRL_CLIP, WHIRL_RELEASE, "crucible_molten");
        if (from == null) from = keeper.position().add(0.0, 3.3, 0.0);
        LivingEntity target = keeper.getTarget();
        List<LivingEntity> chased = new ArrayList<>();
        if (target != null && target.isAlive()) chased.add(target);
        chased.addAll(level.getEntitiesOfClass(Player.class, keeper.getBoundingBox().inflate(24.0),
                pl -> pl.isAlive() && !pl.isCreative() && !pl.isSpectator() && pl != target));
        whirligigs.fling(from, chased, keeper.phase() >= 3 ? 5 : 3, keeper.getRandom());
        keeper.addHeat(level, WHIRL_HEAT);
    }

    /** The rotors fly whatever the Keeper does, and every burst hurts and burns whoever stands in its ring. */
    void tickRotors(ServerLevel level) {
        if (whirligigs.size() == 0) return;
        for (Vec3 ground : whirligigs.tick(level, keeper.getY())) {
            AABB box = new AABB(ground, ground).inflate(WHIRL_RADIUS, 4.0, WHIRL_RADIUS);
            for (Player player : level.getEntitiesOfClass(Player.class, box,
                    pl -> !pl.isCreative() && !pl.isSpectator() && whirligigs.covers(ground, pl.position()))) {
                if (player.hurt(BossDamage.blow(keeper, "foundry_keeper_whirligig"), WHIRL_DAMAGE)) {
                    player.igniteForSeconds(2.0F);
                }
            }
        }
    }

    /** On death: the torch goes out and the rotors in the air fizzle. */
    void clear() {
        torch.douse();
        whirligigs.clear();
    }
}
