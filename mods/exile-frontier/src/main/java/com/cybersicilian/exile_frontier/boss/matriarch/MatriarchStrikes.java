package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Act;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Splinter Matriarch's strikes from wall, floor and web (Ian, 2026-12-03: "a jump attack, be able to lay eggs …
 * and shoot venom and webs"), each a fair blow through her wind-up, its tell its clip, asked of the shared attack
 * director like her volley and bites ({@link MatriarchAttacks} starts them):
 * <ul>
 *   <li><b>Pounce</b> (wall or floor, her target 4 to 14 blocks off and in sight): she crouches 22 ticks while a ring
 *   3 blocks across marks the ground under her target; then she springs, lands in it and bites everyone in it, and
 *   stays down 40 ticks, the melee window.</li>
 *   <li><b>Spit</b> (wall or floor): her head rears and her fangs flare for 21 ticks, then a glob of venom arcs at her
 *   target. Sidestep it; it stings and leaves a poison puddle ({@link MatriarchGlob}).</li>
 *   <li><b>Web</b> (wall or floor): her abdomen curls under for 21 ticks, then a wad of web arcs at her target and lies in
 *   a patch that slows (Slowness II, never a root).</li>
 *   <li><b>Lay</b> (anywhere): her abdomen dips for 20 ticks and drops an {@link EggSac}; it hatches three
 *   splinterlings 100 ticks later unless popped first. Two sacs at most, six splinterlings alive at most.</li>
 * </ul>
 */
final class MatriarchStrikes {
    /** Her own particles (boss_particles/splinter_matriarch.json). */
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    /** Tells, each to its clip's impact frame: the pounce springs at 1.1 s, the spit and the web leave at 1.05 s. */
    static final int POUNCE_TELL = 22, SPIT_TELL = 21, WEB_TELL = 21, LAY_TELL = 20;
    /** The pounce: its ring's radius, reach, damage (about 25% of an on-band player's health) and shove. */
    static final double POUNCE_RING = 1.5, POUNCE_MIN = 4.0, POUNCE_MAX = 14.0;
    static final float POUNCE_DAMAGE = 7.0F;
    private static final double POUNCE_SHOVE = 1.0;
    /** Ticks she stays down after a pounce lands: the melee window. */
    static final int POUNCE_DOWN = 40;
    /** The fewest ticks between two of the same strike. */
    private static final int POUNCE_AGAIN = 140, SPIT_AGAIN = 90, WEB_AGAIN = 120, LAY_AGAIN = 400;
    /** Her brood: splinterlings a sac hatches, sacs at once, and splinterlings alive at once. */
    static final int BROOD = 3, SACS = 2, BROOD_CAP = 6;
    /** Globs cross the ground this fast, blocks a tick. */
    private static final double VENOM_SPEED = 1.0, WEB_SPEED = 0.8;

    private final SplinterMatriarchEntity her;
    private final MatriarchWalls walls;
    private long pounceAt, spitAt, webAt, layAt;
    /** The pounce in flight, and how far along it is. */
    private @Nullable Leap leap;
    private int leapTick;

    MatriarchStrikes(SplinterMatriarchEntity her, MatriarchWalls walls) {
        this.her = her;
        this.walls = walls;
    }

    /** Clinging to a wall or ceiling: pounce, spit, web or lay, whichever is due and admitted first. */
    boolean fromWall(LivingEntity target, long now) {
        return first(now, () -> pounce(target, now), () -> spit(target, now), () -> web(target, now), () -> lay(now));
    }

    /** On the floor, with nothing in bite reach: pounce, spit, web or lay. */
    boolean fromFloor(LivingEntity target, long now) {
        return first(now, () -> pounce(target, now), () -> spit(target, now), () -> web(target, now), () -> lay(now));
    }

    /**
     * Hanging under her web: only lay. Her stances have their own moves (Ian, 2026-12-03, "split by stance"): on the
     * web she volleys, plucks and drop-bites ({@link MatriarchAttacks}); pounce, spit and web are for the walls and
     * floor, so which strands a group leaves standing decides which of her moves it faces.
     */
    boolean fromWeb(LivingEntity target, long now) {
        return brood(now);
    }

    /** Lays an egg sac when one is due: her one strike on the web, and in phase two. */
    boolean brood(long now) {
        return lay(now);
    }

    /** Tries the strikes in a random order and starts the first that is due. */
    private boolean first(long now, BooleanSupplier... strikes) {
        List<BooleanSupplier> order = new ArrayList<>(List.of(strikes));
        for (int i = order.size() - 1; i > 0; i--) Collections.swap(order, i, her.getRandom().nextInt(i + 1));
        for (BooleanSupplier strike : order) {
            if (strike.getAsBoolean()) return true;
        }
        return false;
    }

    private boolean admit(@Nullable LivingEntity target, long now, int tell) {
        return her.director().admit(target == null ? null : target.getUUID(), now, tell);
    }

    // ---- the pounce ----

    private boolean pounce(LivingEntity target, long now) {
        double d = her.distanceTo(target);
        if (now < pounceAt || d < POUNCE_MIN || d > POUNCE_MAX || !target.onGround() || !her.hasLineOfSight(target)
                || !admit(target, now, POUNCE_TELL)) {
            return false;
        }
        pounceAt = now + POUNCE_AGAIN;
        Vec3 ring = target.position();
        aim(ring);
        her.act(Act.POUNCE);
        tell(SoundEvents.SPIDER_AMBIENT, 0.5F);
        her.windUp(POUNCE_TELL, new GroundMark(ring, POUNCE_RING, FX.get("glitter")), () -> {
            Mode from = her.mode();
            if (from != Mode.WALL && from != Mode.FLOOR) return; // knocked off or Dropped during the crouch
            walls.letGo();
            leap = Leap.hop(her.position(), ring);
            leapTick = 0;
            her.enter(Mode.LEAP);
        });
        return true;
    }

