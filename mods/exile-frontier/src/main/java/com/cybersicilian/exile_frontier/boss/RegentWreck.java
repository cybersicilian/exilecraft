package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.passive.Passive;
import com.cybersicilian.exile_frontier.boss.passive.Scorch;
import com.cybersicilian.exile_frontier.boss.passive.Tend;
import com.cybersicilian.exile_frontier.boss.passive.Trample;
import com.cybersicilian.exile_frontier.boss.passive.Wake;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Slag Regent as a wrecker (Ian, 2026-12-07: "certain bosses, like the Slag Regent, should be more destructive.
 * Also, bosses should have passive behavior as well"). Its row in {@code docs/bosses/wreck-and-passives.md}:
 * <ul>
 *   <li><b>Blows.</b> The maul's slam dents the floor where it lands; the jump smash digs a stepped crater the size of
 *       its ring, and from the shed on the crater fills with molten slag; the pummel's bonk breaks the block that stops
 *       it (a wall saves you once). Both cut its own forge floor ({@link BossWreck#BUILT}); the bonk breaks no harder
 *       than deepslate and never the court's wall.</li>
 *   <li><b>Passives.</b> It wades through anything softer than stone in its way (Trample); its heat scorches the
 *       ground round it, nylium to netherrack, grass to dirt, snow and ice to nothing and water (Scorch); once shed it
 *       leaves molten footprints (Wake); and at rest it walks its flues in turn and throws each damper open (Tend).</li>
 * </ul>
 * Its flue stacks, the fight's lever, are never touched. Everything mends on a wipe; after a kill only the forge's
 * built stone comes back.
 */
final class RegentWreck {
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    /** The slam and the leap crack its own forge floor and anything to an iron block's hardness. */
    static final BossWreck.Grade FLOOR = new BossWreck.Grade(5.0F, BossWreck.BUILT);
    /** The bonk breaks a wall no harder than deepslate, never its court's. */
    static final BossWreck.Grade BONK = BossWreck.Grade.of(3.0F);
    /** It wades through anything softer than stone: logs, planks, glass, netherrack, leaves. */
    static final BossWreck.Grade WADE = BossWreck.Grade.of(1.4F);
    /** The slam's dent, a share of its ring. */
    private static final double DENT = 0.55;
    private static final double HEAT_RADIUS = 4.5;
    /** At rest it stands this long at each flue. */
    private static final int TEND_DWELL = 60;
    private static final int[][] ONE = {{0, 0}};

    private final SlagRegentEntity regent;

    RegentWreck(SlagRegentEntity regent) {
        this.regent = regent;
        regent.wreck().spare(this::flue);
    }

    /** Its flue stacks, damper and the floor under them: the fight's lever, never broken or scorched. */
    private boolean flue(BlockPos p) {
        for (BlockPos vent : regent.flues().vents()) {
            if (p.getX() == vent.getX() && p.getZ() == vent.getZ() && p.getY() <= vent.getY() + 1
                    && p.getY() >= vent.getY() - RegentFlues.HEIGHT - 1) {
                return true;
            }
        }
        return false;
    }

    List<Passive> passives() {
        List<Passive> out = new ArrayList<>();
        out.add(new Trample(WADE, SoundEvents.DEEPSLATE_BREAK));
        out.add(new Scorch(HEAT_RADIUS, 10, 6, RegentWreck::heat, FX.get("clinker")));
        out.add(new Wake(Wake.gaitFor(regent.getBbWidth()), this::footprint).when(Passive.fromPhase(2)));
        out.add(new Tend(this::posts, TEND_DWELL, 0.8, (boss, level, post) -> stoke(level, post)).when(Passive.resting()));
        return out;
    }

    /** What its heat makes of a block: null leaves it be. */
    static @Nullable BlockState heat(BlockState s) {
        if (s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) return Blocks.AIR.defaultBlockState();
        if (s.is(Blocks.ICE) || s.is(Blocks.FROSTED_ICE)) return Blocks.WATER.defaultBlockState();
        if (s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE)) return Blocks.ICE.defaultBlockState();
        if (s.is(Blocks.CRIMSON_NYLIUM) || s.is(Blocks.WARPED_NYLIUM)) return Blocks.NETHERRACK.defaultBlockState();
        if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.MYCELIUM) || s.is(Blocks.PODZOL) || s.is(Blocks.FARMLAND)
                || s.is(Blocks.MOSS_BLOCK)) {
            return Blocks.DIRT.defaultBlockState();
        }
        if (s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.REPLACEABLE_BY_TREES)
                || s.is(Blocks.CRIMSON_ROOTS) || s.is(Blocks.WARPED_ROOTS) || s.is(Blocks.NETHER_SPROUTS)
                || s.is(Blocks.CRIMSON_FUNGUS) || s.is(Blocks.WARPED_FUNGUS) || s.is(Blocks.MOSS_CARPET)) {
            return Blocks.AIR.defaultBlockState();
        }
        return null;
    }

    /** Shed, each footfall leaves a cell of molten slag, plainly glowing: don't follow in its steps. */
    private void footprint(ServerLevel level, BlockPos foot) {
        for (BlockPos p : RegentSlag.splash(level, foot, ONE)) regent.rememberFire(p);
    }

    /** Where it stands to stoke each flue: the stack's foot, two cells in toward the middle of the four stacks. */
    private List<BlockPos> posts() {
        List<BlockPos> vents = regent.flues().vents();
        List<BlockPos> out = new ArrayList<>();
        if (vents.isEmpty()) return out;
        int sx = 0, sz = 0;
        for (BlockPos vent : vents) {
            sx += vent.getX();
            sz += vent.getZ();
        }
        BlockPos centre = new BlockPos(sx / vents.size(), 0, sz / vents.size());
        for (BlockPos vent : vents) {
            BlockPos foot = vent.below(RegentFlues.HEIGHT);
            out.add(foot.offset(2 * Mth.sign(centre.getX() - foot.getX()), 0, 2 * Mth.sign(centre.getZ() - foot.getZ())));
        }
        return out;
    }

    /** At a flue on its round: the stoke clip, and the damper (or whatever caps the stack) thrown open. */
    private void stoke(ServerLevel level, BlockPos post) {
        BlockPos vent = null;
        for (BlockPos v : regent.flues().vents()) {
            if (vent == null || v.distSqr(post) < vent.distSqr(post)) vent = v;
        }
        if (vent == null) return;
        regent.cue(SlagRegentEntity.STOKE_CUE);
        if (!RegentFlues.draws(level, vent)) RegentFlues.blowOpen(level, vent);
    }

    /** The slam's dent where the maul came down: a shallow cut into the floor, slag in it once shed. */
    void dent(ServerLevel level, Vec3 at, double radius) {
        fill(level, regent.wreck().crater(level, at, Math.max(1.2, radius * DENT), 1, FLOOR));
    }

    /** The jump smash's crater: two deep at the middle, stepped so it can be climbed out of, slag in it once shed. */
    void crater(ServerLevel level, Vec3 at, double radius) {
        List<BlockPos> open = regent.wreck().crater(level, at, radius, 2, FLOOR);
        if (!open.isEmpty()) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 2.5F, 0.5F);
            level.sendParticles(FX.get("clinker"), at.x, at.y + 0.3, at.z, 30, radius * 0.4, 0.3, radius * 0.4, 0.2);
        }
        fill(level, open);
    }

    private void fill(ServerLevel level, List<BlockPos> open) {
        if (regent.phase() < 2) return;
        for (BlockPos p : open) footprint(level, p);
    }

    /** The bonk met a wall at {@code wall}: it breaks, two high, if it is soft enough. True if any of it went. */
    boolean breach(ServerLevel level, BlockPos wall) {
        boolean low = regent.wreck().smash(level, wall, BONK);
        boolean high = regent.wreck().smash(level, wall.above(), BONK);
        if (low || high) {
            level.playSound(null, wall, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 2.0F, 0.7F);
            level.sendParticles(FX.get("clinker"), wall.getX() + 0.5, wall.getY() + 1.0, wall.getZ() + 0.5, 20, 0.5, 0.6,
                    0.5, 0.2);
        }
        return low || high;
    }
}
