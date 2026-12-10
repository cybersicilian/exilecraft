package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossWreck;
import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.List;
import net.minecraft.core.registries.Registries;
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
 * ({@code RegentWreck}); Kaplan and Vohr Ym Terat take theirs in their own files. Every passive here is shown (its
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
     * dust running out from it; in the fight its tolls shiver the ground the same way, nothing changing.
     */
    public static List<Passive> tollingRing(FrontierBoss boss) {
        BossParticles.Set fx = fx("tolling_ring");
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
                Shed.of(fx.get("dust"), 60, 24).from(Shed.From.RING, 4.0).when(Passive.fighting()),
                Shed.of(fx.get("flake"), 60, 6).when(Passive.fighting()));
    }

    /**
     * The Ooze Regent (light): in the fight it dissolves leaves, plants, wool and carpet it slides over (so a wipe mends them); at rest
     * it sips its pool (bubbles round it); in the fight it leaves a plainly wet trail of drips where it slid.
     */
    public static List<Passive> oozeRegent(FrontierBoss boss) {
        BossParticles.Set fx = fx("ooze_regent");
        double reach = boss.getBbWidth() * 0.5 + 0.5;
        return List.of(
                new Scorch(reach, 5, 6, PassiveRows::dissolve, fx.get("drip")).when(Passive.fighting()),
                Shed.of(fx.get("bubble"), 20, 6).from(Shed.From.FEET, 0.0).when(Passive.resting()),
                new Wake(Wake.gaitFor(boss.getBbWidth()), (level, foot) -> Shed.puff(level, fx.get("drip"), foot, 4))
                        .when(Passive.fighting()));
    }

    /** What the Ooze Regent's gel eats: null leaves it be. */
    static @Nullable BlockState dissolve(BlockState s) {
        if (s.getBlock() instanceof DoublePlantBlock) return null; // its other half would go unmended
        boolean soft = s.is(BlockTags.LEAVES) || s.is(BlockTags.WOOL) || s.is(BlockTags.WOOL_CARPETS)
                || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.REPLACEABLE);
        return soft ? Blocks.AIR.defaultBlockState() : null;
    }

    /**
     * The Splinter Matriarch (wreck none): at rest she spins, silk drifting round her; in the fight shed splinters
     * glint and chime where they land.
     */
    public static List<Passive> splinterMatriarch(FrontierBoss boss) {
        BossParticles.Set fx = fx("splinter_matriarch");
        return List.of(
                Shed.of(fx.get("silk"), 30, 4).when(Passive.resting()),
                Shed.of(fx.get("glint"), 40, 5).from(Shed.From.FEET, 0.0)
                        .sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F).when(Passive.fighting()));
    }

    /**
     * The Thrummother (wreck none; her comb is boss-proof): at rest the hive works, wax and workers round her; in the
     * fight her hum warms the comb and honey drips from the dome over her.
     */
    public static List<Passive> thrummother(FrontierBoss boss) {
        BossParticles.Set fx = fx("thrummother");
        return List.of(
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
     * The Foundry Keeper (wreck none: its hall is Foundry stone): at rest its cast hisses in the quench, steam rising;
     * in the fight its heat shows in the floor, flaring round its feet.
     */
    public static List<Passive> foundryKeeper(FrontierBoss boss) {
        BossParticles.Set fx = fx("foundry_keeper");
        return List.of(
                Shed.of(fx.get("steam"), 80, 6).sound(SoundEvents.FIRE_EXTINGUISH, 0.6F).when(Passive.resting()),
                Shed.of(fx.get("flare"), 20, 5).from(Shed.From.FEET, 0.0).when(Passive.fighting()));
    }

    /** How far the Gale Orrery's gusts blow candles out. */
    private static final double GUST_REACH = 12.0;

    /**
     * The Gale Orrery (light): its wind strips leaves, snow layers and loose plants round it, and blows out the candles
     * within its rings (torches stay; campfires, which hold a block entity, the wreck never touches); at rest motes
     * drift round its turning rings.
     */
    public static List<Passive> galeOrrery(FrontierBoss boss) {
        BossParticles.Set fx = fx("gale_orrery");
        return List.of(
                new Scorch(6.0, 10, 4, PassiveRows::strip, fx.get("gale")).when(Passive.fighting()),
                new Scorch(GUST_REACH, 10, 12, PassiveRows::snuff, fx.get("gale")).when(Passive.fighting()),
                Shed.of(fx.get("mote"), 40, 4).when(Passive.resting()));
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
     * The Selenarch (light; its charges' breaks are its blows', not a passive): at rest it stands as a statue, dust
     * sloughing from it; in the fight each step throws up regolith dust that hangs in the low gravity.
     */
    public static List<Passive> selenarch(FrontierBoss boss) {
        BossParticles.Set fx = fx("selenarch");
        return List.of(
                Shed.of(fx.get("regolith_arc"), 60, 2).when(Passive.resting()),
                new Wake(Wake.gaitFor(boss.getBbWidth()),
                        (level, foot) -> Shed.puff(level, fx.get("regolith_arc"), foot, 6)).when(Passive.fighting()));
    }
}
