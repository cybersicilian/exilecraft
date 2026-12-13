package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity.Blow;
import com.cybersicilian.exile_frontier.boss.wyrm.WyrmRig.Act;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Crucible Wyrm's later blows (docs/bosses/17-crucible-wyrm.md § Phase 2 and § Phase 3; #3145), the ones that need
 * nothing of the arena's sinking forges:
 * <ul>
 *   <li><b>Blown Bubble</b> (phases 2 and 3): the head surfaces, jaw shut, crest flaring (30); a {@link WyrmBubble}
 *   floats at one player, two at once in phase 3. 20%.</li>
 *   <li><b>Kiln Breath</b> (phase 3): jaw opens, the air shimmers (30); a 60° cone of radiant heat 14 long for 40 ticks,
 *   8% a second. Anything solid between the mouth and you (a shell slab, a slag rock) shades you.</li>
 *   <li><b>Beach Lunge</b> (phase 3): a 3-wide lane 12 long blisters up from the shallows (40); the head slides up it
 *   (35%) and lies beached {@link #BEACHED} ticks.</li>
 * </ul>
 */
final class WyrmLateBlows {
    static final float BREATH = 0.27F, LUNGE = 1.17F;
    static final int BLOW_TELL = 30, BREATH_TELL = 30, BREATH_TICKS = 40, LUNGE_TELL = 40, LUNGE_RUN = 15, BEACHED = 60;
    static final double CONE_HALF = 30.0, CONE_LONG = 14.0, LANE_HALF = 1.5, LANE_LONG = 12.0;

    private final CrucibleWyrmEntity wyrm;
    private int breathing, beached;
    private @Nullable Leap lunge;
    private int lungeTick;
    private final Set<UUID> lungeHit = new HashSet<>();
    private Vec3 laneFrom = Vec3.ZERO, laneTo = Vec3.ZERO;

    WyrmLateBlows(CrucibleWyrmEntity wyrm) {
        this.wyrm = wyrm;
    }

    private long now() {
        return wyrm.level().getGameTime();
    }

    boolean busy() {
        return breathing > 0 || lunge != null;
    }

    boolean lunging() {
        return lunge != null;
    }

    boolean beached() {
        return beached > 0;
    }

    Vec3 mouth() {
        return wyrm.position().add(wyrm.forward().scale(2.5)).add(0.0, 3.0, 0.0);
    }

    // ---- the Blown Bubble ----

    boolean bubble(ServerLevel level, LivingEntity target) {
        if (!wyrm.director().admit(target.getUUID(), now(), BLOW_TELL)) return false;
        wyrm.face(target.position());
        wyrm.act(Act.BLOW);
        WyrmRig.sound(level, wyrm.position(), "blow_tell", 3.0F, 1.0F);
        int count = wyrm.phase() >= 3 ? 2 : 1;
        wyrm.windUp(BLOW_TELL, null, () -> {
            List<Player> players = wyrm.players(48.0);
            for (int i = 0; i < count; i++) {
                Player aim = i == 0 && target instanceof Player p ? p : players.isEmpty() ? null : players.get(i % players.size());
                if (aim != null) WyrmBubble.blow(level, wyrm, mouth(), aim);
            }
        });
        return true;
    }

    // ---- the Kiln Breath ----

    boolean breath(ServerLevel level, LivingEntity target) {
        if (!wyrm.director().admit(target.getUUID(), now(), BREATH_TELL + BREATH_TICKS)) return false;
        wyrm.face(target.position());
        wyrm.act(Act.KILN_BREATH);
        WyrmRig.sound(level, wyrm.position(), "breath_tell", 3.0F, 1.0F);
        wyrm.windUp(BREATH_TELL, null, () -> breathing = BREATH_TICKS);
        return true;
    }

    private void tickBreath(ServerLevel level) {
        breathing--;
        Vec3 from = mouth(), fwd = wyrm.forward();
        if (breathing % 2 == 0) {
            for (int i = 0; i < 6; i++) {
                double turn = Math.toRadians((wyrm.getRandom().nextDouble() * 2.0 - 1.0) * CONE_HALF);
                Vec3 dir = fwd.yRot((float) turn);
                Vec3 at = from.add(dir.scale(wyrm.getRandom().nextDouble() * CONE_LONG));
                level.sendParticles(WyrmRig.fx(WyrmRig.P_EMBER), at.x, at.y - 1.5, at.z, 1, 0.2, 0.3, 0.2, 0.02);
            }
        }
        if (breathing % 20 != 0) return;
        for (Player p : wyrm.players(CONE_LONG + 4.0)) {
            Vec3 eye = p.getEyePosition();
            Vec3 off = eye.subtract(from).multiply(1.0, 0.0, 1.0);
            double d = off.length();
            if (d > CONE_LONG || d < 1.0E-3) continue;
            double cos = (off.x * fwd.x + off.z * fwd.z) / d;
            if (cos < Math.cos(Math.toRadians(CONE_HALF))) continue;
            if (level.clip(new ClipContext(from, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, wyrm))
                    .getType() == HitResult.Type.BLOCK) continue; // shaded behind a slab or a rock
            wyrm.strike(p, Blow.BREATH, BREATH, 0.0);
        }
    }

    // ---- the Beach Lunge ----

    boolean lunge(ServerLevel level, LivingEntity target) {
        if (!wyrm.director().admit(target.getUUID(), now(), LUNGE_TELL + LUNGE_RUN)) return false;
        Vec3 in = target.position().subtract(wyrm.position()).multiply(1.0, 0.0, 1.0);
        Vec3 dir = in.lengthSqr() < 1.0E-4 ? wyrm.forward() : in.normalize();
        laneFrom = wyrm.position();
        laneTo = laneFrom.add(dir.scale(LANE_LONG));
        wyrm.face(laneTo);
        wyrm.act(Act.BEACH_LUNGE);
        WyrmRig.sound(level, laneFrom, "lunge_tell", 3.0F, 1.0F);
        wyrm.windUp(LUNGE_TELL, new GroundLane(laneFrom, laneTo, LANE_HALF, WyrmRig.KILN), () -> {
            lunge = new Leap(laneFrom, laneTo, LUNGE_RUN, 0.5);
            lungeTick = 0;
            lungeHit.clear();
        });
        return true;
    }

    private void tickLunge(ServerLevel level) {
        Leap l = lunge;
        if (l == null) return;
        l.carry(wyrm, ++lungeTick);
        Vec3 fwd = l.to().subtract(l.from()).multiply(1.0, 0.0, 1.0).normalize();
        for (Player p : wyrm.players(LANE_LONG + 4.0)) {
            if (WyrmAttacks.inStrip(p.position(), l.from(), fwd, LANE_LONG, LANE_HALF) && lungeHit.add(p.getUUID())) {
                wyrm.strike(p, Blow.LUNGE, LUNGE, 0.5);
            }
        }
        if (lungeTick < l.ticks()) return;
        Leap.release(wyrm);
        lunge = null;
        BossImpact.shake(level, wyrm.position(), 20.0, 0.5F, 12);
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), wyrm.getX(), wyrm.getY() + 0.5, wyrm.getZ(), 40, 2.5, 0.4, 2.5, 0.25);
        wyrm.windUp(BEACHED, null, () -> {}); // beached, its lugs lit: board it from the Strand
        beached = BEACHED;
        wyrm.ride().open(level, BEACHED, false);
    }

    void tickHazards(ServerLevel level) {
        if (breathing > 0) tickBreath(level);
        if (lunge != null) tickLunge(level);
        if (beached > 0) beached--;
    }

    void cancel() {
        if (lunge != null) Leap.release(wyrm);
        lunge = null;
        breathing = 0;
        beached = 0;
    }
}
