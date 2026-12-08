package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRig.Act;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Drink, at 50% (docs/bosses/02-ooze-regent.md § The memorable moment): the scene under the island.
 * <ol>
 *   <li><b>Down</b> ({@link OozeRig#DRINK_TICKS}): it lets out everyone inside unhurt and pours itself down into the
 *   ground where it stands.</li>
 *   <li><b>Beneath</b> ({@link #BENEATH}): gone from sight and reach, the ground heaves; {@link #UPWELLS} Upwells,
 *   {@link #UPWELL_EVERY} apart, one under every player each time: the spot bubbles for {@link #UPWELL_TELL}, then a
 *   geyser throws whoever is on it {@link #UPWELL_RISE} blocks up ({@link #UPWELL}), with no fall damage.</li>
 *   <li><b>Up</b> ({@link #UP_TELL}): a patch at the group's middle bubbles and darkens, then it bursts up through it
 *   ({@link #ERUPT}) and phase two begins.</li>
 * </ol>
 * The island keeps the marks ({@link OozeTerrain}, #2650): as it goes down the pool drains a layer every
 * {@link OozeTerrain#DRAIN_EVERY} ticks into a pit floored with film, and it bursts up out of a 5 x 5 x 3 crater; both
 * are put back when the fight ends.
 */
final class OozeDrink {
    static final int BENEATH = 140, UPWELLS = 3, UPWELL_EVERY = 40, UPWELL_TELL = 40, UP_TELL = 40;
    static final float UPWELL = 0.6F, ERUPT = 1.2F;
    static final double UPWELL_RADIUS = 1.2, UPWELL_RISE = 4.0, PATCH = 2.5;

    private final OozeRegentEntity regent;
    private int t = -1;
    private final List<Vec3> wells = new ArrayList<>();
    private Vec3 patch = Vec3.ZERO;

    OozeDrink(OozeRegentEntity regent) {
        this.regent = regent;
    }

    boolean running() {
        return t >= 0;
    }

    /** True while it is gone under the island: unseen, untouchable. */
    boolean beneath() {
        return t >= OozeRig.DRINK_TICKS && t < OozeRig.DRINK_TICKS + BENEATH + UP_TELL;
    }

    void start(ServerLevel level) {
        t = 0;
        regent.inside().release(level);
        regent.act(Act.DRINK);
        OozeRig.sound(level, regent.position(), "drink", 2.0F, 0.5F);
    }

    void tick(ServerLevel level) {
        if (t < 0) return;
        int down = OozeRig.DRINK_TICKS, up = down + BENEATH;
        int every = OozeTerrain.DRAIN_EVERY;
        if (t > 0 && t <= down && t % every == 0) regent.terrain().drain(level, t / every - 1); // the pool, top first
        if (t == down) regent.setBeneath(true);
        if (t >= down && t < up) {
            int into = t - down;
            if (into % UPWELL_EVERY == 0 && into / UPWELL_EVERY < UPWELLS) {
                wells.clear();
                for (Player p : regent.players(OozeRegentEntity.PRESENT)) wells.add(p.position());
                OozeRig.sound(level, regent.position(), "gurgle", 2.0F, 0.6F);
            }
            for (Vec3 w : wells) {
                new GroundMark(w, UPWELL_RADIUS, OozeRig.SHADOW).draw(level, (into % UPWELL_EVERY) / (double) UPWELL_TELL);
                level.sendParticles(OozeRig.fx(OozeRig.P_BUBBLE), w.x, w.y + 0.2, w.z, 2, 0.5, 0.1, 0.5, 0.02);
            }
            if (into % UPWELL_EVERY == UPWELL_TELL - 1) geysers(level);
            if (t % 10 == 0) BossImpact.shake(level, regent.position(), 30.0, 0.2F, 10);
        }
        if (t == up) {
            patch = middle();
            OozeRig.sound(level, patch, "gurgle", 2.5F, 0.4F);
        }
        if (t >= up && t < up + UP_TELL) {
            new GroundMark(patch, PATCH, OozeRig.SHADOW).draw(level, (t - up) / (double) UP_TELL);
            level.sendParticles(OozeRig.fx(OozeRig.P_BUBBLE), patch.x, patch.y + 0.2, patch.z, 4, 1.2, 0.1, 1.2, 0.02);
        }
        if (t == up + UP_TELL) {
            erupt(level);
            t = -1;
            return;
        }
        t++;
    }

    private void geysers(ServerLevel level) {
        for (Vec3 w : wells) {
            for (Player p : regent.players(OozeRegentEntity.PRESENT)) {
                if (p.position().distanceTo(w) > UPWELL_RADIUS + 0.3) continue;
                if (regent.strike(p, UPWELL, Vec3.ZERO, 0.0)) {
                    p.setDeltaMovement(p.getDeltaMovement().x, Math.sqrt(2.0 * 0.08 * UPWELL_RISE) + 0.1, p.getDeltaMovement().z);
                    p.hurtMarked = true;
                    p.resetFallDistance();
                }
            }
            level.sendParticles(OozeRig.fx(OozeRig.P_SPRAY), w.x, w.y + 1.5, w.z, 30, 0.4, 1.5, 0.4, 0.15);
            OozeRig.sound(level, w, "geyser", 1.5F, 0.8F);
        }
    }

    private void erupt(ServerLevel level) {
        regent.setBeneath(false);
        Vec3 at = regent.inArena(patch, 0.0);
        regent.setPos(at.x, at.y, at.z);
        regent.act(Act.ERUPT);
        for (Player p : regent.players(OozeRegentEntity.PRESENT)) {
            Vec3 off = p.position().subtract(at);
            if (Math.abs(off.x) <= PATCH && Math.abs(off.z) <= PATCH && Math.abs(off.y) < 3.0) {
                regent.strike(p, ERUPT, off, 0.5);
            }
        }
        level.sendParticles(OozeRig.fx(OozeRig.P_CLOD), at.x, at.y + 0.5, at.z, 40, 2.0, 0.6, 2.0, 0.2);
        regent.terrain().crater(level, at);
        BossImpact.shake(level, at, 30.0, 0.7F, 16);
        regent.cycle().restart();
    }

    /** The group's middle, or where it went down when nobody is near. */
    private Vec3 middle() {
        List<Player> all = regent.players(OozeRegentEntity.PRESENT);
        if (all.isEmpty()) return regent.position();
        Vec3 c = Vec3.ZERO;
        for (Player p : all) c = c.add(p.position());
        return c.scale(1.0 / all.size());
    }
}
