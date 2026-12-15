package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossWreck;
import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/**
 * The built bosses' rows of {@code docs/bosses/wreck-and-passives.md} § The roster (#2717), one method a boss, so each
 * entity's {@code passiveList()} is one line and the rows read side by side. The Slag Regent keeps its own
 * ({@code RegentWreck}); Kaplan takes his in his own files. Every passive here is shown (its
 * boss's own particles) and none deals damage; the light wreckers' ground changes go through {@code wreck()}, so they
 * mend with the rest.
 */
public final class PassiveRows {
    /** What the Mossback Engine rolls through: plants, fences and saplings, nothing harder. */
    public static final TagKey<Block> MOSSBACK_ROLLS = TagKey.create(Registries.BLOCK,
            ExileFrontier.id("mossback_rolls"));
    /** Only the blocks its tag names: no hardness of its own lets anything else go. */
    private static final BossWreck.Grade ROLLS = new BossWreck.Grade(-1.0F, MOSSBACK_ROLLS);

    private PassiveRows() {
    }

    private static BossParticles.Set fx(String boss) {
        return BossParticles.of(boss);
    }

    /**
     * The Tolling Ring (wreck none): at rest it tolls the hour, once a game hour, heard across its valley, a ring of
     * dust running out from it; in the fight each toll it strikes shivers the ground the same way, nothing changing.
     */
    public static List<Passive> tollingRing(FrontierBoss boss, IntSupplier tolls) {
        BossParticles.Set fx = fx("tolling_ring");
        int[] heard = {tolls.getAsInt()};
        // Each toll it strikes in the fight ({@code tolls} counts them) shivers the ground once, as it lands.
        Passive shiver = (b, level, stance) -> {
            int now = tolls.getAsInt();
            if (now == heard[0]) return;
            heard[0] = now;
            Shed.of(fx.get("dust"), 1, 24).from(Shed.From.RING, 4.0).tick(b, level, stance);
            Shed.of(fx.get("flake"), 1, 6).tick(b, level, stance);
        };
        long[] hour = {Long.MIN_VALUE};
        Passive toll = (b, level, stance) -> {
            long now = level.getDayTime() / 1000L;
            if (now == hour[0]) return;
            boolean first = hour[0] == Long.MIN_VALUE;
            hour[0] = now;
            if (first) return; // the hour it was loaded in has already been tolled
            b.playSound(SoundEvents.BELL_BLOCK, 6.0F, 0.6F);
            Shed.of(fx.get("dust"), 1, 24).from(Shed.From.RING, 4.0).tick(b, level, stance);
        };
        return List.of(
                toll.when(Passive.resting()),
                shiver.when(Passive.fighting()));
    }

    /**
     * The Ooze Regent (light): in the fight it dissolves leaves, plants, wool and carpet it slides over (so a wipe mends them); at rest
     * it sips its pool (bubbles round it); in the fight it leaves a plainly wet gel trail where it slid, which slows
     * whoever stands on it and dries in {@link GelTrail#LASTS} ticks.
     */
    public static List<Passive> oozeRegent(FrontierBoss boss) {
        BossParticles.Set fx = fx("ooze_regent");
        double reach = boss.getBbWidth() * 0.5 + 0.5;
        return List.of(
                new Scorch(reach, 5, 6, PassiveRows::dissolve, fx.get("drip")).when(Passive.fighting()),
                Shed.of(fx.get("bubble"), 20, 6).from(Shed.From.FEET, 0.0).when(Passive.resting()),
                new GelTrail(reach, fx.get("drip")).when(Passive.fighting()));
    }

