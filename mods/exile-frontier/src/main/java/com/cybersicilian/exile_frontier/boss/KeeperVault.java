package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Foundry Keeper's Tong Vault, its answer to whoever keeps off (docs/bosses/06 § Attacks; Ian, 2026-12-03: fights
 * that don't feel flat): it turns on them, plants both tongs ahead, vaults on them, raises them in the air and drives
 * them into the floor where they stood at the cue. The caster's long reach, not the Regent's jump: it goes on its tongs.
 *
 * <p>The ring is the tell, marked round where the tongs come down from the cue and filling to its edge as they land
 * ({@link #LANDS}, 1.5 s), so whoever walks out of it is never hit. It flies a scripted arc ({@link Leap}) so it lands
 * where the ring said, and only when the arc and the landing are clear and inside its hall. Quenched in the crouch it
 * never leaves the floor; quenched in the air it comes down and strikes nobody. Once down it stays bent over its tongs
 * until the clip ends: the window to hit it.
 */
final class KeeperVault {
    static final String CLIP = "vault";
    /** Ticks from the cue (the vault clip at 20 a second): its feet leave the floor, the tongs land, it may move again. */
    static final int TAKEOFF = 12;
    static final int LANDS = 30;
    static final int LENGTH = 44;
    /** It vaults at a target this far off, seen from above: past the clap's reach, within its hall. */
    static final double MIN_RANGE = 7.0;
    static final double MAX_RANGE = 16.0;
    /** Ticks between vaults. */
    private static final int PERIOD = 160;
    /** Everyone this near where the tongs come down is hit. */
    static final double RADIUS = 3.0;
    private static final double RISE = 3.0;
    /** How far ahead of its feet the tongs land, until its hitboxes are built. */
    private static final double REACH = 2.2;
    private static final double LEASH_MARGIN = 3.0;
    private static final float DAMAGE = 10.0F;
    private static final double SHOVE = 1.0;
    private static final double LIFT = 0.45;

    private final FoundryKeeperEntity keeper;
    private final BossArena arena;
    private int timer = PERIOD / 2;
    private long startedAt = Long.MIN_VALUE / 2;
    private @Nullable Vec3 strike;
    private @Nullable Leap arc;
    private int flown;

    KeeperVault(FoundryKeeperEntity keeper, BossArena arena) {
        this.keeper = keeper;
        this.arena = arena;
    }

    /** Whether a vault is playing (nothing else starts, so no other clip cuts it short). */
    boolean busy(long now) {
        return now - startedAt < LENGTH;
    }

    /** Server, each tick of the fight: counts toward the next vault. */
    void tick() {
        if (timer < PERIOD) timer++;
    }

    /** Whether a vault is due (where its partner stands is the combo's read, and {@link #start}'s). */
    boolean ready() {
        return timer >= PERIOD;
    }

    /** Makes the next vault due now (Hollow: it learns that you keep off). */
    void due() {
        timer = PERIOD;
    }

    static boolean inRange(FoundryKeeperEntity keeper, LivingEntity target) {
        double d = Math.hypot(target.getX() - keeper.getX(), target.getZ() - keeper.getZ());
        return d >= MIN_RANGE && d <= MAX_RANGE && target.onGround() && Math.abs(target.getY() - keeper.getY()) < 3.0
                && keeper.hasLineOfSight(target);
    }

    private boolean inRange(LivingEntity target) {
        return inRange(keeper, target);
    }

    /**
     * Turns on {@code target} and crouches to vault at where it stands, unless the Keeper is busy, staggered or off
     * the floor, the arc or the landing is blocked or outside its hall, or the attack director has no room for the tell.
     */
    boolean start(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        if (busy(now) || keeper.windingUp() || keeper.revealing() || keeper.heat().stands() || !keeper.onGround()
                || !inRange(target)) {
            return false;
        }
        Vec3 home = keeper.position();
        Vec3 mark = target.position();
        float was = keeper.yBodyRot;
        float yaw = (float) (Mth.atan2(mark.z - home.z, mark.x - home.x) * Mth.RAD_TO_DEG) - 90.0F;
        keeper.setYBodyRot(yaw); // the tongs' landing below is read off this facing
        Vec3 tongs = keeper.parts().boneAt(CLIP, LANDS, "left_tongs");
        Vec3 ahead = tongs != null ? new Vec3(tongs.x - home.x, 0.0, tongs.z - home.z)
                : Vec3.directionFromRotation(0.0F, yaw).scale(REACH);
        Leap leap = new Leap(home, new Vec3(mark.x - ahead.x, mark.y, mark.z - ahead.z), LANDS - TAKEOFF, RISE);
        if (!arena.within(leap.to(), LEASH_MARGIN) || blocked(level, leap)
                || !keeper.director().admit(target.getUUID(), now, LANDS)) {
            keeper.setYBodyRot(was);
            return false;
        }
        keeper.setYRot(yaw);
        keeper.setYHeadRot(yaw);
        timer = 0;
        startedAt = now;
        strike = mark;
        keeper.cue(FoundryKeeperEntity.VAULT_CUE);
        keeper.playSound(SoundEvents.CHAIN_PLACE, 2.5F, 0.5F); // the tongs bite the floor for the push
        keeper.windup(TAKEOFF, () -> takeOff(leap));
        keeper.windup(LANDS, new GroundMark(mark, RADIUS, FoundryKeeperEntity.FX.get("mark")), () -> land(level));
        keeper.windup(LENGTH, () -> {}); // it stays bent over its tongs until the clip ends
        return true;
    }

    /** Whether its body meets a block anywhere on the arc, or finds no floor at its end. */
    private boolean blocked(ServerLevel level, Leap leap) {
        AABB body = keeper.getBoundingBox();
        Vec3 home = keeper.position();
        for (int t = 1; t <= leap.ticks(); t++) {
            if (!level.noCollision(keeper, body.move(leap.at(t).subtract(home)))) return true;
        }
        return level.noCollision(keeper, body.move(leap.to().subtract(home)).move(0.0, -0.5, 0.0));
    }

    private void takeOff(Leap planned) {
        if (keeper.heat().stands()) { // quenched in the crouch: it stays down
            strike = null;
            return;
        }
        arc = new Leap(keeper.position(), planned.to(), planned.ticks(), planned.rise());
        flown = 0;
        if (keeper.level() instanceof ServerLevel level) {
            level.sendParticles(FoundryKeeperEntity.FX.get("soot"), keeper.getX(), keeper.getY() + 0.2, keeper.getZ(),
                    12, 0.8, 0.1, 0.8, 0.02);
        }
    }

    /** Server, first thing each tick: carries it along its arc while it is in the air, whatever else it is doing. */
    void fly() {
        if (arc == null) return;
        arc.carry(keeper, ++flown);
        if (flown >= arc.ticks()) touchDown();
    }

    /** Back on the world's physics: landed, killed in the air, or loaded mid-vault (the arc is not saved). */
    void touchDown() {
        arc = null;
        Leap.release(keeper);
    }

    /** The tongs come down: sparks round the ring, and unless it was quenched in the air, everyone in it is hit. */
    private void land(ServerLevel level) {
        Vec3 at = strike;
        strike = null;
        if (at == null) return;
        touchDown();
        int points = 24;
        for (int i = 0; i < points; i++) {
            double a = i * Mth.TWO_PI / points;
            level.sendParticles(FoundryKeeperEntity.FX.get("spark"), at.x + Math.cos(a) * RADIUS, at.y + 0.15,
                    at.z + Math.sin(a) * RADIUS, 1, 0.05, 0.05, 0.05, 0.05);
        }
        level.sendParticles(FoundryKeeperEntity.FX.get("spatter"), at.x, at.y + 0.3, at.z, 12, 1.0, 0.1, 1.0, 0.08);
        BossSound.play(level, at, "entity.foundry_keeper.vault_land", 2.5F, 0.6F);
        BossImpact.shake(level, at, 24.0, 0.6F, 14);
        if (keeper.heat().stands()) return; // quenched in the air: it comes down, but strikes nobody
        boolean struck = false;
        AABB blow = new AABB(at, at).inflate(RADIUS, 2.5, RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, blow, e -> e != keeper && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                && Mth.square(e.getX() - at.x) + Mth.square(e.getZ() - at.z) <= RADIUS * RADIUS)) {
            if (e.hurt(BossDamage.blow(keeper, "foundry_keeper_vault"), DAMAGE)) {
                Vec3 out = new Vec3(e.getX() - at.x, 0.0, e.getZ() - at.z);
                Vec3 push = (out.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, keeper.getYRot()) : out.normalize())
                        .scale(SHOVE);
                e.push(push.x, LIFT, push.z);
                e.hurtMarked = true;
                keeper.struck(e);
                BossImpact.hitStop(keeper, e, 4);
                struck = true;
            }
        }
        if (!struck) BossImpact.hitStop(keeper, null, 3);
    }
}
