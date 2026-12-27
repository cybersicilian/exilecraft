package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.wild.GrazerTrack;
import com.cybersicilian.exile_core.ExileCore;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Wild grazers gather at salt licks at dawn and dusk (#787; the salt lick microbiome, #503; chemistry, #34: the lick
 * is where they get their sodium). A mob in {@link #GRAZERS} that is not tamed or leashed looks, at dawn and dusk, for
 * a {@link #LICK} block on the ground within {@link #REACH} blocks, walks to it and stays a while, so a hunter or a
 * herder knows where and when to wait. The look reads only the top block of every other column, once in a while.
 */
public final class SaltLicks {
    public static final TagKey<EntityType<?>> GRAZERS =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "grazers"));
    /** What a lick is made of: rock salt in the ground (the lick's pale calcite) or a placed salt block. */
    public static final TagKey<Block> LICK = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "salt_lick"));
    public static final int REACH = 24;
    /** How long a grazer stays at the lick once there, and how rarely an idle one looks (1 in N ticks). */
    static final int STAY_TICKS = 400, LOOK_CHANCE = 120;

    private SaltLicks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(SaltLicks::onJoin);
        LickTracks.init();
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide() && e.getEntity() instanceof PathfinderMob mob && mob.getType().is(GRAZERS)) {
            mob.goalSelector.addGoal(5, new GoToLick(mob));
        }
    }

    /** Whether {@code dayTime} falls at dawn or dusk. */
    public static boolean atDawnOrDusk(long dayTime) {
        return GrazerTrack.Window.at(dayTime) != GrazerTrack.Window.CLOSED;
    }

    /** Explicit lookups get the nearest loaded surface site. Mob lookups rotate a quarter of the grid each time. */
    @Nullable
    public static BlockPos findLick(Level level, BlockPos from) {
        return findLick(level, from, -1);
    }

    @Nullable
    static BlockPos findLick(Level level, BlockPos from, int sample) {
        return findLick(level, from, sample, pos -> true);
    }

    /** Apply eligibility before choosing a nearest candidate. A rested lick across a boundary must not
     * hide a farther, open one with the same scan parity. The predicate may not retain the mutable position. */
    @Nullable
    static BlockPos findLick(Level level, BlockPos from, int sample, java.util.function.Predicate<BlockPos> eligible) {
        int stride = sample < 0 ? 1 : 2;
        int offsetX = sample < 0 ? 0 : (sample & 1);
        int offsetZ = sample < 0 ? 0 : ((sample >>> 1) & 1);
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -REACH + offsetX; dx <= REACH; dx += stride) {
            for (int dz = -REACH + offsetZ; dz <= REACH; dz += stride) {
                if (dx * dx + dz * dz >= bestD) continue;
                int x = from.getX() + dx, z = from.getZ() + dz;
                if (!LoadedBlockGrid.ready(level, x, z)) continue;
                p.set(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
                double d = dx * dx + dz * dz;
                if (d < bestD && level.getBlockState(p).is(LICK) && eligible.test(p)) {
                    best = p.immutable();
                    bestD = d;
                }
            }
        }
        return best;
    }

    /** Feet on the same level or on the salt itself, with an unobstructed view to its top. */
    static boolean reached(PathfinderMob animal, BlockPos pos) {
        double dy = animal.getY() - pos.getY();
        if (dy < -0.125 || dy > 1.25 || !pos.closerToCenterThan(animal.position(), 1.95)) return false;
        Level level = animal.level();
        if (!LoadedBlockGrid.readyAround(level, pos, 2) || !level.getBlockState(pos).is(LICK)) return false;
        Vec3 target = Vec3.atCenterOf(pos).add(0, 0.56, 0);
        return level.clip(new ClipContext(animal.getEyePosition(), target,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, animal)).getType() == HitResult.Type.MISS;
    }

    static boolean wild(PathfinderMob mob) {
        if (mob.isLeashed() || mob.isVehicle() || mob.isPassenger()) return false;
        if (mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null) return false;
        return !(mob instanceof AbstractHorse horse && horse.isTamed()) && AnimalPopulations.isTracked(mob);
    }

    /** Walk to a lick at dawn or dusk and stay there a while. */
    static final class GoToLick extends Goal {
        private final PathfinderMob mob;
        @Nullable private BlockPos lick;
        private int stay;
        private int sample;
        private GrazerTrack.From from = GrazerTrack.From.HERE;
        private boolean arrived;

        GoToLick(PathfinderMob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (mob.getRandom().nextInt(LOOK_CHANCE) != 0 || !wild(mob) || !atDawnOrDusk(mob.level().getDayTime())) return false;
            if (!(mob.level() instanceof ServerLevel level)) return false;
            LickTracks data = LickTracks.get(level);
            ResourceLocation species = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
            long now = level.getGameTime();
            lick = findLick(level, mob.blockPosition(), sample, pos -> !data.resting(pos, species, now));
            sample = (sample + 1) & 3;
            return lick != null && !reached(mob, lick);
        }

        private boolean resting() {
            return lick != null && mob.level() instanceof ServerLevel level && LickTracks.get(level).resting(lick,
                    net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()), level.getGameTime());
        }

        @Override
        public boolean canContinueToUse() {
            return lick != null && stay < STAY_TICKS && wild(mob) && !resting()
                    && LoadedBlockGrid.ready(mob.level(), lick) && mob.level().getBlockState(lick).is(LICK);
        }

        @Override
        public void start() {
            stay = 0;
            arrived = false;
            BlockPos origin = mob.blockPosition();
            from = GrazerTrack.From.offset(origin.getX() - lick.getX(), origin.getZ() - lick.getZ());
            mob.getNavigation().moveTo(lick.getX() + 0.5, lick.getY() + 1, lick.getZ() + 0.5, 1.0);
        }

        @Override
        public void tick() {
            if (lick == null || resting()) {
                mob.getNavigation().stop();
                lick = null;
                return;
            }
            if (arrived || reached(mob, lick)) {
                // A failed path also increments stay. Only physical arrival can leave sign.
                if (!arrived && wild(mob) && mob.level() instanceof ServerLevel level) {
                    arrived = true;
                    LickTracks.visit(level, lick, mob, from);
                }
                stay++;
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(lick.getX() + 0.5, lick.getY() + 0.5, lick.getZ() + 0.5);
            } else if (mob.getNavigation().isDone()) {
                if (++stay > 40) lick = null; // no way there: give up until the next look
                else mob.getNavigation().moveTo(lick.getX() + 0.5, lick.getY() + 1, lick.getZ() + 0.5, 1.0);
            }
        }

        @Override
        public void stop() {
            if (resting()) mob.getNavigation().stop();
            lick = null;
            stay = 0;
        }
    }
}
