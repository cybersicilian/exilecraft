package com.cybersicilian.exile_frontier.boss.aether;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.layer.LayerRegistry;
import com.cybersicilian.exile_frontier.boss.layer.LayerShot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Keeper of Winds (docs/bosses/aether-side-bosses.md § The Keeper of Winds; #734), laid over the tagged breeze.
 * Its verb is riding its blast: it hides on brass perches high under the dome, and its updraft ring, the one ring in
 * the pack you step into, carries you up to it. This class grows the six perches and the aerclouds, hops it from perch
 * to perch, and runs the gust bolt, the updraft, the downburst that clears its perch, phase two's chained updrafts and
 * Cyclone, and the climb to the crown, where the first player to strike it knocks it out of the sky. Vanilla's brain
 * is off: the layer sets where it sits, so it never throws a wind charge of vanilla's.
 */
public final class WindKeeper extends KeeperFight {
    public static final String KIND = "keeper_of_winds";
    static final int[] HEIGHTS = {8, 16, 24};
    static final double PERCH_OUT = 10.0;

    enum State { PERCHED, SHIFT, CROWN, DOWN }

    State state = State.PERCHED;
    /** The perches' middles (the block a player stands on), low to high, two a height. */
    final List<BlockPos> perches = new ArrayList<>();
    final FightBlocks.Laid ledges = built(Blocks.WAXED_CUT_COPPER);
    final FightBlocks.Laid clouds = built(block("aether:cold_aercloud", Blocks.HAY_BLOCK));
    /** Who an updraft is carrying, and where to. */
    private final Map<UUID, Vec3> riders = new HashMap<>();
    private final Map<UUID, Integer> riding = new HashMap<>();
    private final Map<UUID, BlockPos> lastPerch = new HashMap<>();
    private int perch = -1, onPerch, crown = 30;
    private long nextBolt, nextUpdraft, nextHop, nextCyclone;
    private boolean climbed;

    public WindKeeper(UUID boss) {
        super(boss, BossEvent.BossBarColor.WHITE);
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    int order() {
        return 0;
    }

    @Override
    int act() {
        return 6;
    }

    @Override
    float scale() {
        return 2.0F;
    }

    @Override
    boolean ownBrain() {
        return false;
    }

    @Override
    void woke(ServerLevel level, Mob mob, long now) {
        grow(level, fighters(level).size() <= 1);
        // the crown: three blocks under the glass, as high as 30
        crown = 30;
        for (int dy = 10; dy <= 34; dy++) {
            if (!level.getBlockState(centre.above(dy)).isAir()) {
                crown = dy - 4;
                break;
            }
        }
        nextBolt = now + 60;
        nextUpdraft = now + 100;
        nextHop = now + 200;
        nextCyclone = now + 300;
        hop(level, mob, 0);
    }

    /** Six perches (one a height for a lone player) on opposite walls, and four aercloud patches on the floor. */
    private void grow(ServerLevel level, boolean solo) {
        perches.clear();
        for (int h = 0; h < HEIGHTS.length; h++) {
            for (int side = 0; side < (solo ? 1 : 2); side++) {
                double angle = h * Math.PI / 3 + side * Math.PI;
                BlockPos mid = centre.offset((int) Math.round(Math.cos(angle) * PERCH_OUT), HEIGHTS[h], (int) Math.round(Math.sin(angle) * PERCH_OUT));
                perches.add(mid);
                ledge(level, mid);
            }
        }
        Block cloud = block("aether:cold_aercloud", Blocks.HAY_BLOCK);
        for (int i = 0; i < 4; i++) {
            double angle = Math.PI / 4 + i * Math.PI / 2;
            BlockPos mid = centre.offset((int) Math.round(Math.cos(angle) * 6.0), 0, (int) Math.round(Math.sin(angle) * 6.0));
            for (BlockPos p : BlockPos.betweenClosed(mid.offset(-1, 0, -1), mid.offset(1, 0, 1))) build(level, clouds, p.immutable(), cloud.defaultBlockState());
        }
    }

    private void ledge(ServerLevel level, BlockPos mid) {
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-1, 0, -1), mid.offset(1, 0, 1))) {
            build(level, ledges, p.immutable(), Blocks.WAXED_CUT_COPPER.defaultBlockState());
        }
    }

    private Vec3 top(BlockPos perch) {
        return new Vec3(perch.getX() + 0.5, perch.getY() + 1.0, perch.getZ() + 0.5);
    }

    private void hop(ServerLevel level, Mob mob, int to) {
        if (perches.isEmpty()) return;
        perch = Math.floorMod(to, perches.size());
        Vec3 at = top(perches.get(perch));
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1.0, at.z, 20, 0.8, 0.8, 0.8, 0.02);
        BossSound.play(level, at, "boss.keeper.hop", 2.0F, 1.0F);
        windup(15, null, () -> mob.setPos(at));
        onPerch = 0;
    }

    @Override
    void fight(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        ride(level, in);
        float health = health(mob);
        boolean dissonant = dissonant(level);
        switch (state) {
            case PERCHED -> {
                if (phase == 1 && health <= 0.5F) {
                    state = State.SHIFT;
                    stateTicks = 0;
                    dropBlows();
                    return;
                }
                if (phase == 2 && dissonant && health <= 0.25F) phase = 3;
                if (!climbed && phase >= 2 && health <= (dissonant ? 0.1F : 0.25F)) {
                    climbed = true;
                    state = State.CROWN;
                    stateTicks = 0;
                    dropBlows();
                    BossSound.play(level, mob.position(), "boss.keeper.updraft_chord", 4.0F, 0.8F);
                    return;
                }
                perched(level, mob, now, in);
            }
            case SHIFT -> { // it climbs to a top perch; one of each lower pair folds away, two clouds blow apart
                if (stateTicks == 1) hop(level, mob, perches.size() - 1);
                if (stateTicks >= 60) {
                    for (int i = perches.size() - 3; i >= 0; i -= 2) fold(level, i);
                    int gone = 0;
                    for (BlockPos p : new ArrayList<>(clouds.positions())) {
                        if (gone++ < 18) clouds.undo(level, p);
                    }
                    perch = perches.size() - 1;
                    phase = 2;
                    state = State.PERCHED;
                }
            }
            case CROWN -> crown(level, mob, now, in);
            case DOWN -> { // knocked out of the sky: it lies on the floor at half again the hurt
                glide(mob, home(), 2.0);
                if (stateTicks >= 100) {
                    state = State.PERCHED;
                    hop(level, mob, perches.size() - 1);
                }
            }
        }
    }

    private void fold(ServerLevel level, int index) {
        if (index < 0 || index >= perches.size() || perches.size() <= 3) return;
        BlockPos mid = perches.remove(index);
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-1, 0, -1), mid.offset(1, 0, 1))) ledges.undo(level, p.immutable());
    }

    private void perched(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        if (in.isEmpty() || perch < 0 || perch >= perches.size()) return;
        Vec3 seat = top(perches.get(perch));
        if (!windingUp()) glide(mob, seat, 0.5);
        ServerPlayer near = in.get(level.random.nextInt(in.size()));
        face(mob, near.position());
        // Downburst: a player on its perch for 40 ticks is blown off
        boolean company = false;
        for (ServerPlayer p : in) if (p.distanceToSqr(seat) <= 9.0) company = true;
        onPerch = company ? onPerch + 1 : 0;
        if (onPerch >= 40 && in.size() > 1 && director.admit(null, now, 25)) {
            onPerch = 0;
            BossSound.play(level, seat, "boss.keeper.downburst", 3.0F, 1.0F);
            windup(25, new GroundMark(seat, 2.5, ParticleTypes.CLOUD), () -> {
                for (ServerPlayer p : fighters(level)) {
                    if (p.distanceToSqr(seat) > 12.0) continue;
                    if (strike(mob, p, "keeper_downburst", 0.1F, true)) {
                        p.push((p.getX() - seat.x) * 0.5, -0.4, (p.getZ() - seat.z) * 0.5);
                        p.hurtMarked = true;
                    }
                }
            });
        }
        if (now >= nextBolt && director.admit(near.getUUID(), now, 20)) {
            nextBolt = now + 40;
            int bolts = phase >= 3 ? 3 : phase == 2 ? 2 : 1;
            for (int i = 0; i < bolts; i++) bolt(level, mob, in.get(level.random.nextInt(in.size())), 20 + i * 6);
        }
        if (now >= nextUpdraft && director.admit(null, now, 30)) {
            nextUpdraft = now + 120;
            Vec3 by = near.position().add(level.random.nextDouble() * 6 - 3, 0, level.random.nextDouble() * 6 - 3);
            Vec3 ring = Math.abs(near.getY() - floor()) < 3.0 ? new Vec3(by.x, floor(), by.z) : near.position();
            updraft(level, ring, near.getY() - floor() < 3.0 ? 0 : perch, phase >= 2);
        }
        if (now >= nextHop) {
            nextHop = now + 200;
            hop(level, mob, perch + 1 + level.random.nextInt(Math.max(1, perches.size() - 1)));
        }
        if (phase >= 2 && now >= nextCyclone && director.admit(null, now, 40)) {
            nextCyclone = now + (in.size() >= 8 ? 300 : 400);
            cyclone(level);
        }
    }

    /** A slow, visible bolt that bursts 2.5 blocks wide and throws whoever it catches four blocks. */
    private void bolt(ServerLevel level, Mob mob, ServerPlayer target, int tell) {
        UUID id = target.getUUID();
        windup(tell, null, () -> {
            if (!(level.getEntity(id) instanceof ServerPlayer quarry) || !quarry.isAlive()) return;
            Vec3 from = mob.getEyePosition();
            Vec3 way = quarry.position().add(0, 0.9, 0).subtract(from).normalize().scale(0.6);
            LayerShot.fire(level, LayerRegistry.GUST_BOLT.get(), from, way, 90).reach(0.4).trail(ParticleTypes.CLOUD)
                    .strikes(e -> e instanceof Player p && p.isAlive() && !p.isSpectator(), (shot, hit) -> {})
                    .lands((shot, where) -> {
                        level.sendParticles(ParticleTypes.GUST, where.x, where.y, where.z, 1, 0.0, 0.0, 0.0, 0.0);
                        for (ServerPlayer p : fighters(level)) {
                            if (p.getBoundingBox().distanceToSqr(where) > 2.5 * 2.5 || riders.containsKey(p.getUUID())) continue;
                            if (strike(mob, p, "keeper_gust", 0.1F, true)) shove(p, where, 1.2, level.getGameTime());
                        }
                    });
        });
    }

    /**
     * The updraft: a bright three-block ring that never lands on a player. Whoever stands in it when it bursts is
     * carried up to perch {@code to}; in phase two a second ring lights on that perch and carries on to the next.
     */
    private void updraft(ServerLevel level, Vec3 ring, int to, boolean chain) {
        if (to < 0 || to >= perches.size()) return;
        BlockPos goal = perches.get(to);
        BossSound.play(level, ring, "boss.keeper.updraft_chord", 3.0F, 1.0F);
        windup(30, new GroundMark(ring, 3.0, ParticleTypes.END_ROD), () -> {
            boolean hollow = hollow(level);
            for (ServerPlayer p : fighters(level)) {
                if (p.distanceToSqr(ring) > 9.0 + 2.0) continue;
                riders.put(p.getUUID(), top(goal).add(0, 0.5, 0));
                riding.put(p.getUUID(), 0);
                if (hollow && goal.equals(lastPerch.put(p.getUUID(), goal))) { // twice to the same perch: it shoots the perch
                    windup(25, new GroundMark(top(goal), 2.5, ParticleTypes.CLOUD), () -> {
                        for (ServerPlayer q : fighters(level)) {
                            if (q.distanceToSqr(top(goal)) <= 9.0 && level.getEntity(boss) instanceof Mob m) strike(m, q, "keeper_gust", 0.1F, true);
                        }
                    });
                }
            }
            level.sendParticles(ParticleTypes.GUST, ring.x, ring.y + 0.5, ring.z, 3, 1.0, 0.2, 1.0, 0.0);
            if (chain && to + 2 < perches.size()) windup(40, null, () -> updraft(level, top(goal), to + 2, false));
            if (phase >= 3) windup(100, null, () -> crumble(level, goal));
        });
    }

    /** Dissonant: a perch crumbles after a visit and grows back in 200 ticks. */
    private void crumble(ServerLevel level, BlockPos mid) {
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-1, 0, -1), mid.offset(1, 0, 1))) ledges.undo(level, p.immutable());
        windup(200, null, () -> ledge(level, mid));
    }

    /** Carries each rider toward where their updraft throws them; they are never hurt on the way. */
    private void ride(ServerLevel level, List<ServerPlayer> in) {
        if (riders.isEmpty()) return;
        Iterator<Map.Entry<UUID, Vec3>> it = riders.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Vec3> e = it.next();
            int ticks = riding.merge(e.getKey(), 1, Integer::sum);
            ServerPlayer p = null;
            for (ServerPlayer q : in) if (q.getUUID().equals(e.getKey())) p = q;
            if (p == null || ticks > 50 || p.position().distanceToSqr(e.getValue()) <= 1.5) {
                it.remove();
                riding.remove(e.getKey());
                continue;
            }
            Vec3 way = e.getValue().subtract(p.position()).normalize().scale(0.9);
            p.setDeltaMovement(way);
            p.hurtMarked = true;
            p.resetFallDistance();
            level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 2, 0.2, 0.1, 0.2, 0.0);
        }
    }

    /** Cyclone: 40 ticks of debris round a column at the dome's middle, then it lifts anyone within six blocks. */
    private void cyclone(ServerLevel level) {
        Vec3 foot = home();
        windup(40, new GroundMark(foot, 6.0, ParticleTypes.CLOUD), () -> {
            for (ServerPlayer p : fighters(level)) {
                if (flat(p.position()) > 36.0) continue;
                riders.put(p.getUUID(), new Vec3(foot.x, floor() + 20.0, foot.z));
                riding.put(p.getUUID(), 0);
            }
        });
    }

    /**
     * The climb to the crown: it goes up out of every perch's reach and three updraft rings light in turn, floor to
     * low perch, low to middle, middle to the crown. The first player to strike it there knocks it down.
     */
    private void crown(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        Vec3 high = home().add(0, crown, 0);
        glide(mob, high, 0.6);
        if (in.isEmpty() || perches.isEmpty()) return;
        int beat = stateTicks % 180;
        int low = 0, mid = Math.min(perches.size() - 1, perches.size() / 2);
        if (beat == 1) {
            ServerPlayer p = in.get(level.random.nextInt(in.size()));
            updraft(level, new Vec3(p.getX() + 3.0, floor(), p.getZ()), low, false);
        }
        if (beat == 60) updraft(level, top(perches.get(low)), mid, false);
        if (beat == 120) {
            Vec3 ring = top(perches.get(mid));
            BossSound.play(level, ring, "boss.keeper.updraft_chord", 3.0F, 1.3F);
            windup(30, new GroundMark(ring, 3.0, ParticleTypes.END_ROD), () -> {
                for (ServerPlayer p : fighters(level)) {
                    if (p.distanceToSqr(ring) > 11.0) continue;
                    riders.put(p.getUUID(), high.add(1.5, -1.0, 0));
                    riding.put(p.getUUID(), 0);
                }
            });
        }
        if (now >= nextBolt && director.admit(null, now, 20)) {
            nextBolt = now + 50;
            bolt(level, mob, in.get(level.random.nextInt(in.size())), 20);
        }
    }

    @Override
    public float bossHurt(ServerLevel level, Mob mob, DamageSource source, float amount) {
        if (dormant) return super.bossHurt(level, mob, source, amount);
        if (state == State.SHIFT) return 0.0F;
        if (state == State.CROWN) {
            if (!(source.getEntity() instanceof Player by) || source.is(DamageTypeTags.IS_PROJECTILE) || by.distanceToSqr(mob) > 49.0) return 0.0F;
            state = State.DOWN;
            stateTicks = 0;
            dropBlows();
            BossSound.play(level, mob.position(), "boss.keeper.struck_down", 4.0F, 1.0F);
            return amount;
        }
        if (state == State.DOWN) return amount * 1.5F;
        if (state == State.PERCHED && source.getEntity() instanceof Player) nextHop = Math.min(nextHop, level.getGameTime() + 30);
        return amount;
    }

    @Override
    public float playerHurt(ServerLevel level, ServerPlayer player, DamageSource source, float amount) {
        if (!dormant && source.is(DamageTypeTags.IS_FALL)) return Math.min(amount, player.getMaxHealth() * 0.2F);
        return amount;
    }

    @Override
    void reset(ServerLevel level, @Nullable Mob mob) {
        ledges.undoAll(level);
        clouds.undoAll(level);
        perches.clear();
        riders.clear();
        riding.clear();
        lastPerch.clear();
        state = State.PERCHED;
        climbed = false;
        perch = -1;
    }

    @Override
    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = super.save(registries);
        tag.putString("State", state.name());
        tag.putBoolean("Climbed", climbed);
        tag.putInt("Crown", crown);
        long[] at = new long[perches.size()];
        for (int i = 0; i < at.length; i++) at[i] = perches.get(i).asLong();
        tag.putLongArray("Perches", at);
        ledges.save(tag, "Ledges");
        clouds.save(tag, "Clouds");
        return tag;
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        state = "DOWN".equals(tag.getString("State")) ? State.DOWN : State.PERCHED;
        climbed = tag.getBoolean("Climbed");
        crown = Math.max(12, tag.getInt("Crown"));
        for (long p : tag.getLongArray("Perches")) perches.add(BlockPos.of(p));
        perch = perches.isEmpty() ? -1 : perches.size() - 1;
        ledges.load(tag, "Ledges");
        clouds.load(tag, "Clouds");
    }
}
