package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Gale Orrery's lightning, every bolt of it fair (Ian, 2026-12-03: a fair fight; nothing hits from the sky
 * without a tell). A bolt lands only where a ring was marked on the ground ({@link GroundMark}, in its gilt tell) after
 * the storm glass gathered it: it is drawn as real lightning but does nothing of vanilla's (no fire, no three-block
 * splash), and strikes only whoever stands in its ring ({@link #bolt}). Two calls of it:
 * <ul>
 *   <li><b>The storm walk</b> (phase two on, while its glass holds): its answer to whoever stands far back. Three
 *   rings are marked at once in a line from under it out to them, and the bolts walk down the line one after another,
 *   the last on where they stood: step off the line.</li>
 *   <li><b>Called lightning</b> (Dissonant, its third phase): every so often a ring under one player, gathering while
 *   the Orrery goes on with its moves ({@link #tick}).</li>
 * </ul>
 * The loose storm out of its broken glass marks and strikes through {@link #mark} and {@link #bolt} too. Server side.
 */
final class OrreryStorm {
    /** The Orrery's own particles (boss_particles/gale_orrery.json). */
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    /** How far from its mark's middle a bolt strikes. */
    static final double RADIUS = 1.75;
    /** The storm walk: ticks from the call to its first bolt (the glass cracks, 1.5 s), between its bolts, its last. */
    static final int WALK_FIRST = GaleOrreryEntity.STRIKE_TELEGRAPH_TICKS;
    private static final int WALK_STEP = 6;
    private static final int WALK_MARKS = 3;
    static final int WALK_LAST = WALK_FIRST + WALK_STEP * (WALK_MARKS - 1);
    /** Nearer than this it has other answers. */
    static final double WALK_RANGE = 7.0;
    private static final float SHARE = 0.9F;
    /** Dissonant: ticks between called strikes. */
    private static final int CALLED_EVERY = 45;

    private final GaleOrreryEntity orrery;
    private int calledTimer;
    /** Called bolts marked and gathering. */
    private final List<Called> called = new ArrayList<>();

    /** A called bolt: where it lands and ticks until it does. */
    private static final class Called {
        final Vec3 at;
        int ticks;

        Called(Vec3 at, int ticks) {
            this.at = at;
            this.ticks = ticks;
        }
    }

    OrreryStorm(GaleOrreryEntity orrery) {
        this.orrery = orrery;
    }

    /** The ring a bolt is marked by, gathering to its edge as the bolt comes. */
    static GroundMark mark(Vec3 at) {
        return new GroundMark(at, RADIUS, FX.get("tell"));
    }

    /**
     * A bolt on {@code at}'s ring: real lightning drawn, its starburst on the ground, and a strike of {@code share} of
     * the Orrery's attack on everyone standing in the ring. Never fire, and nobody outside the ring.
     */
    static void bolt(GaleOrreryEntity orrery, ServerLevel level, Vec3 at, float share) {
        flash(level, at);
        float damage = (float) orrery.getAttributeValue(Attributes.ATTACK_DAMAGE) * share;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(at, at).inflate(RADIUS, 0.0, RADIUS).expandTowards(0.0, 3.0, 0.0).move(0.0, -1.0, 0.0),
                orrery::canStrike)) {
            if (Mth.square(e.getX() - at.x) + Mth.square(e.getZ() - at.z) > RADIUS * RADIUS) continue;
            if (e.hurt(BossDamage.blow(orrery, "gale_orrery_bolt"), damage)) {
                orrery.drewBlood(e);
                level.sendParticles(FX.get("static"), e.getX(), e.getY() + 1.0, e.getZ(), 12, 0.3, 0.5, 0.3, 0.2);
            }
        }
        BossImpact.shake(level, at, 12.0, 0.3F, 8);
    }

    /** Lightning drawn on {@code at} with nothing of vanilla's: no fire, no hit. Its starburst and static on the ground. */
    static void flash(ServerLevel level, Vec3 at) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.setVisualOnly(true);
            bolt.moveTo(at.x, at.y, at.z);
            level.addFreshEntity(bolt);
        }
        level.sendParticles(FX.get("flash"), at.x, at.y + 0.1, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(FX.get("static"), at.x, at.y + 0.3, at.z, 16, 0.6, 0.2, 0.6, 0.25);
    }

    /** The storm walk on {@code target}: three rings in a line out to them, bolts walking down it. */
    boolean walk(ServerLevel level, LivingEntity target) {
        if (orrery.revealing() || orrery.parts().broken(GaleOrreryEntity.GLASS)) return false;
        Vec3 ground = orrery.course().ground();
        Vec3 run = new Vec3(target.getX() - ground.x, 0.0, target.getZ() - ground.z);
        if (run.length() < WALK_RANGE - 1.0) return false;
        if (!orrery.director().admit(target.getUUID(), level.getGameTime(), WALK_FIRST)) return false;
        orrery.turnTo(target.position());
        orrery.cue(GaleOrreryEntity.LIGHTNING_CUE);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE,
                2.0F, 1.6F);
        for (int i = 0; i < WALK_MARKS; i++) {
            double k = (i + 1) / (double) WALK_MARKS;
            Vec3 at = i == WALK_MARKS - 1 ? target.position() : onGround(level, ground.add(run.scale(k)), target.getY());
            orrery.windup(WALK_FIRST + WALK_STEP * i, mark(at), () -> {
                if (!orrery.parts().broken(GaleOrreryEntity.GLASS)) bolt(orrery, level, at, SHARE);
            });
        }
        return true;
    }

    /** Dissonant, its third phase: every so often it marks a ring under one player and brings lightning down on it. */
    void called(ServerLevel level) {
        if (orrery.parts().broken(GaleOrreryEntity.GLASS) || ++calledTimer < CALLED_EVERY) return;
        calledTimer = 0;
        List<Player> players = orrery.playersInReach();
        if (players.isEmpty()) return;
        Player p = players.get(orrery.getRandom().nextInt(players.size()));
        int tell = GaleOrreryEntity.STRIKE_TELEGRAPH_TICKS;
        if (!orrery.director().admit(p.getUUID(), level.getGameTime(), tell)) return;
        Vec3 at = p.position();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2.0F, 1.6F);
        called.add(new Called(at, tell));
    }

    /** Server, each tick of the fight: the called bolts' rings gather, and each lands on its ring (glass whole). */
    void tick(ServerLevel level) {
        for (Iterator<Called> it = called.iterator(); it.hasNext(); ) {
            Called c = it.next();
            if (--c.ticks <= 0) {
                it.remove();
                if (!orrery.parts().broken(GaleOrreryEntity.GLASS)) bolt(orrery, level, c.at, 1.0F);
            } else if (c.ticks % 3 == 0) {
                mark(c.at).draw(level, 1.0 - c.ticks / (double) GaleOrreryEntity.STRIKE_TELEGRAPH_TICKS);
            }
        }
    }

    /** Cut off (its death): the bolts still gathering never land. */
    void stop() {
        called.clear();
    }

    /** {@code at} set down on the ground, or at {@code fallback}'s height where the ground is far off (a peak's edge). */
    private static Vec3 onGround(ServerLevel level, Vec3 at, double fallback) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x), Mth.floor(at.z));
        return new Vec3(at.x, Math.abs(y - fallback) <= 4.0 ? y : fallback, at.z);
    }
}
