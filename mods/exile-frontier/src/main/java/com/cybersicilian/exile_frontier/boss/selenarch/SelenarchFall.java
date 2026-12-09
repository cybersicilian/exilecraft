package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchRig.Act;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Selenarch's falls and the Return (docs/bosses/26-selenarch.md § The fall and the return). Whatever moved it, a
 * fall of {@link #DROP} blocks or more below where it left its footing (or below where a leap of its own meant to
 * land) breaks exactly one plate, deals the fall's damage ({@link #PER_BLOCK} of its health a block, credited to
 * whoever pushed it last), and stuns it {@link #STUN} ticks on its side. Then the Return: it climbs back over the
 * Lip, or leaps from the crater floor in one vast arc, its landing on the Shelf marked {@link #RETURN_TELL} ticks
 * ahead. In Zenith every Return is the leap, and it lands twice.
 *
 * <p>The Hollow counter: after two falls over the same third of the Lip it braces facing that edge, and its skids
 * there turn parallel to it ({@link #bracedAt}).
 */
final class SelenarchFall {
    /** The least drop that counts as a fall. */
    static final double DROP = 12.0;
    /** Below its takeoff by this much, not on a leap of its own, it is falling (its clip, its groan). */
    static final double FALLING_AT = 4.0;
    static final int STUN = 40, RETURN_TELL = 60, RETURN_FLIGHT = 30, CLIMB = 80, BOUNCE = 24;
    /** The fall's damage: this share of its health per block fallen. */
    static final float PER_BLOCK = 0.0035F;
    static final double RETURN_RADIUS = 5.0, RETURN_RISE = 10.0, BOUNCE_REACH = 8.0, BOUNCE_RISE = 4.0,
            CLIMB_RISE = 3.0;
    /** The chance a Return outside Zenith is the leap rather than the climb. */
    static final float LEAP_CHANCE = 0.6F;
    /** Falls over one third of the Lip before Hollow braces it there. */
    static final int HOLLOW_FALLS = 2;
    /** Whose push a fall is credited to: one within this many ticks of it. */
    private static final int CREDIT = 200;

    private final SelenarchEntity ram;
    private boolean aloft, falling, down;
    /** The height a fall counts from, and where it left its footing. */
    private double from;
    private Vec3 leftAt = Vec3.ZERO;
    private final int[] sides = new int[3];
    private @Nullable GroundMark returnMark;
    private long returnLandsAt = Long.MIN_VALUE;

    SelenarchFall(SelenarchEntity ram) {
        this.ram = ram;
    }

    /** Down after a fall: stunned, or making the Return. It starts nothing else meanwhile. */
    boolean down() {
        return down;
    }

    /** In a fall: off its footing, not on a leap of its own, and well below where it left. */
    boolean falling() {
        return falling;
    }

    /** The last Return's landing mark, and the game tick it lands on. */
    @Nullable GroundMark returnMark() {
        return returnMark;
    }

    long returnLandsAt() {
        return returnLandsAt;
    }

    /** A leap of its own set off: a fall counts from where it means to land. */
    void planned(Vec3 landing) {
        aloft = true;
        from = landing.y;
        leftAt = ram.position();
    }

    /** Server, every tick after it moves: watches it leave its footing and come down. */
    void tick(ServerLevel level) {
        boolean air = ram.flying() || !ram.onGround();
        if (air && !aloft) {
            aloft = true;
            from = ram.getY();
            leftAt = ram.position();
        } else if (air) {
            if (!falling && !ram.flying() && from - ram.getY() >= FALLING_AT) {
                falling = true;
                SelenarchRig.sound(level, ram.position(), SelenarchRig.S_FALL, 4.0F, 1.0F);
            }
        } else if (aloft) {
            aloft = false;
            falling = false;
            double drop = from - ram.getY();
            if (drop >= DROP) fell(level, drop);
        }
    }

    /** It came down {@code drop} blocks below its footing: one plate breaks, it takes the fall, and lies stunned. */
    private void fell(ServerLevel level, double drop) {
        for (String plate : SelenarchRig.PLATES) {
            if (!ram.parts().broken(plate)) {
                ram.parts().shatter(plate, false);
                break;
            }
        }
        sides[side(leftAt)]++;
        ram.invulnerableTime = 0; // a blow just before the fall doesn't swallow it
        ram.hurt(source(level), (float) (ram.getMaxHealth() * PER_BLOCK * drop));
        if (!ram.isAlive()) return;
        ram.charge().stop();
        ram.getNavigation().stop();
        ram.act(Act.FALLEN);
        SelenarchRig.sound(level, ram.position(), SelenarchRig.S_LAND, 5.0F, 0.6F);
        BossImpact.shake(level, ram.position(), 48.0, 0.9F, 30);
        level.sendParticles(SelenarchRig.fx(SelenarchRig.P_REGOLITH), ram.getX(), ram.getY() + 0.5, ram.getZ(),
                80, 4.0, 0.5, 4.0, 0.15);
        down = true;
        boolean leap = ram.phase() >= 4 || ram.getRandom().nextFloat() < LEAP_CHANCE;
        ram.windUp(STUN, null, () -> beginReturn(level, leap));
    }

    /** The fall's damage, with whoever pushed it last as its cause (no line through its parts: nothing direct). */
    private DamageSource source(ServerLevel level) {
        UUID by = ram.heft().lastPusher(CREDIT);
        Entity pusher = by == null ? null : level.getEntity(by);
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(DamageTypes.FALL), null, pusher);
    }

    /**
     * The Return: the leap, its landing on the Shelf marked {@link #RETURN_TELL} ticks ahead (by its target if one
     * stands on the Shelf, else the centre), or the climb back over the Lip. In Zenith the leap bounces once more.
     */
    void beginReturn(ServerLevel level, boolean leap) {
        down = true;
        LivingEntity target = ram.getTarget();
        Vec3 land = ram.shelfSpot(target == null ? null : target.position(), RETURN_RADIUS + 1.0);
        ram.face(land);
        ram.act(Act.RETURN_WINDUP);
        if (!leap) {
            Vec3 lip = ram.shelfSpot(ram.position(), 3.0);
            ram.fly(new Leap(ram.position(), lip, CLIMB, CLIMB_RISE), this::returned);
            return;
        }
        returnMark = new GroundMark(land, RETURN_RADIUS, SelenarchRig.DUST);
        returnLandsAt = level.getGameTime() + RETURN_TELL;
        Vec3 bounce = ram.phase() >= 4 ? bounceFrom(land, target) : null;
        ram.windUp(RETURN_TELL, returnMark, () -> {});
        if (bounce != null) {
            ram.windUp(RETURN_TELL + BOUNCE, new GroundMark(bounce, RETURN_RADIUS, SelenarchRig.DUST), () -> {});
        }
        ram.windUp(RETURN_TELL - RETURN_FLIGHT, null, () -> ram.fly(
                new Leap(ram.position(), land, RETURN_FLIGHT, RETURN_RISE + Math.max(0.0, land.y - ram.getY()) * 0.2),
                () -> {
                    ram.attacks().slam(level, ram.position(), RETURN_RADIUS, SelenarchAttacks.BOUND, true);
                    if (bounce == null) {
                        returned();
                    } else {
                        ram.fly(new Leap(ram.position(), bounce, BOUNCE, BOUNCE_RISE), () -> {
                            ram.attacks().slam(level, ram.position(), RETURN_RADIUS, SelenarchAttacks.BOUND, true);
                            returned();
                        });
                    }
                }));
    }

    /** Where Zenith's bounce comes down: {@link #BOUNCE_REACH} on toward its target, on the Shelf. */
    private Vec3 bounceFrom(Vec3 land, @Nullable LivingEntity target) {
        Vec3 toward = target == null ? ram.centre().subtract(land) : target.position().subtract(land);
        Vec3 flat = new Vec3(toward.x, 0.0, toward.z);
        Vec3 dir = flat.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
        return ram.shelfSpot(land.add(dir.scale(BOUNCE_REACH)), RETURN_RADIUS + 1.0);
    }

    /**
     * Back on the Shelf: the broken plate's fragments scatter as cover (the Wane on), in Zenith the first broken plate
     * grows back, and the fight goes on.
     */
    private void returned() {
        down = false;
        if (ram.phase() >= 4) ram.regrowPlate();
        if (ram.phase() >= 2 && ram.level() instanceof ServerLevel level) ram.attacks().shed(level, ram.position());
    }

    // ---- the Hollow counter ----

    /** Which third of the Lip {@code at} lies over, by its bearing from the Shelf's centre. */
    int side(Vec3 at) {
        Vec3 c = ram.centre();
        double bearing = Math.toDegrees(Math.atan2(at.z - c.z, at.x - c.x));
        return Mth.clamp((int) Math.floor(Mth.positiveModulo(bearing, 360.0) / 120.0), 0, 2);
    }

    /** Hollow: whether it braces over the edge at {@code at}, having fallen there twice: its skid there turns along it. */
    boolean bracedAt(Vec3 at) {
        return ram.getServer() != null && Resonance.hollow(ram.getServer()) && sides[side(at)] >= HOLLOW_FALLS;
    }

    void save(CompoundTag tag) {
        tag.putIntArray("SelenarchFalls", sides.clone());
    }

    void load(CompoundTag tag) {
        int[] saved = tag.getIntArray("SelenarchFalls");
        for (int i = 0; i < Math.min(saved.length, sides.length); i++) sides[i] = saved[i];
    }
}
