package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The Great Span's five bays under Kaplan (docs/bosses/23-kaplan.md, Summon and arena). Each bay is held by four
 * {@link SpanKey}s; when its last key is pulled it creaks for {@link #CREAK} ticks, dust sifting from its sills, then
 * falls into the lava ({@link FightBlocks} takes its timber away) and tells him, who is brought low or falls if he stood
 * on it. Fallen bays come back by the donjon's chains, re-laid over {@link #RELAY} ticks: every gap but the one he fell
 * through at each Climb ({@link #relayAllBut}); the oldest gap whenever a fall would leave fewer than two bays (never
 * stuck); and the whole Span at a reset or a win ({@link #restoreAll}).
 */
final class SpanBays {
    enum Bay { STANDING, CREAKING, FALLEN, RELAYING }

    private static final BossParticles.Set FX = BossParticles.of("kaplan");
    /** Ticks a bay creaks after its last key, for anyone on it to step off. */
    static final int CREAK = 50;
    /** Ticks the chains take to re-lay a fallen bay. */
    static final int RELAY = 60;
    /** Bays that always stand (never stuck). */
    static final int LEAST = 2;
    private static final int ALL_KEYS = (1 << KaplanArena.KEYS) - 1;

    private final KaplanEntity him;
    private final Bay[] state = new Bay[KaplanArena.BAYS];
    private final int[] timer = new int[KaplanArena.BAYS];
    /** The keys still in each bay, a bit per corner. */
    private final int[] keys = new int[KaplanArena.BAYS];
    /** The tick each bay fell, for the oldest gap. */
    private final long[] fellAt = new long[KaplanArena.BAYS];
    private final FightBlocks[] timber = new FightBlocks[KaplanArena.BAYS];
    /** The bay whose keys are pinned twice as hard (the King's Bay in the Last Fall), or -1. */
    private int toughBay = -1;
    /** Hollow's counter: bays cut out from ahead of him, and whether he has read it ({@link #wary}). */
    private int cutAhead;
    static final int READS_AT = 2;
    static final float TOUGH = 2.0F;

    SpanBays(KaplanEntity him) {
        this.him = him;
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            state[b] = Bay.STANDING;
            keys[b] = ALL_KEYS;
        }
    }

    /** Lays out the bays' timber over {@code arena}: noted as it stands now, unless a save already noted it. */
    void settle(ServerLevel level, KaplanArena arena) {
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            FightBlocks loaded = timber[b];
            timber[b] = new FightBlocks(arena.bayBox(b));
            if (loaded != null && loaded.taken() && loaded.box().equals(timber[b].box())) {
                timber[b] = loaded;
            } else {
                timber[b].take(level);
            }
        }
    }

    Bay state(int bay) {
        return state[bay];
    }

    /** Whether bay i's deck is there to stand on (a creaking bay still is). */
    boolean standing(int bay) {
        return bay >= 0 && bay < KaplanArena.BAYS && (state[bay] == Bay.STANDING || state[bay] == Bay.CREAKING);
    }

    /** Keys still in bay i. */
    int keys(int bay) {
        return Integer.bitCount(keys[bay]);
    }

    /** Puts back any key a standing bay should still have and lacks: on arriving, and now and then after a load. */
    void pinAll(ServerLevel level) {
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            if (state[b] == Bay.STANDING) pin(level, b, false);
        }
    }

    void tick(ServerLevel level) {
        KaplanArena arena = him.arena();
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            if (state[b] == Bay.CREAKING) {
                if (timer[b] % 5 == 0) sift(level, arena, b);
                if (timer[b] % 20 == 0) {
                    Vec3 at = new Vec3(arena.x(), arena.walkY(), arena.bayZ(b));
                    BossSound.play(level, at.x, at.y, at.z, "entity.kaplan.bay_creak", SoundSource.BLOCKS, 3.0F, 0.5F);
                }
                if (--timer[b] <= 0) fall(level, b);
            } else if (state[b] == Bay.RELAYING && --timer[b] <= 0) {
                laid(level, b);
            }
        }
    }

    /** A key of bay {@code bay} came out; its last starts the creak. */
    void keyPulled(ServerLevel level, int bay, int corner) {
        keys[bay] &= ~(1 << corner);
        if (keys[bay] == 0 && state[bay] == Bay.STANDING) {
            // Cut out from ahead of him: the bay beyond either foot, with neither foot on it (Hollow reads this).
            int lo = Math.min(him.stride().left(), him.stride().right()), hi = Math.max(him.stride().left(), him.stride().right());
            if (bay == lo - 1 || bay == hi + 1) cutAhead++;
            state[bay] = Bay.CREAKING;
            timer[bay] = CREAK;
            sift(level, him.arena(), bay);
        }
    }

    /**
     * Dissonant's Kiln burns a key out of bay {@code bay}: its first standing key goes as if pulled. Not the King's Bay
     * while it is pinned hard for the Last Fall. False if the bay no longer stands whole enough to lose one.
     */
    boolean burnKey(ServerLevel level, int bay) {
        if (bay < 0 || bay >= KaplanArena.BAYS || bay == toughBay || state[bay] != Bay.STANDING || keys[bay] == 0) return false;
        int corner = Integer.numberOfTrailingZeros(keys[bay]);
        for (SpanKey k : keysOf(level, bay)) {
            if (k.corner() == corner) k.discard();
        }
        Vec3 at = him.arena().key(bay, corner);
        level.sendParticles(FX.get("char_flake"), at.x, at.y + 0.5, at.z, 24, 0.3, 0.5, 0.3, 0.03);
        BossSound.play(level, at.x, at.y, at.z, "entity.kaplan.slab_crumble", SoundSource.BLOCKS, 2.0F, 0.8F);
        keyPulled(level, bay, corner);
        return true;
    }

    /** Bay i falls into the lava now: its timber goes, its keys with it, and he hears of it. */
    void fall(ServerLevel level, int bay) {
        if (state[bay] == Bay.FALLEN || state[bay] == Bay.RELAYING) return;
        KaplanArena arena = him.arena();
        state[bay] = Bay.FALLEN;
        keys[bay] = 0;
        fellAt[bay] = level.getGameTime();
        unpin(level, bay);
        timber[bay].clear(level);
        Vec3 at = new Vec3(arena.x(), arena.walkY() - 1, arena.bayZ(bay));
        level.sendParticles(FX.get("char_flake"), at.x, at.y, at.z, 120, KaplanArena.SPAN_HALF / 2.0, 0.5,
                KaplanArena.BAY / 2.0, 0.05);
        BossSound.play(level, at.x, at.y, at.z, "entity.kaplan.bay_fall", SoundSource.BLOCKS, 4.0F, 0.5F);
        BossSound.play(level, at.x, at.y, at.z, "entity.kaplan.bay_crash", SoundSource.BLOCKS, 2.0F, 0.6F);
        if (count() < LEAST) relay(level, oldestGap());
        him.bayFell(level, bay);
    }

    /**
     * A pegger hammers a key back in: the missing key of a standing bay nearest {@code z}, as {bay, corner}, or null when
     * every standing bay is whole. A creaking bay is past pegging.
     */
    int[] missingKey(double z) {
        KaplanArena arena = him.arena();
        int best = -1;
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            if (state[b] != Bay.STANDING || keys[b] == ALL_KEYS) continue;
            if (best < 0 || Math.abs(arena.bayZ(b) - z) < Math.abs(arena.bayZ(best) - z)) best = b;
        }
        if (best < 0) return null;
        for (int c = 0; c < KaplanArena.KEYS; c++) {
            if ((keys[best] & (1 << c)) == 0) return new int[] {best, c};
        }
        return null;
    }

    /** Key {@code corner} of bay {@code bay} is hammered back in, whole. False if the bay no longer stands or has it. */
    boolean repeg(ServerLevel level, int bay, int corner) {
        if (bay < 0 || bay >= KaplanArena.BAYS || state[bay] != Bay.STANDING || (keys[bay] & (1 << corner)) != 0) return false;
        keys[bay] |= 1 << corner;
        pin(level, bay, false);
        Vec3 at = him.arena().key(bay, corner);
        BossSound.play(level, at.x, at.y, at.z, "entity.kaplan.bay_set", SoundSource.BLOCKS, 2.0F, 1.4F);
        return true;
    }

    /** The chains set bay i back at once, whole, with fresh keys (the Last Fall's King's Bay). */
    void relayNow(ServerLevel level, int bay) {
        if (bay < 0 || bay >= KaplanArena.BAYS) return;
        if (state[bay] == Bay.FALLEN || state[bay] == Bay.RELAYING) {
            laid(level, bay);
        } else {
            state[bay] = Bay.STANDING;
            timer[bay] = 0;
            keys[bay] = ALL_KEYS;
            pin(level, bay, true);
        }
    }

    /** Bay i stands whole and its keys are pinned {@link #TOUGH} times as hard, until {@link #soften}. */
    void toughen(ServerLevel level, int bay) {
        toughBay = bay;
        relayNow(level, bay);
    }

    void soften() {
        toughBay = -1;
    }

    /**
     * Hollow's counter: once the group has cut {@link #READS_AT} bays out from ahead of him he reads it, and won't
     * stride or plant onto bay i while it has fewer than two keys. Take two keys in one window instead.
     */
    boolean wary(int bay) {
        return cutAhead >= READS_AT && bay >= 0 && bay < KaplanArena.BAYS && standing(bay) && keys(bay) < 2
                && com.cybersicilian.exile_frontier.boss.Resonance.hollow(him.getServer());
    }

    /** At a Climb: every fallen bay but the one he fell through is re-laid. */
    void relayAllBut(ServerLevel level, int fellThrough) {
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            if (b != fellThrough && state[b] == Bay.FALLEN) relay(level, b);
        }
    }

    /** The chains run out to re-lay bay i. */
    void relay(ServerLevel level, int bay) {
        if (bay < 0 || state[bay] != Bay.FALLEN) return;
        state[bay] = Bay.RELAYING;
        timer[bay] = RELAY;
        Vec3 at = new Vec3(him.arena().x(), him.arena().walkY(), him.arena().bayZ(bay));
        BossSound.play(level, at.x, at.y, at.z, "entity.kaplan.hoist", SoundSource.BLOCKS, 4.0F, 0.5F);
    }

    /** The whole Span as it was, at once (a reset, a win); with its keys back in unless {@code pinned} is false. */
    void restoreAll(ServerLevel level, boolean pinned) {
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            timber[b].restore(level);
            him.actors().relaid(timber[b].box());
            state[b] = Bay.STANDING;
            timer[b] = 0;
            keys[b] = ALL_KEYS;
            cutAhead = 0;
            if (pinned) {
                pin(level, b, true);
            } else {
                unpin(level, b);
            }
        }
    }

    /** Bays standing or being re-laid: what is left to stand on once the creaking ones fall. */
    int count() {
        int n = 0;
        for (Bay s : state) {
            if (s == Bay.STANDING || s == Bay.RELAYING) n++;
        }
        return n;
    }

    private int oldestGap() {
        int oldest = -1;
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            if (state[b] == Bay.FALLEN && (oldest < 0 || fellAt[b] < fellAt[oldest])) oldest = b;
        }
        return oldest;
    }

    private void laid(ServerLevel level, int bay) {
        timber[bay].restore(level);
        him.actors().relaid(timber[bay].box());
        state[bay] = Bay.STANDING;
        keys[bay] = ALL_KEYS;
        pin(level, bay, true);
        Vec3 at = new Vec3(him.arena().x(), him.arena().walkY(), him.arena().bayZ(bay));
        BossSound.play(level, at.x, at.y, at.z, "entity.kaplan.bay_set", SoundSource.BLOCKS, 4.0F, 0.6F);
    }

    /**
     * Puts keys in bay i's corners: all four afresh, or else only those its bits say still stand and that are missing
     * (after a load), once the bay's entities are loaded so none is put in twice.
     */
    private void pin(ServerLevel level, int bay, boolean fresh) {
        if (!fresh && !level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(him.arena().key(bay, 0))))) return;
        List<SpanKey> standing = keysOf(level, bay);
        int there = 0;
        if (fresh) {
            standing.forEach(Entity::discard);
        } else {
            for (SpanKey k : standing) there |= 1 << k.corner();
        }
        for (int c = 0; c < KaplanArena.KEYS; c++) {
            if ((keys[bay] & (1 << c)) == 0 || (there & (1 << c)) != 0) continue;
            SpanKey key = FrontierRegistries.SPAN_KEY.get().create(level);
            if (key == null) continue;
            Vec3 at = him.arena().key(bay, c);
            key.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            key.pin(him, bay, c);
            if (bay == toughBay) key.toughen(TOUGH);
            level.addFreshEntity(key);
        }
    }

    private void unpin(ServerLevel level, int bay) {
        keysOf(level, bay).forEach(Entity::discard);
    }

    private List<SpanKey> keysOf(ServerLevel level, int bay) {
        return level.getEntitiesOfClass(SpanKey.class, him.arena().overBay(bay).inflate(2.0),
                k -> k.heldBy(him) && k.bay() == bay && !k.isRemoved());
    }

    /** Dust sifting out of bay i's sills into the Pit. */
    private void sift(ServerLevel level, KaplanArena arena, int bay) {
        double y = arena.walkY() - 1.5;
        for (int sill : new int[] {KaplanArena.bayNorth(bay), KaplanArena.baySouth(bay)}) {
            level.sendParticles(FX.get("sawdust"), arena.x(), y, arena.origin().getZ() + sill + 0.5, 12,
                    KaplanArena.SPAN_HALF / 2.0, 0.1, 0.3, 0.01);
        }
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag bays = new ListTag();
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            CompoundTag bay = new CompoundTag();
            bay.putInt("State", state[b].ordinal());
            bay.putInt("Timer", timer[b]);
            bay.putInt("Keys", keys[b]);
            bay.putLong("FellAt", fellAt[b]);
            if (timber[b] != null) bay.put("Timber", timber[b].save());
            bays.add(bay);
        }
        tag.put("Bays", bays);
        tag.putInt("ToughBay", toughBay);
        tag.putInt("CutAhead", cutAhead);
        return tag;
    }

    /** Reads what {@link #save} wrote; the timber's boxes are checked against the arena at {@link #settle}. */
    void load(CompoundTag tag, KaplanArena arena, HolderGetter<Block> blocks) {
        ListTag bays = tag.getList("Bays", Tag.TAG_COMPOUND);
        toughBay = tag.contains("ToughBay") ? tag.getInt("ToughBay") : -1;
        cutAhead = tag.getInt("CutAhead");
        for (int b = 0; b < Math.min(bays.size(), KaplanArena.BAYS); b++) {
            CompoundTag bay = bays.getCompound(b);
            state[b] = Bay.values()[Math.floorMod(bay.getInt("State"), Bay.values().length)];
            timer[b] = bay.getInt("Timer");
            keys[b] = bay.getInt("Keys") & ALL_KEYS;
            fellAt[b] = bay.getLong("FellAt");
            timber[b] = new FightBlocks(arena.bayBox(b));
            timber[b].load(bay.getCompound("Timber"), blocks);
        }
    }
}
