package com.cybersicilian.exile_frontier.boss.wither;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.layer.LayerFight;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import com.cybersicilian.exile_frontier.boss.layer.PassableMark;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Wither's fight (docs/bosses/10-wither.md; #2293), laid over vanilla's {@link WitherBoss} as Wither: Reincarnated
 * runs it ({@link LayerFight}). Its verb is settling the tithe: it brands one of you with a timed debt
 * ({@link PassableMark}), and the group clears it by touching hands or banks it at a Tithe Post. This class is the
 * fight's frame: the brands and the posts, the Tithe Court's rules (the leash, damage from outside refused, placed
 * blocks that crumble, a court that cannot be dug or blasted, grates on the gates), the Waking, the Collection at half
 * health and the pin that follows, the soul furrows of phase two, the reset and the fall. {@link WitherAttacks}
 * holds the attacks that are ours. Vanilla's brain (and Wither: Reincarnated's goals on it) runs between our set
 * pieces; it is switched off while we move the Wither ourselves.
 */
public final class WitherTithe extends LayerFight {
    public static final String KIND = "wither";
    public static final String FLAG = "boss/wither";
    static final double REFUSE = 20.0, LEASH = 24.0;
    /** The court's Wither's solo max health, set on it at {@link #begin} and read by tools/progression/yardstick.py:
     *  inside Act 7's boss window (11741-23482; Ian's Q1, 2026-12-16; vanilla's 300 before). Party scaling (c:bosses)
     *  multiplies it. Vanilla's charge-up starts it at a third and heals 10 a half second, which would leave it near
     *  4,200 of 12,000 when it wakes, so {@link #chargeUp} carries it from a third to whole over the 220 ticks. */
    static final double MAX_HEALTH = 12000.0;
    static final int CHARGE_TICKS = 220;
    static final int LEASH_UP = 20, PLACED_FOR = 100, DEBT = 480, BETWEEN = 80, COLLECT_AT = 90;
    static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.86F, 0.45F), 1.3F);
    static final DustParticleOptions ASH = new DustParticleOptions(new Vector3f(0.25F, 0.22F, 0.2F), 1.4F);
    private static final ResourceLocation LOOT = ExileFrontier.id("entities/the_wither");

    /** RESTING: back on the dais after a wipe, whole and asleep, until someone walks into the court (Ian, 2026-12-13). */
    enum State { WAKING, FIGHT, HOMING, COLLECTION, PINNED, DIVE, GROUNDED, RESTING }

    State state = State.WAKING;
    int stateTicks;
    final WitherAttacks attacks = new WitherAttacks(this);
    final List<PassableMark> brands = new ArrayList<>();
    /** When each player last let go of a brand, and when each was last branded (the round-robin). */
    private final Map<UUID, Long> heldLast = new HashMap<>(), markedLast = new HashMap<>();
    private final Map<UUID, Long> noHeal = new HashMap<>();
    /** How far each player moved last tick: what the leading volley reads. */
    final Map<UUID, Vec3> step = new HashMap<>();
    private final Map<UUID, Vec3> lastAt = new HashMap<>();
    /** The game time each post is dark until, and which hold a chain in the Collection. */
    final long[] postDark = new long[4];
    final boolean[] chained = new boolean[4];
    private long nextTitheAt, wokeAt = Long.MIN_VALUE;
    private boolean tithing, branded;
    private int needed, pin;

    /** Blocks players set down in the court: each crumbles. */
    final FightBlocks.Laid placed = new FightBlocks.Laid((level, pos, early) -> {
        level.destroyBlock(pos, false);
        level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
    });
    /** The gates' grates and the furrows' soul fire: gone when the fight ends. */
    final FightBlocks.Laid grates = new FightBlocks.Laid((level, pos, early) -> clearIf(level, pos, WitherRegistry.TITHE_GRATE.get()));
    final FightBlocks.Laid fires = new FightBlocks.Laid((level, pos, early) -> clearIf(level, pos, Blocks.SOUL_FIRE));

    public WitherTithe(UUID boss) {
        super(boss, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_6, REFUSE);
    }

    /** Lays the fight over a Wither that woke on the dais at {@code dais}. */
    public static WitherTithe begin(ServerLevel level, WitherBoss wither, BlockPos dais) {
        WitherTithe fight = new WitherTithe(wither.getUUID());
        AttributeInstance health = wither.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(MAX_HEALTH);
        chargeUp(wither);
        fight.centre = dais.immutable();
        fight.shut(level);
        LayerFights.of(level).begin(fight);
        BossSound.play(level, Vec3.atCenterOf(dais), "boss.wither.waking", 3.0F, 1.0F);
        return fight;
    }

    /** Through vanilla's charge-up, health climbs from a third of max to whole, whatever the max (see MAX_HEALTH). */
    static void chargeUp(WitherBoss wither) {
        int left = Math.max(0, Math.min(CHARGE_TICKS, wither.getInvulnerableTicks()));
        wither.setHealth(wither.getMaxHealth() * (1.0F / 3.0F + (2.0F / 3.0F) * (1.0F - left / (float) CHARGE_TICKS)));
    }

    /** The gates' grates go up: the court is shut for the fight. */
    private void shut(ServerLevel level) {
        boolean solid = Resonance.hollow(level.getServer());
        BlockState grate = WitherRegistry.TITHE_GRATE.get().defaultBlockState().setValue(TitheGrateBlock.SOLID, solid);
        for (BlockPos gate : TitheCourt.gates(centre)) {
            if (level.isLoaded(gate) && level.getBlockState(gate).isAir()) grates.place(level, gate, grate, Long.MAX_VALUE);
        }
    }

    private static void clearIf(ServerLevel level, BlockPos pos, Block block) {
        if (level.getBlockState(pos).is(block)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    protected double reach() {
        return REFUSE;
    }

    @Override
    protected int resetAfter() {
        return 600;
    }

    /** The floor's height: where a player in the court stands. */
    double floor() {
        return centre.getY();
    }

    /** Whether {@code pos} is in the court: its floor, its walls and the air over them. */
    boolean inCourt(BlockPos pos) {
        int dx = pos.getX() - centre.getX(), dz = pos.getZ() - centre.getZ(), dy = pos.getY() - centre.getY();
        return dx * dx + dz * dz <= TitheCourt.WALL * TitheCourt.WALL && dy >= -TitheCourt.DOWN && dy <= LEASH_UP;
    }

    /** Whether the court keeps the block at {@code pos} through a blast or the Wither's body: all but what was placed. */
    boolean keeps(BlockPos pos) {
        return inCourt(pos) && !placed.has(pos);
    }

    boolean denied(Player player) {
        return noHeal.getOrDefault(player.getUUID(), Long.MIN_VALUE) > player.level().getGameTime();
    }

    void deny(Player player, int ticks) {
        long until = player.level().getGameTime() + ticks;
        noHeal.merge(player.getUUID(), until, Math::max);
    }

    int fuse(int players) {
        if (phase >= 3) return 120;
        if (players <= 1) return 200;
        return phase >= 2 ? 140 : 160;
    }

    private int eligibleAfter() {
        return phase >= 3 ? 120 : 200;
    }

    private int relight() {
        return phase >= 3 ? 300 : 400;
    }

    void go(State next, WitherBoss wither) {
        state = next;
        stateTicks = 0;
        boolean ours = next != State.FIGHT && next != State.WAKING; // RESTING is ours too: it hangs still over the dais
        wither.setNoAi(ours);
        if (ours) {
            wither.setTarget(null);
            for (int head = 0; head < 3; head++) wither.setAlternativeTarget(head, 0);
            wither.setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Moves it {@code speed} blocks toward {@code to}; true once it is there. */
    static boolean fly(WitherBoss wither, Vec3 to, double speed) {
        Vec3 d = to.subtract(wither.position());
        if (d.lengthSqr() <= speed * speed) {
            wither.setPos(to);
            return true;
        }
        Vec3 at = wither.position().add(d.normalize().scale(speed));
        wither.setPos(at);
        return false;
    }

    @Override
    protected void run(ServerLevel level, Mob mob, long now) {
        if (!(mob instanceof WitherBoss wither)) return;
        stateTicks++;
        List<ServerPlayer> in = fighters(level);
        for (ServerPlayer p : in) {
            Vec3 was = lastAt.put(p.getUUID(), p.position());
            step.put(p.getUUID(), was == null ? Vec3.ZERO : p.position().subtract(was));
        }
        placed.tick(level);
        if (age % 10 == 0) posts(level, now);
        if (state == State.RESTING) {
            rest(level, wither, in);
            return;
        }
        if (age % 20 == 0) grates(level, wither);
        switch (state) {
            case WAKING -> {
                if (wither.getInvulnerableTicks() > 0) {
                    chargeUp(wither);
                    new GroundMark(centreVec().add(0, 1.0, 0), 7.0, ASH).draw(level, 1.0 - wither.getInvulnerableTicks() / 220.0);
                } else {
                    wokeAt = now;
                    nextTitheAt = now + BETWEEN;
                    go(State.FIGHT, wither);
                }
            }
            case FIGHT -> fight(level, wither, now, in);
            case HOMING -> {
                if (stateTicks % 20 == 0) wither.heal(wither.getMaxHealth() * 0.01F);
                if (fly(wither, centreVec().add(0, 4.0, 0), 0.8)) go(State.FIGHT, wither);
            }
            case COLLECTION -> collection(level, wither, now, in);
            case PINNED -> pinned(level, wither, now);
            case DIVE -> attacks.dive(level, wither, now, in);
            case GROUNDED -> {
                if (stateTicks >= 40) {
                    attacks.sweepIfCrowded(level, wither, now, in);
                    go(State.FIGHT, wither);
                }
            }
            case RESTING -> { } // handled above
        }
        if (state != State.WAKING && state != State.HOMING) brands(level, wither, now, in);
        attacks.always(level, wither, now, in);
    }

    private void fight(ServerLevel level, WitherBoss wither, long now, List<ServerPlayer> in) {
        if (phase == 1 && health(wither) <= 0.5F) {
            dropBlows();
            clearBrands(now);
            branded = false;
            go(State.COLLECTION, wither);
            return;
        }
        if (phase == 2 && dissonant(level) && health(wither) <= 0.25F) {
            phase = 3;
            attacks.tearHeads(level, wither);
            BossSound.play(level, wither.position(), "boss.wither.heads_tear", 3.0F, 1.0F);
        }
        if (flat(wither.position()) > LEASH * LEASH || wither.getY() > floor() + LEASH_UP) {
            dropBlows();
            clearBrands(now);
            go(State.HOMING, wither);
            return;
        }
        if (!tithing && brands.isEmpty() && now >= nextTitheAt && !in.isEmpty()) tithe(level, wither, now, in);
        attacks.tick(level, wither, now, in);
    }

    /** The Tithe: the centre head stares, motes lift off the chosen, and 30 ticks on they are branded. */
    private void tithe(ServerLevel level, WitherBoss wither, long now, List<ServerPlayer> in) {
        int count = phase >= 2 && in.size() >= 3 ? (in.size() >= 8 ? 3 : 2) : 1;
        List<ServerPlayer> order = owed(in);
        List<ServerPlayer> chosen = order.subList(0, Math.min(count, order.size()));
        if (!director.admit(null, now, 30)) return;
        tithing = true;
        wither.setAlternativeTarget(0, chosen.get(0).getId());
        BossSound.play(level, wither.position(), "boss.wither.tithe_mark", 2.0F, 1.0F);
        List<UUID> ids = chosen.stream().map(Entity::getUUID).toList();
        int fuse = fuse(in.size());
        windup(30, (lvl, progress) -> {
            for (UUID id : ids) {
                if (lvl.getEntity(id) instanceof ServerPlayer p) {
                    lvl.sendParticles(GOLD, p.getX(), p.getY() + 0.4 + 1.8 * progress, p.getZ(), 3, 0.3, 0.1, 0.3, 0.0);
                }
            }
        }, () -> {
            tithing = false;
            for (UUID id : ids) {
                if (level.getEntity(id) instanceof ServerPlayer p && p.isAlive() && holds(p.position())) brand(p, fuse, DEBT, now);
            }
            if (brands.isEmpty()) nextTitheAt = now + BETWEEN;
        });
    }

    /** The fighters, whoever has gone longest without a brand first. */
    private List<ServerPlayer> owed(List<ServerPlayer> in) {
        List<ServerPlayer> order = new ArrayList<>(in);
        order.sort(Comparator.comparingLong(p -> markedLast.getOrDefault(p.getUUID(), Long.MIN_VALUE)));
        return order;
    }

    void brand(ServerPlayer player, int fuse, int debt, long now) {
        brands.add(new PassableMark(player.getUUID(), fuse, debt));
        markedLast.put(player.getUUID(), now);
        player.playNotifySound(BossSound.event("boss.wither.tithe_mark"), SoundSource.HOSTILE, 1.0F, 1.3F);
    }

    private void clearBrands(long now) {
        for (PassableMark m : brands) heldLast.put(m.holder(), now);
        brands.clear();
        tithing = false;
        nextTitheAt = now + BETWEEN;
    }

    private void brands(ServerLevel level, WitherBoss wither, long now, List<ServerPlayer> in) {
        if (brands.isEmpty()) return;
        boolean collecting = state == State.COLLECTION, hollow = hollow(level);
        Set<UUID> holders = new HashSet<>();
        for (PassableMark m : brands) holders.add(m.holder());
        Iterator<PassableMark> it = brands.iterator();
        while (it.hasNext()) {
            PassableMark m = it.next();
            ServerPlayer holder = null;
            for (ServerPlayer p : in) if (p.getUUID().equals(m.holder())) holder = p;
            if (holder == null) { // dead or out of the court: the debt goes with them
                heldLast.put(m.holder(), now);
                it.remove();
                continue;
            }
            if (director.inGrace(holder.getUUID(), now)) m.pause(1);
            ServerPlayer near = collecting ? null : eligible(holder, in, holders, now);
            int post = post(holder, now);
            UUID was = m.holder();
            PassableMark.Outcome outcome = m.tick(near == null ? null : near.getUUID(), post >= 0, hollow);
            show(level, m, holder, near);
            switch (outcome) {
                case PASSED -> {
                    heldLast.put(was, now);
                    holders.remove(was);
                    holders.add(m.holder());
                    markedLast.put(m.holder(), now);
                    BossSound.play(level, holder.position(), "boss.wither.tithe_pass", 1.0F, hollow ? 1.3F : 1.0F);
                }
                case BANKED -> {
                    postDark[post] = now + relight();
                    if (collecting) chained[post] = true;
                    heldLast.put(was, now);
                    it.remove();
                    BossSound.play(level, holder.position(), "boss.wither.tithe_bank", 1.5F, 1.0F);
                }
                case PAID -> {
                    heldLast.put(m.holder(), now);
                    heldLast.put(was, now);
                    it.remove();
                    BossSound.play(level, holder.position(), "boss.wither.tithe_paid", 1.0F, 1.0F);
                }
                case RIPE -> {
                    strike(wither, holder, "tithe_due", 0.45F, false);
                    deny(holder, 100);
                    wither.heal(wither.getMaxHealth() * 0.03F);
                    heldLast.put(was, now);
                    it.remove();
                    level.sendParticles(GOLD, holder.getX(), holder.getY() + 1.0, holder.getZ(), 30, 0.4, 0.8, 0.4, 0.0);
                    BossSound.play(level, holder.position(), "boss.wither.tithe_due", 2.0F, 1.0F);
                }
                case HELD -> {
                }
            }
        }
        if (brands.isEmpty()) nextTitheAt = now + BETWEEN;
    }

    /** The nearest ally within 2.5 blocks who may take a brand: holding none, and none in the last 200 ticks. */
    private @Nullable ServerPlayer eligible(ServerPlayer holder, List<ServerPlayer> in, Set<UUID> holders, long now) {
        ServerPlayer best = null;
        double bestD = 2.5 * 2.5;
        for (ServerPlayer p : in) {
            if (p == holder || holders.contains(p.getUUID())) continue;
            if (now - heldLast.getOrDefault(p.getUUID(), now - 100000L) < eligibleAfter()) continue;
            double d = p.distanceToSqr(holder);
            if (d <= bestD) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    /** The lit post whose plate {@code player} stands on, or -1. */
    private int post(ServerPlayer player, long now) {
        if (Math.abs(player.getY() - floor()) > 1.5) return -1;
        int i = TitheCourt.plate(player.getBlockX() - centre.getX(), player.getBlockZ() - centre.getZ());
        return i >= 0 && now >= postDark[i] && !chained[i] ? i : -1;
    }

    BlockPos postAt(int i) {
        return centre.offset(TitheCourt.POSTS[i][0], 1, TitheCourt.POSTS[i][1]);
    }

    /** The brand on its holder: a column the court sees, three motes that go out as the fuse burns, the count. */
    private void show(ServerLevel level, PassableMark m, ServerPlayer holder, @Nullable ServerPlayer near) {
        if (age % 2 == 0) {
            for (int k = 0; k < 6; k++) {
                level.sendParticles(GOLD, holder.getX(), holder.getY() + 2.3 + k * 0.5, holder.getZ(), 1, 0.05, 0.1, 0.05, 0.0);
            }
            int motes = (int) Math.ceil(3.0 * m.fuse() / Math.max(1, m.fuseFull()));
            for (int k = 0; k < motes; k++) {
                double a = age * 0.25 + k * Math.PI * 2 / 3;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, holder.getX() + Math.cos(a) * 0.8, holder.getY() + 1.2,
                        holder.getZ() + Math.sin(a) * 0.8, 1, 0.0, 0.0, 0.0, 0.0);
            }
            if (near != null) {
                Vec3 a = holder.position().add(0, 1.0, 0), b = near.position().add(0, 1.0, 0);
                for (int k = 1; k < 5; k++) {
                    Vec3 at = a.lerp(b, k / 5.0);
                    level.sendParticles(GOLD, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
        double left = m.fuse() / (double) Math.max(1, m.fuseFull());
        int every = left < 1.0 / 3 ? 5 : left < 2.0 / 3 ? 10 : 20;
        if (age % every == 0) {
            holder.playNotifySound(BossSound.event("boss.wither.tithe_count"), SoundSource.HOSTILE, 0.7F, left < 1.0 / 3 ? 1.4F : 1.0F);
        }
    }

    private void posts(ServerLevel level, long now) {
        for (int i = 0; i < 4; i++) {
            BlockPos at = postAt(i);
            if (!level.isLoaded(at)) continue;
            BlockState state = level.getBlockState(at);
            if (!state.is(WitherRegistry.TITHE_POST.get())) continue;
            boolean lit = now >= postDark[i] || chained[i];
            if (state.getValue(TithePostBlock.LIT) != lit) level.setBlock(at, state.setValue(TithePostBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    /** A grate walked through costs 4%; whoever stands in one is out of the court. */
    private void grates(ServerLevel level, WitherBoss wither) {
        if (grates.isEmpty() || hollow(level)) return;
        for (ServerPlayer p : level.players()) {
            if (p.isAlive() && !p.isSpectator() && grates.has(p.blockPosition())) strike(wither, p, "tithe_grate", 0.04F, false);
        }
    }

    /**
     * The Collection: it rises ten blocks, tolls three times, and brands everyone at once with staggered fuses. Nobody
     * can pass; each brand goes into a post, and each post that takes one throws a chain into its ribs.
     */
    private void collection(ServerLevel level, WitherBoss wither, long now, List<ServerPlayer> in) {
        fly(wither, centreVec().add(0, 11.0, 0), 0.3);
        if (stateTicks == 10 || stateTicks == 30 || stateTicks == 50) {
            BossSound.play(level, wither.position(), "boss.wither.collection_toll", 6.0F, 1.0F);
            level.sendParticles(GOLD, wither.getX(), wither.getY() + 2.0, wither.getZ(), 40, 2.0, 1.0, 2.0, 0.0);
        }
        if (stateTicks == COLLECT_AT) {
            List<ServerPlayer> order = owed(in);
            for (int i = 0; i < order.size(); i++) brand(order.get(i), 200 + 60 * Math.min(i, 3), 100000, now);
            needed = Math.min(4, order.size());
            branded = true;
        }
        if (stateTicks <= COLLECT_AT) return;
        int since = stateTicks - COLLECT_AT;
        if (!in.isEmpty()) {
            if (since % 60 == 20) attacks.ashVolley(level, wither, WitherAttacks.nearest(in, wither.position()), 3, 8, false, null);
            if (since % 100 == 50) attacks.soulSkull(level, wither, farthestFromAPost(in), null);
        }
        int lit = 0;
        for (int i = 0; i < 4; i++) {
            if (!chained[i]) continue;
            lit++;
            if (age % 4 == 0) {
                Vec3 a = Vec3.atCenterOf(postAt(i)), b = wither.position().add(0, 1.5, 0);
                int links = (int) a.distanceTo(b);
                for (int k = 0; k <= links; k++) {
                    Vec3 at = a.lerp(b, k / (double) Math.max(1, links));
                    level.sendParticles(GOLD, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
        if (branded && brands.isEmpty()) {
            pin = Math.max(40, 160 - 40 * Math.max(0, needed - lit));
            BossSound.play(level, wither.position(), "boss.wither.rib_crack", 4.0F, 1.0F);
            go(State.PINNED, wither);
        }
    }

    private ServerPlayer farthestFromAPost(List<ServerPlayer> in) {
        ServerPlayer best = in.get(0);
        double bestD = -1;
        for (ServerPlayer p : in) {
            double near = Double.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                if (!chained[i]) near = Math.min(near, p.distanceToSqr(Vec3.atCenterOf(postAt(i))));
            }
            if (near != Double.MAX_VALUE && near > bestD) {
                best = p;
                bestD = near;
            }
        }
        return best;
    }

    /** Hauled onto the dais with its cage open, at double damage; then the chains snap and the furrows light. */
    private void pinned(ServerLevel level, WitherBoss wither, long now) {
        fly(wither, centreVec().add(0, 1.2, 0), 1.0);
        int after = stateTicks - pin;
        if (after == 1) {
            BossSound.play(level, wither.position(), "boss.wither.chain_snap", 3.0F, 1.0F);
            for (int i = 0; i < 4; i++) chained[i] = false;
        }
        if (after >= 1 && after <= 30) { // a ring of flame runs out from the dais to the gates
            int from = TitheCourt.DAIS + 1 + (after - 1) * 14 / 30, to = TitheCourt.DAIS + 1 + after * 14 / 30;
            for (BlockPos p : TitheCourt.furrows(centre)) {
                int d = Math.max(Math.abs(p.getX() - centre.getX()), Math.abs(p.getZ() - centre.getZ()));
                if (d >= from && d < to && level.getBlockState(p).isAir()) {
                    fires.place(level, p, Blocks.SOUL_FIRE.defaultBlockState(), Long.MAX_VALUE);
                }
            }
        }
        if (after > 30) {
            phase = 2;
            nextTitheAt = now + BETWEEN;
            attacks.phaseTwo(now);
            go(State.FIGHT, wither);
        }
    }

    /** Breaks a placed block a skull touched. */
    void skullTouched(ServerLevel level, BlockPos pos) {
        placed.undo(level, pos);
    }

    /**
     * A wipe (the court empty for {@link #resetAfter} ticks) returns the Wither to the dais (Ian, 2026-12-13, #2293):
     * the skulls are not lost and no frame is raised again. Everything the fight laid goes, the gates open, the posts
     * relight, and it hangs over the dais healed, asleep and out of reach until someone walks back into the court.
     */
    @Override
    protected void emptied(ServerLevel level, Mob mob) {
        if (state == State.RESTING || !(mob instanceof WitherBoss wither)) return;
        long now = level.getGameTime();
        dropBlows();
        clearBrands(now);
        attacks.cancel(level);
        placed.undoAll(level);
        grates.undoAll(level);
        fires.undoAll(level);
        heldLast.clear();
        markedLast.clear();
        noHeal.clear();
        step.clear();
        lastAt.clear();
        for (int i = 0; i < 4; i++) {
            postDark[i] = 0;
            chained[i] = false;
        }
        posts(level, now);
        phase = 1;
        branded = false;
        needed = 0;
        pin = 0;
        wokeAt = Long.MIN_VALUE;
        wither.setInvulnerableTicks(0);
        wither.setHealth(wither.getMaxHealth());
        wither.setPos(restAt());
        go(State.RESTING, wither);
        BossSound.play(level, Vec3.atCenterOf(centre), "boss.wither.waking", 2.0F, 0.6F);
    }

    /** Where it waits after a wipe: over the dais, where the frame stood. */
    Vec3 restAt() {
        return centreVec().add(0, 1.0, 0);
    }

    /** Asleep on the dais: held still and whole, until a living player stands inside the court's walls again. */
    private void rest(ServerLevel level, WitherBoss wither, List<ServerPlayer> in) {
        wither.setPos(restAt());
        wither.setDeltaMovement(Vec3.ZERO);
        if (wither.getHealth() < wither.getMaxHealth()) wither.setHealth(wither.getMaxHealth());
        if (age % 40 == 0) {
            level.sendParticles(ParticleTypes.SOUL, wither.getX(), wither.getY() + 1.5, wither.getZ(), 3, 0.6, 0.8, 0.6, 0.01);
        }
        for (ServerPlayer p : in) {
            if (flat(p.position()) > (double) TitheCourt.WALL * TitheCourt.WALL) continue;
            // It wakes as it first did: vanilla's charge-up, the blast, then the fight from the top.
            shut(level);
            wither.makeInvulnerable();
            go(State.WAKING, wither);
            BossSound.play(level, Vec3.atCenterOf(centre), "boss.wither.waking", 3.0F, 1.0F);
            return;
        }
    }

    @Override
    protected boolean ownBar() {
        return state != State.RESTING; // asleep on the dais it shows no bar
    }

    @Override
    public float bossHurt(ServerLevel level, Mob mob, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        Entity by = source.getEntity();
        if (by != null && flat(by.position()) > REFUSE * REFUSE) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + 1.5, mob.getZ(), 6, 0.5, 0.5, 0.5, 0.02);
            return 0.0F;
        }
        if (state == State.WAKING || state == State.COLLECTION || state == State.HOMING || state == State.RESTING) return 0.0F;
        float out = amount;
        if (state == State.PINNED) out *= 2.0F;
        else if (phase >= 2 && (source.is(DamageTypeTags.IS_PROJECTILE) || state == State.GROUNDED)) out *= 1.5F;
        if (phase == 1) { // the Collection is never skipped
            float floor = mob.getMaxHealth() * 0.5F;
            if (mob.getHealth() - out < floor) out = Math.max(0.01F, mob.getHealth() - floor);
        }
        return out;
    }

    @Override
    public float playerHurt(ServerLevel level, ServerPlayer player, DamageSource source, float amount) {
        long now = level.getGameTime();
        if (source.is(DamageTypeTags.IS_EXPLOSION) && source.getEntity() != null && source.getEntity().getUUID().equals(boss)
                && (state == State.WAKING || now - wokeAt <= 5)) {
            // The Waking: 30% within seven blocks of the dais, nothing beyond.
            return flat(player.position()) <= 49.0 ? player.getMaxHealth() * 0.3F : 0.0F;
        }
        if (source.is(DamageTypes.IN_FIRE) && phase >= 2 && fires.has(player.blockPosition())) {
            return player.getMaxHealth() * 0.04F;
        }
        return amount;
    }

    @Override
    public void bossDied(ServerLevel level, Mob mob, DamageSource source) {
        Vec3 at = new Vec3(mob.getX(), Math.max(mob.getY(), floor() + 1.0), mob.getZ());
        drop(level, mob, source, LOOT, at);
        if (!FoundryData.get(level.getServer()).hasFlag(FLAG)) {
            // One star each on a first kill, up to four: vanilla's Wither drops the first itself.
            int more = Math.min(4, fighters(level).size()) - 1;
            for (int i = 0; i < more; i++) {
                ItemEntity star = new ItemEntity(level, at.x, at.y + 0.5, at.z, new ItemStack(Items.NETHER_STAR));
                star.setExtendedLifetime();
                star.setGlowingTag(true);
                level.addFreshEntity(star);
            }
        }
        Resonance.bossFell(level.getServer(), FLAG);
    }

    @Override
    public void ended(ServerLevel level) {
        super.ended(level);
        attacks.cancel(level);
        placed.undoAll(level);
        grates.undoAll(level);
        fires.undoAll(level);
        brands.clear();
        noHeal.clear();
        for (int i = 0; i < 4; i++) {
            postDark[i] = 0;
            chained[i] = false;
        }
        posts(level, level.getGameTime());
        if (level.getEntity(boss) instanceof WitherBoss wither && wither.isAlive()) wither.setNoAi(false);
    }

    @Override
    public void placed(ServerLevel level, BlockPos pos, @Nullable Entity by) {
        if (!inCourt(pos) || grates.has(pos) || fires.has(pos)) return;
        placed.lay(pos, level.getGameTime() + PLACED_FOR);
        level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.01);
    }

    @Override
    public boolean mayBreak(ServerLevel level, BlockPos pos, Player by) {
        if (!inCourt(pos) || by.isCreative()) return true;
        return placed.forget(pos);
    }

    @Override
    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = super.save(registries);
        tag.putString("State", state.name());
        tag.putInt("StateTicks", stateTicks);
        tag.putLongArray("PostDark", postDark);
        byte[] chains = new byte[4];
        for (int i = 0; i < 4; i++) chains[i] = (byte) (chained[i] ? 1 : 0);
        tag.putByteArray("Chained", chains);
        tag.putLong("NextTithe", nextTitheAt);
        tag.putBoolean("Branded", branded);
        tag.putInt("Needed", needed);
        tag.putInt("Pin", pin);
        ListTag list = new ListTag();
        for (PassableMark m : brands) list.add(m.save());
        tag.put("Brands", list);
        placed.save(tag, "Placed");
        grates.save(tag, "Grates");
        fires.save(tag, "Fires");
        return tag;
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        try {
            state = State.valueOf(tag.getString("State"));
        } catch (IllegalArgumentException e) {
            state = State.FIGHT;
        }
        if (state == State.DIVE) state = State.GROUNDED; // a dive's line is not kept
        stateTicks = tag.getInt("StateTicks");
        long[] dark = tag.getLongArray("PostDark");
        byte[] chains = tag.getByteArray("Chained");
        for (int i = 0; i < 4; i++) {
            postDark[i] = i < dark.length ? dark[i] : 0;
            chained[i] = i < chains.length && chains[i] != 0;
        }
        nextTitheAt = tag.getLong("NextTithe");
        branded = tag.getBoolean("Branded");
        needed = tag.getInt("Needed");
        pin = tag.getInt("Pin");
        for (Tag t : tag.getList("Brands", Tag.TAG_COMPOUND)) brands.add(PassableMark.load((CompoundTag) t));
        placed.load(tag, "Placed");
        grates.load(tag, "Grates");
        fires.load(tag, "Fires");
    }
}
