package com.cybersicilian.exile_core.stealth;

import com.cybersicilian.exile.rules.stealth.Glimpse;
import com.cybersicilian.exile.rules.stealth.Notice;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.Sight;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The real {@link Sight} (#1429): measures a {@link Glimpse} from the world and lets {@link Notice} judge it. Light is
 * read at the target's eyes; the sky's share follows the time of day, the weather and the moon's phase. Cover is three
 * lines from the observer's eyes to the target's feet, middle and eyes: an opaque block stops a line, leaves and
 * plants thin it, glass leaves it clear. A player Vanish hides is unseen by everyone.
 */
final class WorldSight implements Sight {
    /** Lines drawn to the target: near its feet, its middle and its eyes, as shares of its height. */
    private static final double[] HEIGHTS = {0.15, 0.5, 0.9};
    /** How much one leafy or plant block thins a line. */
    private static final double LEAF = 0.35;
    private static final double REACH = Math.max(Notice.SIGHT_RANGE, Notice.HEARING_RANGE);

    @Override
    public double noticed(LivingEntity observer, LivingEntity target) {
        if (observer == target) return 1;
        if (target instanceof net.minecraft.server.level.ServerPlayer p
                && com.cybersicilian.exile_core.skills.VampireSight.unseen(observer, p)) return 0;
        if (observer.level() != target.level() || !target.isAlive()) return 0;
        if (target instanceof net.minecraft.world.entity.player.Player player
                && com.cybersicilian.exile_core.skills.Disguises.recognizes(observer, player)
                && observer.distanceToSqr(target) <= 64) return 1;
        if (Stealth.vanished(target) || target instanceof net.minecraft.world.entity.player.Player player
                && com.cybersicilian.exile_core.skills.ShadowSense.unmarked(observer, player)) return 0;
        Vec3 eyes = observer.getEyePosition();
        double distance = eyes.distanceTo(target.getEyePosition());
        if (distance > REACH) return 0;
        if (com.cybersicilian.exile_core.explosive.Lingering.hides(target.level(), eyes, target.getEyePosition())) return 0;   // a smoke bomb's cloud
        // Every damp (gem bonuses, cloaks, the Sneaking skill) lands here, so crime, pickpocketing, hostiles and the
        // stealth eye all read the same figure.
        return Notice.of(glimpse(observer, target, eyes, distance)) * ExileServices.sightFactor(observer, target);
    }

    static Glimpse glimpse(LivingEntity observer, LivingEntity target, Vec3 eyes, double distance) {
        Level level = target.level();
        BlockPos at = BlockPos.containing(target.getEyePosition());
        double[] cover = cover(level, eyes, target);
        boolean blind = observer.hasEffect(MobEffects.BLINDNESS) || observer.hasEffect(MobEffects.DARKNESS);
        return new Glimpse(level.getBrightness(LightLayer.BLOCK, at), level.getBrightness(LightLayer.SKY, at),
                daylight(level, at), level.getMoonBrightness(), distance, facing(observer, target, eyes), cover[0], cover[1],
                target.isCrouching(), Stealth.speed(target), Math.min(1, target.getArmorValue() / 20.0),
                Stealth.quiet(target), blind, target.isInvisible());
    }

    /**
     * The sky's brightness over {@code at} now, 0..1, by the same curve vanilla darkens the sky with: the height of the
     * sun over it (#1689), dimmed by rain and storm.
     */
    static double daylight(Level level, BlockPos at) {
        if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasFixedTime()) return 0;
        double sun = 0.5 + 2 * Mth.clamp(Mth.cos(LocalSky.timeOfDayOver(level, at) * Mth.TWO_PI), -0.25, 0.25);
        double weather = 1 - level.getRainLevel(1f) * 5 / 16 - level.getThunderLevel(1f) * 5 / 16;
        return Mth.clamp(sun * weather, 0, 1);
    }

    /** Cosine of the angle between where the observer looks (its head) and the target's middle. */
    static double facing(LivingEntity observer, LivingEntity target, Vec3 eyes) {
        Vec3 to = target.position().add(0, target.getBbHeight() / 2, 0).subtract(eyes);
        if (to.lengthSqr() < 1e-6) return 1;
        return observer.getViewVector(1f).dot(to.normalize());
    }

    /** {solid, foliage}: the share of lines an opaque block stops, and how much leaves thin the rest (both 0..1). */
    static double[] cover(Level level, Vec3 eyes, LivingEntity target) {
        int blocked = 0;
        double leaves = 0;
        for (double h : HEIGHTS) {
            Vec3 to = target.position().add(0, target.getBbHeight() * h, 0);
            double line = line(level, eyes, to, BlockPos.containing(eyes), BlockPos.containing(to));
            if (line < 0) blocked++;
            else leaves += line;
        }
        int n = HEIGHTS.length;
        return new double[] {blocked / (double) n, leaves / n};
    }

    /** -1 when an opaque block stops the line; else how much leaves and plants on it thin it (0..1). */
    private static double line(Level level, Vec3 from, Vec3 to, BlockPos start, BlockPos end) {
        ClipContext ctx = new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty());
        double[] thin = {0};
        Boolean stopped = BlockGetter.traverseBlocks(from, to, ctx, (c, pos) -> {
            if (pos.equals(start) || pos.equals(end)) return null;
            BlockState s = level.getBlockState(pos);
            if (s.isAir()) return null;
            if (s.is(BlockTags.LEAVES) || s.is(BlockTags.REPLACEABLE_BY_TREES) || s.is(BlockTags.CROPS)) {
                thin[0] += LEAF;
                return null;
            }
            return s.canOcclude() ? Boolean.TRUE : null;
        }, c -> Boolean.FALSE);
        return Boolean.TRUE.equals(stopped) ? -1 : Math.min(1, thin[0]);
    }
}
