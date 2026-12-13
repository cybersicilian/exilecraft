package com.cybersicilian.exile_core.contamination;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile.rules.world.Contamination.Kind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * The live land contamination (#2524, docs/plans/hbm-port.md § 2.2): reads and writes {@link ContaminationData} on
 * the clock, and the decontaminate verbs. Whatever contaminates (a meltdown, a spilled drum, fallout) calls
 * {@link #add}; {@code body/AreaExposure} reads {@link #at} as it reads pollution, and the Geiger counter hears it.
 *
 * <p>Decontaminate: <b>scrape</b> (break a column's topsoil, {@link #TOPSOIL}: each column once takes
 * {@link Contamination#scrapeShare} of the chunk's level, carried off in the dropped block as
 * {@link ContaminationRegistry#LOAD}; bury it below Y 0 or keep it in a container, since placed above Y 0 it
 * contaminates that chunk again), <b>wash</b> (rain
 * on the chunk, or a sprinkler in it, {@link #WASHERS}: two in-game days of it halve the level) or <b>wait</b> (the
 * half-life of its {@link Kind}).
 */
public final class LandContamination {
    private LandContamination() {}

    /** Blocks whose top layer carries a chunk's contamination off when dug ({@code #exile_core:contamination/topsoil}). */
    public static final TagKey<Block> TOPSOIL = tag("contamination/topsoil");
    /** Block entities that wash the chunk they stand in, as rain does ({@code #exile_core:contamination/washers}). */
    public static final TagKey<Block> WASHERS = tag("contamination/washers");
    /**
     * Tests that say a washer is standing idle (a machine out of power or water, #2889), registered by compat code that
     * knows the machine; a washer counts unless one of them holds. Sprinklers register none and always count.
     */
    private static final List<Predicate<BlockEntity>> IDLE = new CopyOnWriteArrayList<>();
    /** How far under the column's top a topsoil block may lie and still count as its top layer. */
    static final int TOP_LAYER = 2;

    /** Ticks for {@link #now}; the game clock until the sim core's unattended clock installs itself (#2364). */
    private static volatile ToLongFunction<ServerLevel> clock = ServerLevel::getGameTime;

    /** Replaces the clock decay is reckoned on (a clock that runs on while the server is off, #2364). */
    public static void installClock(ToLongFunction<ServerLevel> next) {
        clock = next == null ? ServerLevel::getGameTime : next;
    }

    public static long now(ServerLevel level) { return clock.applyAsLong(level); }

    public static long chunk(BlockPos pos) { return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4); }

    /** The contamination of the chunk holding {@code pos} now. */
    public static double at(ServerLevel level, BlockPos pos) {
        return ContaminationData.get(level).level(chunk(pos), now(level));
    }

    /** Contaminates the chunk holding {@code pos} with {@code amount} of {@code kind}. */
    public static void add(ServerLevel level, BlockPos pos, Kind kind, double amount) {
        ContaminationData.get(level).add(chunk(pos), kind, amount, now(level));
    }

    /**
     * Scrapes the topsoil at {@code pos} ({@code state} is what stood there): when it is a {@link #TOPSOIL} block in
     * its column's top layer and that column of a contaminated chunk is not yet scraped, takes
     * {@link Contamination#scrapeShare} of the chunk's level and returns it (what the dug block carries off); else 0.
     */
    public static double scrape(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(TOPSOIL)) return 0;
        ContaminationData data = ContaminationData.get(level);
        long chunk = chunk(pos);
        long now = now(level);
        if (data.level(chunk, now) <= 0) return 0;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 1;
        if (pos.getY() < top - TOP_LAYER) return 0;
        if (!data.scrape(chunk, pos.getX(), pos.getZ())) return 0;
        return data.scale(chunk, 1 - Contamination.scrapeShare(), now);
    }

    /** Washes {@code chunk} for {@code seconds} of rain or sprinkling; returns what washed off. */
    public static double wash(ServerLevel level, long chunk, double seconds) {
        return ContaminationData.get(level).scale(chunk, Contamination.washFactor(seconds), now(level));
    }

    /** Registers a test that says a washer machine is idle and washes nothing (compat/voltaic's fallout scrubber, #2889). */
    public static void washerIdle(Predicate<BlockEntity> idle) {
        IDLE.add(idle);
    }

    private static boolean idle(BlockEntity be) {
        for (Predicate<BlockEntity> p : IDLE) if (p.test(be)) return true;
        return false;
    }

    /** Whether the loaded {@code chunk} is being washed now: rain on its middle column, or a running washer in it. */
    static boolean wet(ServerLevel level, LevelChunk chunk) {
        ChunkPos cp = chunk.getPos();
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, cp.getMiddleBlockPosition(0));
        if (Sky.wetFromSky(level, top)) return true;
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            if (be.getBlockState().is(WASHERS) && !idle(be)) return true;
        }
        return false;
    }

    /** What one item of {@code stack} carries ({@link ContaminationRegistry#LOAD}), 0 for clean. */
    public static double load(ItemStack stack) {
        Double v = stack.get(ContaminationRegistry.LOAD.get());
        return v == null ? 0 : v;
    }

    /** All the contamination {@code player} carries in scraped soil (every slot, by count). */
    public static double carried(Player player) {
        Inventory inv = player.getInventory();
        double sum = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) sum += load(s) * s.getCount();
        }
        return sum;
    }

    /**
     * Puts {@code total} on {@code stack}, shared by its count ({@link Contamination#batchShare}): under
     * {@link Contamination#FLOOR} in all an item stays clean, and a hot input spread thinner keeps the floor (#2822).
     */
    static void carry(ItemStack stack, double total) {
        if (stack.isEmpty()) return;
        double each = Contamination.batchShare(total, stack.getCount());   // a hot input never rounds away (#2822)
        if (each > 0) stack.set(ContaminationRegistry.LOAD.get(), load(stack) + each);
    }

    /** Eating one item of {@code eaten} doses its load as radiation exposure (#2767); nothing worn cuts it, it is inside you. */
    public static void eat(ServerPlayer player, ItemStack eaten) {
        double dose = Contamination.eatenDose(load(eaten));
        if (dose > 0) ExileBody.expose(player, Sickness.RADIATION_SICKNESS, dose);
    }

    /** Puts what {@code ingredients} carried (one item each) on {@code made}, shared by its count: bread from hot wheat. */
    public static void carryFrom(ItemStack made, Iterable<ItemStack> ingredients) {
        if (made.isEmpty() || load(made) > 0) return;
        double total = 0;
        for (ItemStack in : ingredients) total += load(in);
        if (total > 0) carry(made, total);
    }

    /**
     * The load {@code taken} carried in all, each stack by its count: what a cooking station reads as it takes its
     * ingredients, to put on the dish when it is done ({@link #carryBatch}, #2797).
     */
    public static double total(Iterable<ItemStack> taken) {
        double sum = 0;
        for (ItemStack s : taken) sum += load(s) * s.getCount();
        return sum;
    }

    /**
     * A batch of {@code made} items carrying {@code total} in all has just joined {@code stack} (already grown by it):
     * the stack's whole load is pooled evenly over its items, so a hot potato baked onto clean ones shares its load and
     * the output never splits by load (#2797). Under {@link Contamination#FLOOR} an item is clean.
     */
    public static void carryBatch(ItemStack stack, double total, int made) {
        if (stack.isEmpty() || made <= 0 || (total <= 0 && load(stack) <= 0)) return;
        double all = load(stack) * Math.max(0, stack.getCount() - made) + total;
        stack.remove(ContaminationRegistry.LOAD.get());
        carry(stack, all);
    }

    /**
     * Two stacks of a kind about to merge by a station's own move (a pot's meal into its output slot): both take their
     * joint average load, so the load is kept whatever share of {@code a} moves (#2811); a hot item into many clean ones
     * keeps the floor ({@link Contamination#batchShare}, #2822).
     */
    public static void level(ItemStack a, ItemStack b) {
        double la = load(a), lb = load(b);
        int n = a.getCount() + b.getCount();
        if (la == lb || n <= 0) return;
        double each = Contamination.batchShare(la * a.getCount() + lb * b.getCount(), n);
        for (ItemStack s : new ItemStack[] {a, b}) {
            s.remove(ContaminationRegistry.LOAD.get());
            if (each > 0 && !s.isEmpty()) s.set(ContaminationRegistry.LOAD.get(), each);
        }
    }

    /**
     * {@code stack} without its load, for a station's "same as my output?" check (a copy when it carries one): hot and
     * clean food of a kind still stack in a furnace or pot, which pools the load ({@link #carryBatch}) (#2797).
     */
    public static ItemStack unloaded(ItemStack stack) {
        if (!stack.has(ContaminationRegistry.LOAD.get())) return stack;
        ItemStack copy = stack.copy();
        copy.remove(ContaminationRegistry.LOAD.get());
        return copy;
    }

    /**
     * The livestock of a loaded chunk at {@code contamination} sicken (#2767): slowed for {@code ticks} by
     * {@link Contamination#livestockSlowness}, and each builds a body load toward the land's ({@link GrazeDose}, #2798)
     * that its meat carries wherever it dies. Returns how many it slowed.
     */
    static int graze(ServerLevel level, long chunk, double contamination, int ticks) {
        int amp = Contamination.livestockSlowness(contamination);
        if (amp < 0) return 0;
        ChunkPos cp = new ChunkPos(chunk);
        AABB box = new AABB(cp.getMinBlockX(), level.getMinBuildHeight(), cp.getMinBlockZ(),
                cp.getMaxBlockX() + 1, level.getMaxBuildHeight(), cp.getMaxBlockZ() + 1);
        int n = 0;
        long now = now(level);
        for (Mob a : level.getEntitiesOfClass(Mob.class, box, GrazeDose::bodied)) {   // modded livestock too (#2822)
            a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, amp, true, true));
            GrazeDose.graze(a, contamination, now, ticks);
            n++;
        }
        return n;
    }

    /** Chunk contamination level above which grass, dirt and logs turn into Nuclear Science's irradiated forms (#2889). */
    public static final double IRRADIATE_THRESHOLD = 10.0;
    private static final ResourceLocation IRR_GRASS = ResourceLocation.fromNamespaceAndPath("nuclearscience", "irradiatedblockgrass");
    private static final ResourceLocation IRR_SOIL = ResourceLocation.fromNamespaceAndPath("nuclearscience", "irradiatedblocksoil");
    private static final ResourceLocation IRR_WOOD = ResourceLocation.fromNamespaceAndPath("nuclearscience", "irradiatedblockpetrifiedwood");

    /**
     * Turns a handful of surface grass, dirt and tree logs in {@code chunk} into Nuclear Science's irradiated ground
     * blocks when {@code contamination} is at or above {@link #IRRADIATE_THRESHOLD} (#2889). No-op when Nuclear Science
     * is absent. Returns how many blocks changed.
     */
    static int irradiate(ServerLevel level, LevelChunk chunk, double contamination) {
        if (contamination < IRRADIATE_THRESHOLD) return 0;
        var reg = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        Block grass = reg.getOptional(IRR_GRASS).filter(b -> b != net.minecraft.world.level.block.Blocks.AIR).orElse(null);
        Block soil = reg.getOptional(IRR_SOIL).filter(b -> b != net.minecraft.world.level.block.Blocks.AIR).orElse(null);
        Block wood = reg.getOptional(IRR_WOOD).filter(b -> b != net.minecraft.world.level.block.Blocks.AIR).orElse(null);
        if (grass == null && soil == null && wood == null) return 0;
        ChunkPos cp = chunk.getPos();
        int samples = contamination >= 100.0 ? 8 : 4;
        int changed = 0;
        for (int i = 0; i < samples; i++) {
            int x = cp.getMinBlockX() + level.getRandom().nextInt(16);
            int z = cp.getMinBlockZ() + level.getRandom().nextInt(16);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            if (y < level.getMinBuildHeight()) continue;
            changed += irradiateAt(level, new BlockPos(x, y, z), grass, soil, wood);
        }
        return changed;
    }

    /** Applies the irradiated-ground substitution to one surface column (and logs above it); returns blocks changed. */
    static int irradiateAt(ServerLevel level, BlockPos surface, Block irrGrass, Block irrSoil, Block irrWood) {
        int changed = 0;
        BlockState st = level.getBlockState(surface);
        if (irrGrass != null && st.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) {
            level.setBlock(surface, irrGrass.defaultBlockState(), Block.UPDATE_CLIENTS);
            changed++;
        } else if (irrSoil != null && (st.is(net.minecraft.world.level.block.Blocks.DIRT)
                || st.is(net.minecraft.world.level.block.Blocks.COARSE_DIRT)
                || st.is(net.minecraft.world.level.block.Blocks.PODZOL)
                || st.is(net.minecraft.world.level.block.Blocks.MYCELIUM)
                || st.is(net.minecraft.world.level.block.Blocks.ROOTED_DIRT))) {
            level.setBlock(surface, irrSoil.defaultBlockState(), Block.UPDATE_CLIENTS);
            changed++;
        }
        if (irrWood != null) {
            for (int dy = 0; dy <= 5; dy++) {
                BlockPos at = surface.above(dy);
                if (level.getBlockState(at).is(net.minecraft.tags.BlockTags.LOGS)) {
                    level.setBlock(at, irrWood.defaultBlockState(), Block.UPDATE_CLIENTS);
                    changed++;
                }
            }
        }
        return changed;
    }

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }
}
