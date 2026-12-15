package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_core.compat.celestials.LunarOrdeals;
import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Sour Moon (#1172; docs/progression/terraria/world-and-events.md thin spot 8): the night that replaces Enhanced
 * Celestials' blood moon. The lunar event itself is data (Core's {@code exile_core:sour_moon}: a lilac moon, more
 * monsters on the surface, no sleeping). This is what the Dissonance does under it: <b>it pushes out</b>.
 *
 * <p>Every {@value #EVERY} ticks of a Sour Moon, a player in the overworld who stands outside the Dissonance but
 * within {@value #REACH} blocks of it gets a pack of shardlings on the surface between them and the sour ground, and
 * the pack comes for them. A pushed shardling <b>tries doors</b>: it opens a wooden door in its way, which no
 * shardling does on another night, so a town near sour ground bars its doors or stands at them. No other creature
 * changes: critters stay safe on every night (Ian, 2026-12-04).
 *
 * <p>The tells are the moon and the night's track (T06, pushed by Legends' {@code WorldScore}); nothing is written.
 */
public final class SourMoon {
    /** The lunar event's id, as Enhanced Celestials' forecast names it. */
    public static final String EVENT = "exile_core:sour_moon";
    /** Marks a shardling the moon pushed out, in its persistent data: it opens doors. */
    public static final String PUSHED = "exile_sour_moon";
    /** Ticks between pushes at one player; how far the Dissonance is felt; where a pack lands; how many may stand near. */
    static final int EVERY = 400, REACH = 96, NEAR = 20, FAR = 30, MOST = 8;
    private static final int BEARINGS = 12;

    private SourMoon() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SourMoon::tick);
        NeoForge.EVENT_BUS.addListener(SourMoon::joined);
    }

    /** Whether a Sour Moon is over the level now. False without Enhanced Celestials. */
    public static boolean over(Level level) {
        return EVENT.equals(LunarOrdeals.now(level));
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.isCreative()) return;
        if ((player.tickCount + player.getId() * 7) % EVERY != 0) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD || !over(level)) return;
        BlockPos at = player.blockPosition();
        if (level.getBiome(at).is(FrontierBiomes.DISSONANCE)) return; // inside it the ground spawns its own
        double[] toward = toward(level, at);
        if (toward == null) return;
        int near = level.getEntitiesOfClass(ShardlingEntity.class, new AABB(at).inflate(48.0)).size();
        if (near >= MOST) return;
        RandomSource random = level.random;
        int out = Mth.nextInt(random, NEAR, FAR);
        int x = at.getX() + Mth.floor(toward[0] * out), z = at.getZ() + Mth.floor(toward[1] * out);
        BlockPos landing = new BlockPos(x, 0, z);
        if (!level.isLoaded(landing)) return;
        landing = landing.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
        for (ShardlingEntity shardling : push(level, landing, Math.min(2 + random.nextInt(2), MOST - near))) {
            shardling.setTarget(player);
        }
    }

    /**
     * The unit bearing from {@code at} to the nearest Dissonance within {@link #REACH}, read from the biomes on
     * {@value #BEARINGS} bearings at three distances (no chunk is loaded for it), or null when none is that near.
     */
    static double[] toward(ServerLevel level, BlockPos at) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int distance = REACH / 3; distance <= REACH; distance += REACH / 3) {
            for (int b = 0; b < BEARINGS; b++) {
                double angle = Mth.TWO_PI * b / BEARINGS, dx = Math.cos(angle), dz = Math.sin(angle);
                p.set(at.getX() + Mth.floor(dx * distance), at.getY(), at.getZ() + Mth.floor(dz * distance));
                if (level.getBiome(p).is(FrontierBiomes.DISSONANCE)) return new double[] {dx, dz};
            }
        }
        return null;
    }

    /** Sets {@code count} pushed shardlings down round {@code landing}; each opens doors. Returns those that spawned. */
    static List<ShardlingEntity> push(ServerLevel level, BlockPos landing, int count) {
        List<ShardlingEntity> pack = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BlockPos spot = landing.offset(level.random.nextInt(5) - 2, 0, level.random.nextInt(5) - 2);
            ShardlingEntity shardling = Shardlings.SHARDLING.get().spawn(level, spot, MobSpawnType.EVENT);
            if (shardling == null) continue;
            shardling.getPersistentData().putBoolean(PUSHED, true);
            triesDoors(shardling);
            pack.add(shardling);
        }
        return pack;
    }

    /** A pushed shardling that comes back with its chunk still tries doors. */
    private static void joined(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof ShardlingEntity shardling
                && shardling.getPersistentData().getBoolean(PUSHED)) {
            triesDoors(shardling);
        }
    }

    /**
     * Whether the shardling's paths open doors. Read from the node evaluator: vanilla's
     * {@code GroundPathNavigation.canOpenDoors()} answers whether it may <i>pass</i> doors, which is true of every
     * ground mob, so asked there every shardling already "opened doors" and none was ever taught to.
     */
    static boolean opensDoors(ShardlingEntity shardling) {
        return shardling.getNavigation() instanceof GroundPathNavigation ground && ground.getNodeEvaluator().canOpenDoors();
    }

    /** Lets the shardling path through wooden doors and open the one in its way. */
    static void triesDoors(ShardlingEntity shardling) {
        if (!(shardling.getNavigation() instanceof GroundPathNavigation ground) || opensDoors(shardling)) return;
        ground.setCanOpenDoors(true);
        shardling.goalSelector.addGoal(1, new OpenDoorGoal(shardling, false));
    }
}
