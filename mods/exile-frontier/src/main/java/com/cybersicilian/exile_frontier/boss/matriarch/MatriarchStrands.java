package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Act;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the Splinter Matriarch does with her strands themselves (docs/bosses/03-splinter-matriarch.md § Phase one), each
 * a fair blow through her wind-up, asked of the attack director like her others ({@link MatriarchAttacks} starts them):
 * <ul>
 *   <li><b>Pluck</b> (on her web, both phases): she hooks the standing strand whose shadow passes nearest her target.
 *   For {@link #PLUCK_TELL} ticks it glows from her end outward, a sheet of glittering dust falls under it and its note
 *   bends up; then shards rain down its whole shadow, {@link #PLUCK_HALF}×2 blocks wide, on floor and terraces. Step
 *   off the dust line; anything over you (a terrace, a ridge's overhang) takes the rain instead. Fewer strands, fewer
 *   lines to pluck.</li>
 *   <li><b>Restring</b> (on her web, phase one, fewer than {@link #RESTRING_UNDER} strands standing, {@link #RESTRINGS}
 *   tries a fight): her spinnerets aim at a wall point that sparkles for {@link #RESTRING_TELL} ticks, then a new strand
 *   fires across the widest gap in her web with two fresh pegs. {@link #RESTRING_FAIL} of her health dealt in the
 *   window fails it: the line snaps at her spinnerets. A failed try is spent all the same.</li>
 * </ul>
 */
final class MatriarchStrands {
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    /** The pluck: its tell (the clip releases at 1.5 s), half its width, its damage (25% of an on-band player's health). */
    static final int PLUCK_TELL = 30;
    static final double PLUCK_HALF = 1.5;
    static final float PLUCK_DAMAGE = 7.0F;
    /** She plucks only a strand whose shadow passes this near her target, flat. */
    private static final double PLUCK_REACH = 8.0;
    /** The restring: its tell (the clip fires at 2.04 s), under how many strands she tries it, how often, and what fails it. */
    static final int RESTRING_TELL = 40, RESTRING_UNDER = 4, RESTRINGS = 2;
    static final float RESTRING_FAIL = 0.05F;

    private final SplinterMatriarchEntity her;

    MatriarchStrands(SplinterMatriarchEntity her) {
        this.her = her;
    }

    // ---- the pluck ----

    /** Plucks the strand nearest over {@code target}, when one is near enough and the director lets it. */
    boolean pluck(LivingEntity target, long now) {
        if (!(her.level() instanceof ServerLevel level)) return false;
        MatriarchWeb web = her.web();
        int best = -1;
        double nearest = PLUCK_REACH;
        for (int i = 0; i < web.size(); i++) {
            if (!web.whole(i)) continue;
            double d = flat(target.position(), web.strand(i));
            if (d < nearest) {
                nearest = d;
                best = i;
            }
        }
        if (best < 0 || !her.director().admit(target.getUUID(), now, PLUCK_TELL)) return false;
        int i = best;
        MatriarchWeb.Strand s = web.strand(i);
        List<Vec3> shadow = shadow(level, s);
        double from = s.nearest(her.grip());
        her.act(Act.PLUCK);
        level.playSound(null, her.getX(), her.getY(), her.getZ(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.HOSTILE, 3.0F, 0.8F);
        GroundTell curtain = (l, progress) -> {
            double reach = progress * s.length();
            for (double d = 0; d <= s.length(); d += 0.75) { // the strand lights from her end outward
                if (Math.abs(d - from) > reach) continue;
                Vec3 p = s.at(d);
                l.sendParticles(FX.get("glint"), p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
                if (((int) (d / 0.75)) % 2 == 0) l.sendParticles(FX.get("glitter"), p.x, p.y - 0.3, p.z, 0, 0.0, -1.0, 0.0, 0.25);
            }
            for (Vec3 p : shadow) l.sendParticles(FX.get("glitter"), p.x, p.y + 0.1, p.z, 1, PLUCK_HALF * 0.4, 0.0, PLUCK_HALF * 0.4, 0.0);
            if (Math.round(progress * 10) % 3 == 0) { // the strand's note bends up
                Vec3 mid = s.at(from);
                l.playSound(null, mid.x, mid.y, mid.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 3.0F,
                        (float) (0.7 + 0.8 * progress));
            }
        };
        her.windUp(PLUCK_TELL, curtain, () -> {
            if (her.mode() == Mode.RIDE && web.whole(i)) rain(level, s, shadow);
        });
        return true;
    }

    /** Shards rain down the strand's shadow: everyone on the top floor under it, within its width, is struck. */
    private void rain(ServerLevel level, MatriarchWeb.Strand s, List<Vec3> shadow) {
        AABB span = new AABB(s.low, s.high).minmax(new AABB(s.knot, s.knot)).inflate(PLUCK_HALF + 1.0, 24.0, PLUCK_HALF + 1.0);
        for (Player p : level.getEntitiesOfClass(Player.class, span, p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            if (flat(p.position(), s) > PLUCK_HALF + p.getBbWidth() / 2) continue;
            Vec3 over = s.at(s.nearest(p.position()));
            if (p.getY() > over.y) continue;
            BlockPos floor = ShardRidgeBlock.floor(level, new Vec3(p.getX(), over.y, p.getZ()));
            if (floor != null && p.getY() < floor.getY() - 0.5) continue; // something over them takes the rain
            p.hurt(BossDamage.blow(her, "splinter_matriarch_pluck"), PLUCK_DAMAGE);
        }
        for (Vec3 p : shadow) {
            level.sendParticles(FX.get("shard"), p.x, p.y + 2.5, p.z, 3, PLUCK_HALF * 0.5, 1.0, PLUCK_HALF * 0.5, 0.05);
        }
        Vec3 mid = s.at(s.length() / 2);
        level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 3.0F, 1.4F);
    }

    /** The floor under the strand, a point a block. */
    private static List<Vec3> shadow(ServerLevel level, MatriarchWeb.Strand s) {
        List<Vec3> out = new ArrayList<>();
        for (double d = 0; d <= s.length(); d += 1.0) {
            Vec3 p = s.at(d);
            BlockPos floor = ShardRidgeBlock.floor(level, p);
            if (floor != null) out.add(new Vec3(p.x, floor.getY(), p.z));
        }
        return out;
    }

    /** How far {@code p} lies from the strand's shadow, flat (low end round the knot to the high). */
    private static double flat(Vec3 p, MatriarchWeb.Strand s) {
        Vec3 at = new Vec3(p.x, 0, p.z);
        Vec3 low = new Vec3(s.low.x, 0, s.low.z), knot = new Vec3(s.knot.x, 0, s.knot.z), high = new Vec3(s.high.x, 0, s.high.z);
        return Math.min(SplinterEntity.distance(at, low, knot), SplinterEntity.distance(at, knot, high));
    }

    // ---- the restring ----

    /** Restrings a strand across her web's widest gap, when it has thinned and she has tries left. */
    boolean restring(long now) {
        MatriarchWeb web = her.web();
        if (her.phase() >= 2 || web.standing() >= RESTRING_UNDER || web.restrung() >= RESTRINGS
                || !(her.level() instanceof ServerLevel level)) {
            return false;
        }
        MatriarchWeb.Planned plan = web.gap(level);
        if (plan == null || !her.director().admit(null, now, RESTRING_TELL)) return false;
        web.tried();
        float before = her.getHealth();
        Vec3 wall = plan.low().at(), far = plan.high().at();
        her.face(wall);
        her.act(Act.RESTRING);
        level.playSound(null, wall.x, wall.y, wall.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3.0F, 1.0F);
        GroundTell sparkle = (l, progress) -> {
            int count = 2 + (int) (progress * 8);
            l.sendParticles(FX.get("glint"), wall.x, wall.y, wall.z, count, 0.3, 0.3, 0.3, 0.02);
            l.sendParticles(FX.get("glint"), far.x, far.y, far.z, count / 2, 0.3, 0.3, 0.3, 0.02);
        };
        her.windUp(RESTRING_TELL, sparkle, () -> {
            if (her.mode() != Mode.RIDE) return;
            if (before - her.getHealth() >= her.getMaxHealth() * RESTRING_FAIL) { // hurt enough in the window: the line fails
                Vec3 at = her.position().add(0, her.getBbHeight() * 0.5, 0);
                level.sendParticles(FX.get("silk"), at.x, at.y, at.z, 16, 0.4, 0.4, 0.4, 0.05);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIPWIRE_DETACH, SoundSource.HOSTILE, 3.0F, 1.4F);
                return;
            }
            MatriarchWeb.Strand s = web.strand(web.restring(level, plan, her));
            MatriarchRider.dust(level, s, FX.get("glint"), 1);
            level.playSound(null, wall.x, wall.y, wall.z, SoundEvents.TRIPWIRE_ATTACH, SoundSource.HOSTILE, 3.0F, 0.7F);
        });
        return true;
    }
}
