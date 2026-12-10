package com.cybersicilian.exile_frontier.boss.hollowstar;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Draw, always on (docs/bosses/20-hollow-star.md, "The Draw" and "Arena rule", #3102): every player in the
 * arena is pulled toward the Star, 0.03 blocks a tick in phase 1, 0.04 in phase 2, 0.05 in phase 3, doubled for a laden
 * player, halved by Tensium boots, four times outside the arena box; the Inhale's 0.16 and the Last Star's 0.10
 * stand in when they run. Touching the shell does 15% and pushes you out 6. Falling 20 below the field, the Underdraw
 * lifts you back to the Landing for 15% and the star you carried.
 */
final class HollowDraw {
    static final double P1 = 0.03, P2 = 0.04, P3 = 0.05, INHALE = 0.16, INHALE_LADEN = 0.20, LAST = 0.10;
    static final float SHELL = 0.15F, SHELL_INHALE = 0.25F, UNDERDRAW = 0.15F;
    static final int UNDER = 20;

    private final HollowStarEntity star;
    private int inhaleLeft;

    HollowDraw(HollowStarEntity star) {
        this.star = star;
    }

    /** The Inhale: for {@code ticks} the Draw is the Inhale's. */
    void inhale(int ticks) {
        inhaleLeft = Math.max(inhaleLeft, ticks);
    }

    boolean inhaling() {
        return inhaleLeft > 0;
    }

    void tick(ServerLevel level, List<Player> players) {
        if (inhaleLeft > 0) inhaleLeft--;
        Vec3 c = star.phase() >= 3 ? star.heart() : star.centre();
        boolean last = star.hoard().lastOut();
        for (Player p : players) {
            if (p.getY() < star.floorY() - UNDER) {
                underdraw(level, p);
                continue;
            }
            boolean laden = star.hoard().laden(p);
            double pull = inhaleLeft > 0 ? (laden ? INHALE_LADEN : INHALE)
                    : last ? LAST : (star.phase() >= 3 ? P3 : star.phase() == 2 ? P2 : P1) * (laden ? 2.0 : 1.0);
            if (tensium(p)) pull *= 0.5;
            if (!star.inArena(p.position())) pull *= 4.0;
            Vec3 to = c.subtract(p.position());
            Vec3 dir = p.onGround() ? new Vec3(to.x, 0.0, to.z).normalize() : to.normalize();
            p.push(dir.x * pull, dir.y * pull, dir.z * pull);
            p.hurtMarked = true;
            if (star.phase() < 3 && star.shellBox().inflate(0.3).intersects(p.getBoundingBox())) {
                star.strikes().shell(level, p, inhaleLeft > 0 ? SHELL_INHALE : SHELL, c, inhaleLeft > 0 ? 8.0 : 6.0);
            }
        }
        if (star.tickCount % 3 == 0) motes(level, c, players);
    }

    /** Loose dust streaming in: its speed shows the pull. */
    private void motes(ServerLevel level, Vec3 c, List<Player> players) {
        double speed = inhaleLeft > 0 ? 0.6 : 0.2;
        for (Player p : players) {
            Vec3 at = p.position().add(star.getRandom().nextGaussian() * 4, 1 + star.getRandom().nextDouble() * 2,
                    star.getRandom().nextGaussian() * 4);
            Vec3 d = c.subtract(at).normalize();
            level.sendParticles(HollowStarRig.fx(HollowStarRig.P_MOTE), at.x, at.y, at.z, 0, d.x, d.y, d.z, speed);
        }
    }

    /** Fell through: lifted back to the Landing, 15% and the star they carried. */
    private void underdraw(ServerLevel level, Player p) {
        star.hoard().dropFrom(p);
        Vec3 home = star.landing();
        p.teleportTo(home.x, home.y + 1.0, home.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
        star.strikes().hit(level, p, UNDERDRAW, "underdraw");
    }

    /** Tensium (spring steel) boots halve the Draw on their wearer. */
    private static boolean tensium(Player p) {
        return BuiltInRegistries.ITEM.getKey(p.getItemBySlot(EquipmentSlot.FEET).getItem()).getPath().contains("tensium");
    }
}
