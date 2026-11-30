package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.Level;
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
    /** Day-time windows (ticks of the 24000-tick day): dawn from 22500 round to 1000, dusk from 11500 to 13500. */
    static final int DAWN_FROM = 22500, DAWN_TO = 1000, DUSK_FROM = 11500, DUSK_TO = 13500;
    /** How long a grazer stays at the lick once there, and how rarely an idle one looks (1 in N ticks). */
    static final int STAY_TICKS = 400, LOOK_CHANCE = 120;

    private SaltLicks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(SaltLicks::onJoin);
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide() && e.getEntity() instanceof PathfinderMob mob && mob.getType().is(GRAZERS)) {
            mob.goalSelector.addGoal(5, new GoToLick(mob));
        }
    }

    /** Whether {@code dayTime} falls at dawn or dusk. */
    public static boolean atDawnOrDusk(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t >= DAWN_FROM || t <= DAWN_TO || (t >= DUSK_FROM && t <= DUSK_TO);
    }

    /** The nearest lick on the ground round {@code from}, reading the top block of every other column; or null. */
    @Nullable
    public static BlockPos findLick(Level level, BlockPos from) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -REACH; dx <= REACH; dx += 2) {
            for (int dz = -REACH; dz <= REACH; dz += 2) {
                int x = from.getX() + dx, z = from.getZ() + dz;
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                p.set(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
                double d = dx * dx + dz * dz;
                if (d < bestD && level.getBlockState(p).is(LICK)) {
                    best = p.immutable();
                    bestD = d;
                }
            }
        }
        return best;
    }

    /** Walk to a lick at dawn or dusk and stay there a while. */
    static final class GoToLick extends Goal {
        private final PathfinderMob mob;
        @Nullable private BlockPos lick;
        private int stay;

        GoToLick(PathfinderMob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean wild() {
            if (mob.isLeashed() || mob.isVehicle() || mob.isPassenger()) return false;
            if (mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null) return false;
            return !(mob instanceof AbstractHorse horse && horse.isTamed());
        }

        @Override
        public boolean canUse() {
            if (mob.getRandom().nextInt(LOOK_CHANCE) != 0 || !wild() || !atDawnOrDusk(mob.level().getDayTime())) return false;
            lick = findLick(mob.level(), mob.blockPosition());
            return lick != null && !lick.closerToCenterThan(mob.position(), 2.5);
        }

        @Override
        public boolean canContinueToUse() {
            return lick != null && stay < STAY_TICKS && wild() && mob.level().getBlockState(lick).is(LICK);
        }

        @Override
        public void start() {
            stay = 0;
            mob.getNavigation().moveTo(lick.getX() + 0.5, lick.getY() + 1, lick.getZ() + 0.5, 1.0);
        }

        @Override
        public void tick() {
            if (lick.closerToCenterThan(mob.position(), 2.5)) {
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
            lick = null;
            stay = 0;
        }
    }
}
