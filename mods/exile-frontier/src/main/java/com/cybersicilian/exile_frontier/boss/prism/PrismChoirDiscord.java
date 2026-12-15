package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Dissonant's Discord (docs/bosses/19-prism-choir.md § Resonance modes; #3199): at {@link #AT} of its health the
 * bare heart splits into three shards, rose, mint and sky, each holding a third of what is left. They turn round
 * where the heart hung at radius {@link #RADIUS}, once in {@link #ORBIT} ticks. The eight rim mirrors are glazed in
 * the same three tints, repeating round the ring. A Lighthouse beam a glazed pane returns bends home to the shard of
 * its tint and lights it: a lit shard takes blows whole for {@link #LIT_TICKS} ticks, an unlit one a fifth.
 *
 * <p>The Choir stays one body with one bar: its health is the three shards' together. A blow lands on a lit shard if
 * one is lit (the one with most left), else on the shard nearest whoever struck. A blow never carries over: what it
 * has past its shard's last is lost, and the shard goes dark for good. The shards and the glaze are drawn as tinted
 * light until they have their own look (the {@code split} clip parts the heart's model three ways).
 */
final class PrismChoirDiscord {
    static final float AT = 0.15F, LIT = 1.0F, UNLIT = 0.20F;
    static final int SHARDS = 3, LIT_TICKS = 100, ORBIT = 400, SPLIT_TICKS = 40;
    static final double RADIUS = 3.0;
    /** Rose, mint and sky: bells 0, 3 and 4's tints. */
    static final int[] TINTS = {PrismBelfry.TINTS[0], PrismBelfry.TINTS[3], PrismBelfry.TINTS[4]};

    private final PrismChoirEntity choir;
    private final PrismBelfry belfry;
    private boolean split;
    private final float[] pool = new float[SHARDS];
    private final int[] lit = new int[SHARDS];
    private long began;
    private int aim = -1;

    PrismChoirDiscord(PrismChoirEntity choir, PrismBelfry belfry) {
        this.choir = choir;
        this.belfry = belfry;
    }

    boolean split() {
        return split;
    }

    /** The heart parts: each shard takes a third of the health it has. */
    void start(ServerLevel level) {
        if (split) return;
        split = true;
        began = level.getGameTime();
        float third = choir.getHealth() / SHARDS;
        for (int i = 0; i < SHARDS; i++) {
            pool[i] = third;
            lit[i] = 0;
        }
    }

    // ---- the rules, as plain numbers ----

    /** The tint a rim mirror is glazed in: rose, mint, sky, repeating round the ring. */
    static int glaze(int rimIndex) {
        return Math.floorMod(rimIndex, SHARDS);
    }

    /** How far round its turn a shard is, in radians, {@code age} ticks after the split. */
    static double turn(int shard, long age) {
        return Math.PI * 2.0 * (Math.floorMod(age, (long) ORBIT) / (double) ORBIT + shard / (double) SHARDS);
    }

    /**
     * The shard a blow lands on: a lit one that still holds health (the one with most left); with none lit, the one
     * still holding health nearest {@code from} (the first such, with no place to measure from); -1 when all are spent.
     */
    static int target(float[] pool, int[] lit, Vec3[] at, @Nullable Vec3 from) {
        int best = -1;
        for (int i = 0; i < pool.length; i++) {
            if (pool[i] > 0.0F && lit[i] > 0 && (best < 0 || pool[i] > pool[best])) best = i;
        }
        if (best >= 0) return best;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < pool.length; i++) {
            if (pool[i] <= 0.0F) continue;
            double d = from == null ? i : at[i].distanceToSqr(from);
            if (d < least) {
                least = d;
                best = i;
            }
        }
        return best;
    }

    /** What a shard takes of a blow. */
    static float scale(boolean lit) {
        return lit ? LIT : UNLIT;
    }

    /**
     * Takes {@code took} from shard {@code shard}'s pool; gives what the blow had past the shard's last, which the
     * Choir is given back (a blow never carries over).
     */
    static float settle(float[] pool, int shard, float took) {
        float over = Math.max(0.0F, took - pool[shard]);
        pool[shard] = Math.max(0.0F, pool[shard] - took);
        return over;
    }

    // ---- the fight ----

    Vec3 shardAt(int shard, long now) {
        double a = turn(shard, now - began);
        return choir.position().add(Math.cos(a) * RADIUS, 1.0, Math.sin(a) * RADIUS);
    }

    private Vec3[] places(long now) {
        Vec3[] at = new Vec3[SHARDS];
        for (int i = 0; i < SHARDS; i++) at[i] = shardAt(i, now);
        return at;
    }

    /** A blow is about to land from {@code from}: picks its shard and gives the share it takes. */
    float aim(@Nullable Vec3 from) {
        aim = target(pool, lit, places(choir.level().getGameTime()), from);
        return aim < 0 ? LIT : scale(lit[aim] > 0);
    }

    /** The blow took {@code took} of the Choir's health: its shard pays, and goes dark when it has no more. */
    void took(ServerLevel level, float took) {
        if (aim < 0 || took <= 0.0F) return;
        int shard = aim;
        aim = -1;
        float over = settle(pool, shard, took);
        if (pool[shard] > 0.0F) return;
        lit[shard] = 0;
        Vec3 at = shardAt(shard, level.getGameTime());
        level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_SHARD), at.x, at.y, at.z, 40, 0.5, 0.5, 0.5, 0.15);
        BossSound.play(level, at, PrismChoirRig.S_SHATTER, 3.0F, 1.5F);
        if (over > 0.0F && choir.isAlive() && left() > 0.0F) choir.setHealth(choir.getHealth() + over);
    }

    private float left() {
        float sum = 0.0F;
        for (float p : pool) sum += p;
        return sum;
    }

    /** A Lighthouse beam came home off {@code pane}: a glazed rim pane lights its shard. True when it did. */
    boolean light(ServerLevel level, BlockPos pane) {
        int i = belfry.rim().indexOf(pane);
        if (!split || i < 0) return false;
        int shard = glaze(i);
        if (pool[shard] <= 0.0F) return false;
        lit[shard] = LIT_TICKS;
        Vec3 from = belfry.pane(pane), to = shardAt(shard, level.getGameTime());
        DustParticleOptions dust = dust(TINTS[shard], 1.6F);
        int n = (int) Math.ceil(from.distanceTo(to) * 2.0);
        for (int k = 0; k <= n; k++) {
            Vec3 p = from.lerp(to, k / (double) Math.max(1, n));
            level.sendParticles(dust, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        BossSound.play(level, to, PrismChoirRig.S_SHARD_LIT, 3.0F, 1.0F + 0.15F * shard);
        return true;
    }

    void tick(ServerLevel level) {
        if (!split) return;
        long now = level.getGameTime();
        // Health gained or lost outside a blow (a heal, the group's scaling): the shards keep their shares of it.
        float sum = left(), health = choir.getHealth();
        if (sum > 0.0F && Math.abs(sum - health) > 0.5F) {
            for (int i = 0; i < SHARDS; i++) pool[i] *= health / sum;
        }
        for (int i = 0; i < SHARDS; i++) {
            if (lit[i] > 0) lit[i]--;
            if (pool[i] <= 0.0F || now % 2 != 0) continue;
            Vec3 at = shardAt(i, now);
            level.sendParticles(dust(TINTS[i], lit[i] > 0 ? 2.4F : 1.2F), at.x, at.y, at.z, lit[i] > 0 ? 6 : 3, 0.25, 0.35, 0.25, 0.0);
            if (lit[i] > 0) level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_GLINT), at.x, at.y, at.z, 1, 0.3, 0.3, 0.3, 0.02);
        }
        if (now % 10 != 0) return;
        for (int i = 0; i < belfry.rim().size(); i++) {
            Vec3 pane = belfry.pane(belfry.rim().get(i));
            level.sendParticles(dust(TINTS[glaze(i)], 1.0F), pane.x, pane.y, pane.z, 4, 0.35, 0.45, 0.35, 0.0);
        }
    }

    private static DustParticleOptions dust(int tint, float size) {
        return new DustParticleOptions(new Vector3f((tint >> 16 & 255) / 255.0F, (tint >> 8 & 255) / 255.0F,
                (tint & 255) / 255.0F), size);
    }

    void save(CompoundTag tag) {
        tag.putBoolean("Discord", split);
        if (!split) return;
        tag.putLong("DiscordBegan", began);
        for (int i = 0; i < SHARDS; i++) tag.putFloat("DiscordShard" + i, pool[i]);
    }

    void load(CompoundTag tag) {
        split = tag.getBoolean("Discord");
        if (!split) return;
        began = tag.getLong("DiscordBegan");
        for (int i = 0; i < SHARDS; i++) pool[i] = tag.getFloat("DiscordShard" + i);
    }
}
