package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Dissonant's Kiln (docs/bosses/23-kaplan.md § Resonance modes; #1942, Ian's answer of 2026-12-13 on #3485: real
 * fire, with the Span fireproof during the fight; not compiled). In Dissonant and Hollow, from phase {@link
 * #FROM_PHASE}, his Ember Wake sets the bay a foot comes down on alight: {@link #CELLS six fires} on its deck, real
 * fire blocks. A burning bay loses a key every {@link #EVERY} ticks until someone beats every one of its fires out
 * (a fire block breaks at a touch; the char rule lets it). The group chooses which floor to save.
 *
 * <p>The Span doesn't burn: while his fight is on, no fire on the fight floor ticks ({@link #fireproof}, asked by
 * {@code FireBlockMixin}), so it neither spreads, burns the oak under it nor burns out. Should that hook ever be
 * missing, the Kiln sees that no fire asked within {@link #PROOF} ticks of its first, puts its fires out and stays
 * dark, rather than burn the keep down. The Burnt mod's own burning is kept off the floor too ({@link #keptFromBurnt}).
 */
public final class KaplanKiln {
    /** Ticks between the keys a burning bay loses. */
    static final int EVERY = 200;
    static final int FROM_PHASE = 4;
    /** Where a bay's fires stand, east and south of its middle: between the keys' corners, off the middle line. */
    static final int[][] CELLS = {{-9, -3}, {0, -4}, {9, -3}, {-9, 3}, {0, 4}, {9, 3}};
    /** A fire's first tick comes 30 to 39 ticks after it is set; past this, the hook is not there. */
    static final int PROOF = 60;
    /** A fight floor is held fireproof this long after its Kaplan last said so. */
    private static final int HELD = 100;

    private record Floor(ResourceKey<Level> dimension, AABB box, long seen) {
    }

    /** The fight floors held fireproof now, by their Kaplan. */
    private static final Map<UUID, Floor> FLOORS = new ConcurrentHashMap<>();
    /** Whether any fire has asked {@link #fireproof} since the game started: the mixin is in. */
    private static volatile boolean asked;

    private final KaplanEntity him;
    private final List<Set<BlockPos>> fires = new ArrayList<>();
    private final int[] burn = new int[KaplanArena.BAYS];
    /** Game time the Kiln's first fire was set, to prove the hook by; -1 before it. */
    private long firstLit = -1;
    /** The hook was not there: the Kiln stays dark. */
    private boolean dark;

    KaplanKiln(KaplanEntity him) {
        this.him = him;
        for (int b = 0; b < KaplanArena.BAYS; b++) fires.add(new LinkedHashSet<>());
    }

    /**
     * Whether a fire at {@code pos} is on a fight floor whose fight is on: it does not tick. Called for every fire
     * tick in the game, so it is a map lookup and no more when no Kaplan fights.
     */
    public static boolean fireproof(ServerLevel level, BlockPos pos) {
        asked = true;
        if (FLOORS.isEmpty()) return false;
        long now = level.getGameTime();
        for (Map.Entry<UUID, Floor> e : FLOORS.entrySet()) {
            Floor f = e.getValue();
            if (!f.dimension().equals(level.dimension())) continue;
            if (now - f.seen() > HELD || now < f.seen()) {
                FLOORS.remove(e.getKey());
            } else if (f.box().contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) {
                return true;
            }
        }
        return false;
    }

    /** The namespace of the Burnt mod's blocks. */
    private static final String BURNT = "burnt";

    /**
     * Whether setting {@code next} at {@code pos} is the Burnt mod taking a block on a fight floor whose fight is on,
     * which is refused ({@code BurntOnKaplansFloorMixin}). With {@code vanilla_burn} on, Burnt swaps a fire set on wood
     * for its own {@code burnt:firestarter} in the tick it is set and burns the wood through its own blocks
     * (smoldering, char, collapse), none of which is a fire block or asks {@link #fireproof}: the Kiln's six fires were
     * gone the tick they were lit, so the bay read as beaten out at once, and the oak deck was Burnt's to burn (rerun
     * pass 5: "no fire at ...: burnt:firestarter on minecraft:oak_planks"). Every one of Burnt's procedures ends in a
     * plain {@code setBlock} to a block of its own, so refusing those on the floor keeps the fire real fire and the
     * Span whole, with no Burnt jar needed. Asked for every block set in the game: one map check when no Kaplan fights.
     */
    public static boolean keptFromBurnt(Level level, BlockPos pos, BlockState next) {
        if (FLOORS.isEmpty() || level.isClientSide()) return false;
        if (!BURNT.equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(next.getBlock()).getNamespace())) return false;
        long now = level.getGameTime();
        for (Floor f : FLOORS.values()) {
            if (f.dimension().equals(level.dimension()) && now - f.seen() <= HELD && now >= f.seen()
                    && f.box().contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) {
                return true;
            }
        }
        return false;
    }

    /** Whether bay i burns. */
    boolean burning(int bay) {
        return bay >= 0 && bay < KaplanArena.BAYS && !fires.get(bay).isEmpty();
    }

    /** The fires standing on bay i (read only). */
    Set<BlockPos> fires(int bay) {
        return java.util.Collections.unmodifiableSet(fires.get(bay));
    }

    boolean dark() {
        return dark;
    }

    /** His foot came down on {@code bay} (-1: a pier): in Dissonant's last phase the bay catches. */
    void footfall(ServerLevel level, int bay) {
        if (him.phase() < FROM_PHASE || !Resonance.dissonant(level.getServer())) return;
        light(level, bay);
    }

    /** Sets bay i alight, if it stands whole and doesn't burn already. True if a fire was set. */
    boolean light(ServerLevel level, int bay) {
        if (dark || bay < 0 || bay >= KaplanArena.BAYS || burning(bay)) return false;
        if (him.bays().state(bay) != SpanBays.Bay.STANDING) return false;
        KaplanArena arena = him.arena();
        Set<BlockPos> set = fires.get(bay);
        for (int[] cell : CELLS) {
            BlockPos at = BlockPos.containing(arena.onBay(bay, cell[0], cell[1]));
            if (!level.getBlockState(at).isAir() || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) {
                continue;
            }
            level.setBlock(at, BaseFireBlock.getState(level, at), Block.UPDATE_ALL);
            set.add(at);
        }
        if (set.isEmpty()) return false;
        burn[bay] = EVERY;
        if (firstLit < 0) firstLit = level.getGameTime();
        Vec3 mid = arena.onBay(bay, 0.0, 0.0);
        level.sendParticles(KaplanEntity.FX.get("ember"), mid.x, mid.y + 0.5, mid.z, 60, KaplanArena.SPAN_HALF / 2.0, 0.4,
                KaplanArena.BAY / 2.0, 0.05);
        BossSound.play(level, mid.x, mid.y, mid.z, "entity.kaplan.vent", SoundSource.BLOCKS, 3.0F, 0.6F);
        return true;
    }

    /** Server, every tick the fight is on: the floor is held fireproof, and each burning bay's fire eats at its keys. */
    void tick(ServerLevel level) {
        FLOORS.put(him.getUUID(), new Floor(level.dimension(), him.arena().floor(), level.getGameTime()));
        if (firstLit >= 0 && !asked && level.getGameTime() - firstLit > PROOF) {
            dark = true; // no fire ever asked: the hook is missing, and real fire would burn the Span
            clear(level);
            return;
        }
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            Set<BlockPos> set = fires.get(b);
            if (set.isEmpty()) continue;
            set.removeIf(p -> !(level.getBlockState(p).getBlock() instanceof BaseFireBlock));
            if (set.isEmpty()) {
                out(level, b); // beaten out, every one
                continue;
            }
            SpanBays.Bay state = him.bays().state(b);
            if (state == SpanBays.Bay.FALLEN || state == SpanBays.Bay.RELAYING) {
                quench(level, b); // the bay went into the lava, fires and all
                continue;
            }
            if (state != SpanBays.Bay.STANDING) continue; // creaking: its last key is gone already
            if (burn[b] == 40) {
                Vec3 mid = him.arena().onBay(b, 0.0, 0.0);
                BossSound.play(level, mid.x, mid.y, mid.z, "entity.kaplan.bay_creak", SoundSource.BLOCKS, 2.0F, 1.2F);
            }
            if (--burn[b] > 0) continue;
            burn[b] = EVERY;
            him.bays().burnKey(level, b);
        }
    }

    /** Every fire out, at once: a leash reset, his death, the hook missing. */
    void clear(ServerLevel level) {
        for (int b = 0; b < KaplanArena.BAYS; b++) quench(level, b);
        FLOORS.remove(him.getUUID());
    }

    private void quench(ServerLevel level, int bay) {
        for (BlockPos p : fires.get(bay)) {
            BlockState state = level.isLoaded(p) ? level.getBlockState(p) : null;
            if (state != null && state.getBlock() instanceof BaseFireBlock) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        fires.get(bay).clear();
        burn[bay] = 0;
    }

    private void out(ServerLevel level, int bay) {
        burn[bay] = 0;
        Vec3 mid = him.arena().onBay(bay, 0.0, 0.0);
        level.sendParticles(KaplanEntity.FX.get("ash"), mid.x, mid.y + 0.5, mid.z, 40, KaplanArena.SPAN_HALF / 2.0, 0.4,
                KaplanArena.BAY / 2.0, 0.02);
        BossSound.play(level, mid.x, mid.y, mid.z, "entity.kaplan.vent", SoundSource.BLOCKS, 1.5F, 1.6F);
    }

    void save(CompoundTag tag) {
        CompoundTag kiln = new CompoundTag();
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            if (fires.get(b).isEmpty()) continue;
            kiln.putLongArray("Fires" + b, fires.get(b).stream().mapToLong(BlockPos::asLong).toArray());
            kiln.putInt("Burn" + b, burn[b]);
        }
        kiln.putBoolean("Dark", dark);
        tag.put("Kiln", kiln);
    }

    void load(CompoundTag tag) {
        CompoundTag kiln = tag.getCompound("Kiln");
        dark = kiln.getBoolean("Dark");
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            fires.get(b).clear();
            for (long p : kiln.getLongArray("Fires" + b)) fires.get(b).add(BlockPos.of(p));
            burn[b] = kiln.getInt("Burn" + b);
        }
    }
}
