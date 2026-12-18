package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile.rules.wild.WildVoices;
import com.cybersicilian.exile_core.world.SkyGround;
import com.cybersicilian.exile_wilderness.block.sky.SkyBlocks;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The sky critters (docs/sky-life.md, "Sky mobs", #2703): small fliers of the floating islands, kept for the terrarium.
 * Their verb is catch: a bestiary page of kind critter, so the critter net takes them whole into a critter jar, and
 * {@code #supplementaries:jar_catchable} lets a Supplementaries jar hold one on a shelf.
 * <ul>
 *   <li><b>Skyjelly</b>: a translucent gas-bag that drifts round the Welkin's islands and Sky Fens by day, bobbing; an
 *   updraft off an island's rim ({@link SkyBlocks#UPDRAFT}) carries it up.</li>
 *   <li><b>Sky moth</b>: a pale moth round minor islands and the Welkin's islands at night, drawn to light: it climbs the block light towards
 *   the brightest lamp near it and circles there, so lanterns on a sky platform by an island bring them over.</li>
 *   <li><b>Petal skimmer</b>: the Bloom Isle's, out by day among the flowers.</li>
 *   <li><b>Mere skater</b>: the Sky Fen's, out by day on the skin of the meres ({@link Kind#skates}).</li>
 * </ul>
 * Both stay round land: a wander target with no ground within {@link #LAND_REACH} blocks above or below is refused, so
 * they never drift off over the void. Models and skins are placeholders until the remodel drafts (#2701 follow-up).
 */
public class SkyCritter extends AmbientCreature {
    public enum Kind {
        /** Drifts by day, slowly; a wide wander. */
        SKYJELLY(0.12, 7, 2),
        /** Flutters by night, quickly; a short wander round its lamp. */
        SKY_MOTH(0.5, 5, 3),
        /** The Bloom Isle's: flits from flower to flower by day, a loose petal until it moves. */
        PETAL_SKIMMER(0.3, 5, 2),
        /** The Sky Fen's: skates the meres by day, never leaving the water's skin. */
        MERE_SKATER(0.25, 5, 0);

        final double speed;
        final int wander, rise;

        Kind(double speed, int wander, int rise) {
            this.speed = speed;
            this.wander = wander;
            this.rise = rise;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Whether the kind is out at this local time of day: moths by night, the rest by day. */
        public boolean outAt(double timeOfDay) {
            return this == SKY_MOTH ? WildVoices.night(timeOfDay) : WildVoices.day(timeOfDay);
        }

        /** Whether the kind keeps to the skin of open water (the mere skater). */
        public boolean skates() {
            return this == MERE_SKATER;
        }
    }

    /** How far above or below ground a sky critter keeps: an island's rock or a platform within this many blocks. */
    static final int LAND_REACH = 12;
    /** Block light at which a moth has found its lamp and circles it. */
    static final int AT_THE_LAMP = 12;
    /** How many spots a moth tries round itself for brighter light, each look. */
    static final int LOOKS = 8;
    /** How much an updraft lifts a skyjelly a tick. */
    static final double UPDRAFT_LIFT = 0.06;

    public final Kind kind;
    /** A skyjelly rising on an updraft: the remodel's {@code lift} clip ({@code ClipStates} reads it by name). */
    public final AnimationState liftAnimationState = new AnimationState();
    @Nullable
    private BlockPos target;

    public SkyCritter(EntityType<? extends SkyCritter> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, kind == Kind.SKYJELLY ? 2 : 1)
                .add(Attributes.FLYING_SPEED, kind.speed);
    }

    /**
     * Out at its hour, in the sky ({@link SkyGround#skyward}: the Welkin, or the overworld from the minor islands'
     * height), in open air with ground near. Which biomes or islands it spawns in is the data's: a biome modifier on
     * {@code #exile_wilderness:sky_isles} for the skyjelly and the moth, and the minor island's {@code spawn_overrides}
     * for the moth there.
     */
    public static boolean checkSpawnRules(Kind kind, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) return true;
        ServerLevel server = level.getLevel();
        return spawns(kind, SkyGround.skyward(server, pos), WildChorus.timeOfDay(server, pos), spot(kind, level, pos), nearLand(level, pos));
    }

    /** The rule itself, apart from the world: a GameTest checks it hour by hour. */
    static boolean spawns(Kind kind, boolean skyward, double timeOfDay, boolean openAir, boolean nearLand) {
        return skyward && openAir && nearLand && kind.outAt(timeOfDay);
    }

    /** A place the kind can be: open air, and for a skater open air resting on water. */
    public static boolean spot(Kind kind, BlockGetter level, BlockPos pos) {
        return openAir(level, pos) && (!kind.skates() || level.getFluidState(pos.below()).is(net.minecraft.tags.FluidTags.WATER));
    }

    static boolean openAir(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir();
    }

    /** Solid ground within {@link #LAND_REACH} below (an island's top) or above (its hanging rock). */
    static boolean nearLand(BlockGetter level, BlockPos pos) {
        BlockPos.MutableBlockPos at = pos.mutable();
        for (int dy = 1; dy <= LAND_REACH; dy++) {
            if (!level.getBlockState(at.setWithOffset(pos, 0, -dy, 0)).isAir()) return true;
            if (!level.getBlockState(at.setWithOffset(pos, 0, dy, 0)).isAir()) return true;
        }
        return false;
    }

    /**
     * The brightest spot of {@code looks} tried within {@code reach} of {@code from}, or {@code from} itself if none is
     * brighter: a moth climbs block light this way to the lamp, a few looks at a time.
     */
    static BlockPos brighter(Level level, BlockPos from, RandomSource random, int reach, int looks) {
        BlockPos best = from;
        int bestLight = level.getBrightness(LightLayer.BLOCK, from);
        for (int i = 0; i < looks; i++) {
            BlockPos p = from.offset(random.nextInt(2 * reach + 1) - reach, random.nextInt(2 * reach + 1) - reach,
                    random.nextInt(2 * reach + 1) - reach);
            if (!level.getBlockState(p).isAir()) continue;
            int light = level.getBrightness(LightLayer.BLOCK, p);
            if (light > bestLight) {
                best = p;
                bestLight = light;
            }
        }
        return best;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) liftAnimationState.animateWhen(kind == Kind.SKYJELLY && getY() - yo > 0.03, tickCount);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        Level level = level();
        BlockPos here = blockPosition();
        if (kind == Kind.SKY_MOTH && (tickCount + getId()) % 10 == 0 && level.getBrightness(LightLayer.BLOCK, here) < AT_THE_LAMP) {
            BlockPos lit = brighter(level, here, random, 6, LOOKS);
            if (lit != here) target = lit;
        }
        if (target == null || target.distToCenterSqr(position()) < 2 || random.nextInt(kind == Kind.SKYJELLY ? 120 : 40) == 0
                || !spot(kind, level, target)) {
            target = wander(level, here);
        }
        Vec3 v = getDeltaMovement();
        double dx = target.getX() + 0.5 - getX(), dy = target.getY() + 0.5 - getY(), dz = target.getZ() + 0.5 - getZ();
        double s = kind.speed;
        Vec3 next = v.add((Math.signum(dx) * s - v.x) * 0.1, (Math.signum(dy) * s * 0.6 - v.y) * 0.1, (Math.signum(dz) * s - v.z) * 0.1);
        if (kind == Kind.SKYJELLY) {
            next = next.add(0, Mth.sin((tickCount + getId()) * 0.08F) * 0.004, 0);   // the bell's slow bob
            if (level.getBlockState(here).is(SkyBlocks.UPDRAFT.get()) || level.getBlockState(here.below()).is(SkyBlocks.UPDRAFT.get())) {
                next = new Vec3(next.x, Math.max(next.y, 0) + UPDRAFT_LIFT, next.z);
            }
        }
        setDeltaMovement(next);
        float yaw = (float) (Mth.atan2(next.z, next.x) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(getYRot() + Mth.wrapDegrees(yaw - getYRot()) * (kind == Kind.SKYJELLY ? 0.05F : 0.4F));
        zza = 0.5F;
    }

    /** A spot in the open near {@code here}, round land; here itself if none of a few tries is. */
    private BlockPos wander(Level level, BlockPos here) {
        int w = kind.wander, r = kind.rise;
        for (int i = 0; i < 6; i++) {
            BlockPos p = here.offset(random.nextInt(2 * w + 1) - w, random.nextInt(2 * r + 1) - r, random.nextInt(2 * w + 1) - w);
            if (spot(kind, level, p) && nearLand(level, p)) return p;
        }
        return here;
    }

    @Override
    public boolean isPushable() {
        return kind == Kind.SKY_MOTH;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return kind == Kind.SKYJELLY ? SoundEvents.SLIME_SQUISH_SMALL : SoundEvents.SILVERFISH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return kind == Kind.SKYJELLY ? SoundEvents.SLIME_DEATH_SMALL : SoundEvents.SILVERFISH_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.3F;
    }
}