    /** A tick in the air: along her arc, and down into her ring at its end. LEAP until she lands, then FLOOR. */
    Mode leaping(ServerLevel level) {
        if (leap == null) return Mode.FLOOR;
        leap.carry(her, ++leapTick);
        if (leapTick < leap.ticks()) return Mode.LEAP;
        Leap.release(her);
        Vec3 ring = leap.to();
        leap = null;
        her.act(Act.LAND);
        her.stayDown(POUNCE_DOWN);
        bite(level, ring);
        return Mode.FLOOR;
    }

    /** Everyone in the ring is bitten and shoved out of it. */
    private void bite(ServerLevel level, Vec3 ring) {
        for (Player p : level.getEntitiesOfClass(Player.class, her.getBoundingBox().inflate(POUNCE_RING + 4.0),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            Vec3 off = p.position().subtract(ring);
            double flat = Math.sqrt(off.x * off.x + off.z * off.z);
            if (flat > POUNCE_RING + p.getBbWidth() / 2 || Math.abs(off.y) > 2.0) continue;
            if (p.hurt(BossDamage.blow(her, "splinter_matriarch_pounce"), POUNCE_DAMAGE)) {
                Vec3 out = flat < 1.0E-3 ? Vec3.directionFromRotation(0.0F, her.getYRot()) : new Vec3(off.x / flat, 0, off.z / flat);
                p.push(out.x * POUNCE_SHOVE * 0.5, 0.3, out.z * POUNCE_SHOVE * 0.5);
                p.hurtMarked = true;
            }
        }
        level.sendParticles(FX.get("sliver"), ring.x, ring.y + 0.3, ring.z, 14, POUNCE_RING * 0.5, 0.1, POUNCE_RING * 0.5, 0.1);
        level.playSound(null, ring.x, ring.y, ring.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 3.0F, 0.6F);
    }

    // ---- venom and web ----

    private boolean spit(LivingEntity target, long now) {
        if (now < spitAt || MatriarchBody.fangless(her) || her.distanceTo(target) < 3.0 || !her.hasLineOfSight(target) || !admit(target, now, SPIT_TELL)) {
            return false;
        }
        spitAt = now + SPIT_AGAIN;
        aim(target.position());
        her.act(Act.SPIT);
        tell(SoundEvents.SPIDER_AMBIENT, 0.6F);
        her.windUp(SPIT_TELL, null, () -> glob(target, "head", false, VENOM_SPEED));
        return true;
    }

    private boolean web(LivingEntity target, long now) {
        if (now < webAt || MatriarchBody.dry(her) || her.distanceTo(target) < 3.0 || !her.hasLineOfSight(target) || !admit(target, now, WEB_TELL)) {
            return false;
        }
        webAt = now + WEB_AGAIN;
        aim(target.position());
        her.act(Act.WEB_SHOT);
        tell(SoundEvents.TRIPWIRE_ATTACH, 0.5F);
        her.windUp(WEB_TELL, null, () -> glob(target, "abdomen", true, WEB_SPEED));
        return true;
    }

    /** Lobs a glob from {@code bone}'s hitbox at where her target stands now. */
    private void glob(LivingEntity target, String bone, boolean web, double speed) {
        if (!(her.level() instanceof ServerLevel level) || !target.isAlive() || her.mode() == Mode.DROPPED) return;
        MatriarchGlob.lob(level, her, from(bone), target.position().add(0.0, 0.2, 0.0), web, speed);
        level.playSound(null, her.getX(), her.getY(), her.getZ(), web ? SoundEvents.WOOL_PLACE : SoundEvents.LLAMA_SPIT,
                SoundSource.HOSTILE, 2.0F, web ? 0.6F : 0.8F);
    }

    // ---- eggs ----

    private boolean lay(long now) {
        if (now < layAt || !(her.level() instanceof ServerLevel level)) return false;
        Vec3 c = her.position();
        if (level.getEntitiesOfClass(EggSac.class, her.getBoundingBox().inflate(32.0)).size() >= SACS
                || EggSac.broodNear(level, c) >= BROOD_CAP || !admit(null, now, LAY_TELL)) {
            return false;
        }
        layAt = now + LAY_AGAIN;
        her.act(Act.LAY);
        tell(SoundEvents.SLIME_SQUISH_SMALL, 0.5F);
        her.windUp(LAY_TELL, null, () -> {
            if (her.mode() == Mode.DROPPED || !(her.level() instanceof ServerLevel l)) return;
            EggSac.lay(l, her, from("abdomen"), BROOD);
        });
        return true;
    }

    // ---- shared ----

    /** Turns her to face {@code at}: on her wall's plane while she clings, else on the ground. */
    private void aim(Vec3 at) {
        if (walls.clinging()) walls.face(at);
        else her.face(at);
    }

    /** The middle of her {@code bone}'s hitbox (it turns with her on a wall), or her middle if it is off. */
    private Vec3 from(String bone) {
        for (BossPartEntity<?> part : her.parts().hitboxes()) {
            if (part.bone().equals(bone)) return part.getBoundingBox().getCenter();
        }
        return Surface.centre(her);
    }

    /** A tell's sound, loud enough to carry from behind (volume 3, as every tell of hers). */
    private void tell(SoundEvent sound, float pitch) {
        her.level().playSound(null, her.getX(), her.getY(), her.getZ(), sound, SoundSource.HOSTILE, 3.0F, pitch);
    }

    /** Back to the floor if she was saved mid-leap: the arc is not kept. */
    void cancel() {
        leap = null;
        Leap.release(her);
    }
}
