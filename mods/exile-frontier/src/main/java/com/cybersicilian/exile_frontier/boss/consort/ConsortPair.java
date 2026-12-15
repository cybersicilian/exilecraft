package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.boss.consort.ConsortRig.Act;
import com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity.Blow;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Dissonant's phase three, the Pair (docs/bosses/12-gleam-consort.md § Resonance modes; #3147, not compiled): at a
 * quarter health the Consort tears along its cross crack, {@link #SPLIT} ticks untouchable with every tell faded, into
 * two half-size Consorts on one health pool. The first keeps the fight (its bar, its phases, its drops); the second,
 * its <em>twin</em>, is the same body with no health of its own: every blow on it lands on the first.
 * <ul>
 *   <li><b>The tether</b>: a line of starlight between them, one to two blocks up. The pair stands either side of
 *   the bed, {@link #OUT} out, and turns {@link #TURN}° a tick (a tenth of a block a tick at that reach: slower than
 *   walking). Crossing the line is 10%, once each {@link #AGAIN} ticks. It never reaches past them.</li>
 *   <li><b>Guarded swallow</b>: while the first is burdened the twin circles <em>it</em>, so the tether swings across
 *   the cradle's front. A blow on the twin worth 2% of the pool makes it flinch and drop the tether for
 *   {@link #DROPPED} ticks.</li>
 *   <li><b>Crossfire fans</b> and the pair's second plunge are the twin's ({@link ConsortAttacks}).</li>
 * </ul>
 */
final class ConsortPair {
    static final int SPLIT = 100, DROPPED = 60, AGAIN = 20;
    static final double OUT = 8.0, TURN = 0.75, GLIDE = 0.3;
    static final float TETHER = 0.29F, FLINCH = 0.02F, HALF = 0.5F;

    private final GleamConsortEntity consort;
    /** The other half: the twin's id on the first, the first's id on the twin. */
    private @Nullable UUID other;
    private boolean twin;
    private int split, dropped;
    private double angle;
    private final Map<UUID, Long> crossed = new HashMap<>();

    ConsortPair(GleamConsortEntity consort) {
        this.consort = consort;
    }

    /** True on the second half: no pool, no bar, no phases, no drops. */
    boolean twin() {
        return twin;
    }

    /** In the split's scene: untouchable. */
    boolean splitting() {
        return split > 0;
    }

    boolean paired() {
        return other != null;
    }

    /** The other half, alive and loaded, or null. */
    @Nullable GleamConsortEntity other(ServerLevel level) {
        Entity e = other == null ? null : level.getEntity(other);
        return e instanceof GleamConsortEntity c && c.isAlive() ? c : null;
    }

    /** The first's phase beat: the tear begins. */
    void begin(ServerLevel level) {
        split = SPLIT;
        consort.act(Act.SPLIT);
        ConsortRig.sound(level, consort.position(), "split", 4.0F, 1.0F);
    }

    /** Server, every tick, on either half. True while it holds the body (the split's scene). */
    boolean tick(ServerLevel level) {
        if (dropped > 0) dropped--;
        if (twin) return false;
        if (split > 0) {
            if (--split == 0) tear(level);
            else if (split % 4 == 0) {
                Vec3 c = consort.position().add(0.0, consort.getBbHeight() * 0.6, 0.0);
                level.sendParticles(ConsortRig.fx(ConsortRig.P_GLINT), c.x, c.y, c.z, 8, 0.2, 1.6, 0.2, 0.05);
            }
            return true;
        }
        GleamConsortEntity half = other(level);
        if (half == null) return false;
        angle += Math.toRadians(TURN);
        tether(level, half);
        return false;
    }

    private void tear(ServerLevel level) {
        GleamConsortEntity half = FrontierRegistries.GLEAM_CONSORT.get().create(level);
        if (half == null) return;
        Vec3 bed = consort.bed();
        angle = Math.atan2(consort.getZ() - bed.z, consort.getX() - bed.x);
        half.pair().twin = true;
        half.pair().other = consort.getUUID();
        half.setCentre(consort.arena().centre());
        half.moveTo(consort.getX(), consort.getY(), consort.getZ(), consort.getYRot() + 180.0F, 0.0F);
        half.setPersistenceRequired();
        half.asTwin();
        halve(consort);
        halve(half);
        level.addFreshEntity(half);
        other = half.getUUID();
        ConsortRig.sound(level, consort.position(), ConsortRig.S_CHIME_LOCK, 3.0F, 0.7F);
    }

    static void halve(GleamConsortEntity body) {
        var scale = body.getAttribute(Attributes.SCALE);
        if (scale != null) scale.setBaseValue(HALF);
        body.refreshDimensions();
    }

    /** Where this half stands on the pair's turn: either side of the bed, or the twin round the burdened first. */
    @Nullable Vec3 post(ServerLevel level) {
        GleamConsortEntity half = other(level);
        if (half == null) return null;
        GleamConsortEntity first = twin ? half : consort;
        double a = first.pair().angle + (twin ? Math.PI : 0.0);
        Vec3 bed = consort.bed();
        if (twin && first.swallow().burdened()) {
            return first.position().add(Math.cos(a) * OUT, 0.0, Math.sin(a) * OUT);
        }
        if (!twin && consort.swallow().burdened()) return null; // burdened, it stays where it gulped
        return new Vec3(bed.x + Math.cos(a) * OUT, bed.y, bed.z + Math.sin(a) * OUT);
    }

    /** Glides to its post between blows. */
    void keepPost(ServerLevel level) {
        Vec3 post = post(level);
        if (post == null) return;
        Vec3 to = post.subtract(consort.position()).multiply(1.0, 0.0, 1.0);
        if (to.length() > GLIDE) to = to.normalize().scale(GLIDE);
        consort.setPos(consort.getX() + to.x, consort.getY(), consort.getZ() + to.z);
        GleamConsortEntity half = other(level);
        if (half != null && consort.getTarget() == null) consort.face(half.position());
    }

    /** A blow on the twin worth {@link #FLINCH} of the pool: it flinches and drops the tether. */
    void flinch(ServerLevel level, float amount) {
        if (amount < consort.getMaxHealth() * FLINCH) return;
        consort.act(Act.STAGGER);
        GleamConsortEntity first = other(level);
        if (first != null) first.pair().dropped = DROPPED;
        dropped = DROPPED;
        ConsortRig.sound(level, consort.position(), "tether_drop", 2.0F, 1.0F);
    }

    private void tether(ServerLevel level, GleamConsortEntity half) {
        if (dropped > 0 || consort.veiled() || half.pair().dropped > 0) return;
        Vec3 a = consort.position(), b = half.position();
        Vec3 line = b.subtract(a).multiply(1.0, 0.0, 1.0);
        double length = line.length();
        if (length < 1.0) return;
        Vec3 dir = line.scale(1.0 / length);
        if (consort.tickCount % 2 == 0) {
            for (double d = 1.5; d <= length - 1.5; d += 0.6) {
                Vec3 p = a.add(dir.scale(d));
                level.sendParticles(ConsortRig.fx(ConsortRig.P_STAR), p.x, a.y + 1.5, p.z, 1, 0.0, 0.25, 0.0, 0.0);
            }
        }
        if (consort.tickCount % 40 == 0) ConsortRig.sound(level, a.add(dir.scale(length / 2.0)), "tether", 1.5F, 1.0F);
        long now = level.getGameTime();
        for (Player p : consort.players(GleamConsortEntity.PRESENT)) {
            Vec3 to = new Vec3(p.getX() - a.x, 0.0, p.getZ() - a.z);
            double along = to.dot(dir), side = Math.abs(to.x * -dir.z + to.z * dir.x);
            if (along < 1.0 || along > length - 1.0 || side > 0.5 + p.getBbWidth() / 2.0) continue;
            if (p.getY() > a.y + 2.0 || p.getY() + p.getBbHeight() < a.y + 1.0) continue;
            if (now - crossed.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) < AGAIN) continue;
            if (consort.strike(p, Blow.TOUCH, TETHER, 0.0)) crossed.put(p.getUUID(), now);
        }
    }

    /** The first is gone (dead, reset): its twin goes with it. */
    void end(ServerLevel level) {
        GleamConsortEntity half = other(level);
        other = null;
        split = 0;
        crossed.clear();
        if (half != null && !twin) half.discard();
    }

    void save(CompoundTag tag) {
        if (other != null) tag.putUUID("ConsortOther", other);
        tag.putBoolean("ConsortTwin", twin);
        tag.putInt("ConsortSplit", split);
        tag.putDouble("ConsortTurn", angle);
    }

    void load(CompoundTag tag) {
        other = tag.hasUUID("ConsortOther") ? tag.getUUID("ConsortOther") : null;
        twin = tag.getBoolean("ConsortTwin");
        split = tag.getInt("ConsortSplit");
        angle = tag.getDouble("ConsortTurn");
        if (twin || other != null) halve(consort);
    }
}