    /** What the Ooze Regent's gel eats: null leaves it be. */
    static @Nullable BlockState dissolve(BlockState s) {
        if (s.getBlock() instanceof DoublePlantBlock) return null; // its other half would go unmended
        boolean soft = s.is(BlockTags.LEAVES) || s.is(BlockTags.WOOL) || s.is(BlockTags.WOOL_CARPETS)
                || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.REPLACEABLE);
        return soft ? Blocks.AIR.defaultBlockState() : null;
    }

    /** How often the Matriarch sheds a splinter that takes, and the most clusters one fight lays. */
    private static final int CLUSTER_EVERY = 100, CLUSTERS = 16;

    /**
     * The Splinter Matriarch (wreck none: the clusters are hers, and go with a wipe): at rest she spins, silk drifting
     * round her; in the fight shed splinters glint and chime, and now and then one lands as a small crystal cluster.
     */
    public static List<Passive> splinterMatriarch(FrontierBoss boss, Predicate<BlockPos> spare) {
        BossParticles.Set fx = fx("splinter_matriarch");
        int[] laid = {0};
        // A shed splinter lands as a small chiming cluster on open floor near her, never where {@code spare} says
        // (by a peg, on a terrace): through her wreck, so a wipe clears them; at most CLUSTERS a fight.
        Passive clusters = (b, level, stance) -> {
            if (b.tickCount % CLUSTER_EVERY != 0 || laid[0] >= CLUSTERS || !b.wreck().griefs(level)) return;
            double a = b.getRandom().nextDouble() * Mth.TWO_PI, r = 2.0 + b.getRandom().nextDouble() * 4.0;
            BlockPos p = BlockPos.containing(b.getX() + Math.cos(a) * r, b.getY() + 0.5, b.getZ() + Math.sin(a) * r);
            for (int down = 0; down < 6 && level.getBlockState(p.below()).isAir(); down++) p = p.below();
            if (!level.getBlockState(p).isAir() || spare.test(p)
                    || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                return;
            }
            if (b.wreck().lay(level, p, Blocks.SMALL_AMETHYST_BUD.defaultBlockState())) {
                laid[0]++;
                level.sendParticles(fx.get("glint"), p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
                level.playSound(null, p, SoundEvents.AMETHYST_CLUSTER_PLACE, net.minecraft.sounds.SoundSource.HOSTILE, 1.0F, 1.2F);
            }
        };
        Passive counted = new Passive() {
            @Override
            public void tick(FrontierBoss b, net.minecraft.server.level.ServerLevel level, Stance stance) {
                clusters.tick(b, level, stance);
            }

            @Override
            public void end(FrontierBoss b, net.minecraft.server.level.ServerLevel level, boolean won) {
                laid[0] = 0;
            }
        };
        return List.of(
                counted.when(Passive.fighting()),
                Shed.of(fx.get("silk"), 30, 4).when(Passive.resting()),
                Shed.of(fx.get("glint"), 40, 5).from(Shed.From.FEET, 0.0)
                        .sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F).when(Passive.fighting()));
    }

    /**
     * The Thrummother (wreck none; her comb is boss-proof): at rest the hive works, wax and workers round her, and
     * patches the {@code comb} posts in turn; in the
     * fight her hum warms the comb and honey drips from the dome over her.
     */
    public static List<Passive> thrummother(FrontierBoss boss, Supplier<List<BlockPos>> comb) {
        BossParticles.Set fx = fx("thrummother");
        return List.of(
                // The hive's round of the comb at rest: every 80 ticks the workers patch the next post, wax and workers
                // rising there. She stays where she is: it is the hive's chore, not hers.
                ((Passive) (b, level, stance) -> {
                    List<BlockPos> posts = comb.get();
                    if (b.tickCount % 80 != 0 || posts.isEmpty()) return;
                    BlockPos post = posts.get(Math.floorMod(b.tickCount / 80, posts.size()));
                    Shed.puff(level, fx.get("wax"), post, 10);
                    Shed.puff(level, fx.get("worker"), post, 6);
                    level.playSound(null, post, SoundEvents.BEEHIVE_WORK, net.minecraft.sounds.SoundSource.HOSTILE, 1.0F, 0.9F);
                }).when(Passive.resting()),
                Shed.of(fx.get("wax"), 40, 4).when(Passive.resting()),
                Shed.of(fx.get("worker"), 30, 3).sound(SoundEvents.BEEHIVE_WORK, 0.8F).when(Passive.resting()),
                Shed.of(fx.get("honey"), 30, 3).from(Shed.From.TOP, 0.0).sound(SoundEvents.BEEHIVE_DRIP, 0.6F)
                        .when(Passive.fighting()));
    }

    /**
     * The Mossback Engine (light): it rolls through plants, fences and saplings ({@link #MOSSBACK_ROLLS}); at rest it
     * sleeps with its whistles puffing; in the fight moss sloughs off its back as it walks until the Burn-off.
     */
    public static List<Passive> mossbackEngine(FrontierBoss boss, java.util.function.BooleanSupplier burned) {
        BossParticles.Set fx = fx("mossback_engine");
        return List.of(
                new Trample(ROLLS, SoundEvents.GRASS_BREAK),
                Shed.of(fx.get("steam"), 40, 4).from(Shed.From.TOP, 0.0).when(Passive.resting()),
                Shed.of(fx.get("moss"), 10, 3).moving()
                        .when((b, stance) -> stance == Stance.FIGHT && !burned.getAsBoolean()));
    }

    /**
     * The Foundry Keeper (wreck none: its hall is Foundry stone): at rest it walks its round of the {@code bench}
     * posts, pouring at each, and its cast hisses in the quench, steam rising;
     * in the fight its heat shows in the floor, flaring round its feet.
     */
    public static List<Passive> foundryKeeper(FrontierBoss boss, Supplier<List<BlockPos>> bench) {
        BossParticles.Set fx = fx("foundry_keeper");
        return List.of(
                // Its round at rest, bench to basin: it pours at one post and the cast hisses in the quench at the next.
                new Tend(bench, 100, 0.5, (b, level, post) -> {
                    Shed.puff(level, fx.get("spatter"), post.above(), 8);
                    Shed.puff(level, fx.get("steam"), post, 12);
                    b.playSound(SoundEvents.LAVA_EXTINGUISH, 0.8F, 0.8F);
                }),
                Shed.of(fx.get("steam"), 80, 6).sound(SoundEvents.FIRE_EXTINGUISH, 0.6F).when(Passive.resting()),
                Shed.of(fx.get("flare"), 20, 5).from(Shed.From.FEET, 0.0).when(Passive.fighting()));
    }

    /** How far the Gale Orrery's gusts blow candles out. */
    private static final double GUST_REACH = 12.0;

    /**
     * The Gale Orrery (light): its wind strips leaves, snow layers and loose plants round it, and blows out the candles
     * and campfires within its rings (torches stay). A campfire holds a block entity, which the wreck never touches, so
     * it is put out in place and stays out after a wipe: relighting it is a flint's work. At rest motes drift round
     * its turning rings.
     */
    public static List<Passive> galeOrrery(FrontierBoss boss) {
        BossParticles.Set fx = fx("gale_orrery");
        return List.of(
                new Scorch(6.0, 10, 4, PassiveRows::strip, fx.get("gale")).when(Passive.fighting()),
                new Scorch(GUST_REACH, 10, 12, PassiveRows::snuff, fx.get("gale")).when(Passive.fighting()),
                campfires(fx).when(Passive.fighting()),
                Shed.of(fx.get("mote"), 40, 4).when(Passive.resting()));
    }

    /** Every 10 ticks, 12 cells within the gusts' reach: a lit campfire there is blown out where it stands. */
    private static Passive campfires(BossParticles.Set fx) {
        return (b, level, stance) -> {
            if (b.tickCount % 10 != 0 || !b.wreck().griefs(level)) return;
            for (int i = 0; i < 12; i++) {
                double a = b.getRandom().nextDouble() * Mth.TWO_PI, r = Math.sqrt(b.getRandom().nextDouble()) * GUST_REACH;
                BlockPos p = b.blockPosition().offset(Mth.floor(Math.cos(a) * r), b.getRandom().nextInt(4) - 2,
                        Mth.floor(Math.sin(a) * r));
                BlockState s = level.getBlockState(p);
                if (!s.is(BlockTags.CAMPFIRES) || !s.hasProperty(BlockStateProperties.LIT) || !s.getValue(BlockStateProperties.LIT)) {
                    continue;
                }
                level.setBlock(p, s.setValue(BlockStateProperties.LIT, false), 3);
                level.sendParticles(fx.get("gale"), p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.01);
                level.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 1.4F);
            }
        };
    }

    /** What the Orrery's wind strips: null leaves it be. */
    static @Nullable BlockState strip(BlockState s) {
        if (s.getBlock() instanceof DoublePlantBlock) return null;
        boolean loose = s.is(BlockTags.LEAVES) || s.is(Blocks.SNOW) || s.is(BlockTags.FLOWERS)
                || s.is(BlockTags.REPLACEABLE);
        return loose ? Blocks.AIR.defaultBlockState() : null;
    }

    /** A lit candle (or candle cake) blown out: null leaves it be. */
    static @Nullable BlockState snuff(BlockState s) {
        boolean candle = s.is(BlockTags.CANDLES) || s.is(BlockTags.CANDLE_CAKES);
        if (!candle || !s.hasProperty(BlockStateProperties.LIT) || !s.getValue(BlockStateProperties.LIT)) return null;
        return s.setValue(BlockStateProperties.LIT, false);
    }

    /**
     * The Selenarch (light; its charges break placed blocks through its own {@code SelenarchGuard.smash}, a blow's work
     * and not a passive): at rest it stands as a statue, dust
     * sloughing from it; in the fight each step throws up regolith dust that hangs in the low gravity.
     */
    public static List<Passive> selenarch(FrontierBoss boss) {
        BossParticles.Set fx = fx("selenarch");
        return List.of(
                Shed.of(fx.get("regolith_arc"), 60, 2).when(Passive.resting()),
                new Wake(Wake.gaitFor(boss.getBbWidth()),
                        (level, foot) -> Shed.puff(level, fx.get("regolith_arc"), foot, 6)).when(Passive.fighting()));
    }

    /**
     * Vohr Ym Terat (wreck none: lights-out is an attack): at rest she rehearses alone on her stage, motes turning in
     * her key light and gilt falling from her; in the fight the seats of the dead applaud a reap that takes someone
     * ({@link #applause}, called by her reap) and keep silent at one that takes no one.
     */
    public static List<Passive> vohrYmTerat(FrontierBoss boss) {
        BossParticles.Set fx = fx("vohr_ym_terat");
        return List.of(
                Shed.of(fx.get("mote"), 30, 4).from(Shed.From.TOP, 0.0).when(Passive.resting()),
                Shed.of(fx.get("gilt"), 80, 3).from(Shed.From.FEET, 0.0).when(Passive.resting()));
    }

    /** How far out from her the tiers of seats run, and how many pairs of hands clap. */
    private static final double SEATS_FROM = 9.0, SEATS_TO = 15.0;
    private static final int HANDS = 14;

    /**
     * The seats of the dead applaud (Vohr's row): a ripple of clapping round the tiers, each pair of hands a puff of
     * her gilt and a clap of her own, quieter the more there are. Shown and heard, and it does nothing else.
     */
    public static void applause(FrontierBoss boss, net.minecraft.server.level.ServerLevel level) {
        BossParticles.Set fx = fx("vohr_ym_terat");
        for (int i = 0; i < HANDS; i++) {
            double a = boss.getRandom().nextDouble() * Mth.TWO_PI;
            double r = SEATS_FROM + boss.getRandom().nextDouble() * (SEATS_TO - SEATS_FROM);
            double x = boss.getX() + Math.cos(a) * r, z = boss.getZ() + Math.sin(a) * r, y = boss.getY() + 0.5 + (r - SEATS_FROM) * 0.4;
            level.sendParticles(fx.get("gilt"), x, y + 1.0, z, 4, 0.2, 0.2, 0.2, 0.02);
            if (i % 2 == 0) {
                com.cybersicilian.exile_frontier.boss.fx.BossSound.play(level, new net.minecraft.world.phys.Vec3(x, y, z),
                        "entity.vohr_ym_terat.clap", 0.5F, 1.4F + boss.getRandom().nextFloat() * 0.5F);
            }
        }
    }
}
