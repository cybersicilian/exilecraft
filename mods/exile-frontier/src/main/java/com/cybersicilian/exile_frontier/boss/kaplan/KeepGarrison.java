package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Kaplan's Keep's garrison (#1944): two {@link CollierEntity colliers} at each of the Bailey's four charcoal clamps,
 * working them while no one is in the keep and turning on anyone who comes in through the gate. A clamp short of its
 * pair gets them back from the sheds only while no player is within {@link #UNSEEN} blocks of it, so killing them
 * clears the yard for as long as you stand in it. The keep is Exile Wilderness's ({@code KeepPlan}, which Frontier
 * doesn't depend on): its numbers are copied here, as {@link KaplanArena}'s are, and must move with it. Its type is
 * registered here so the Frontier's main registry does not grow.
 */
public final class KeepGarrison {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<CollierEntity>> COLLIER = ENTITIES.register("collier",
            () -> EntityType.Builder.<CollierEntity>of(CollierEntity::new, MobCategory.MONSTER).sized(0.6F, 1.8F)
                    .fireImmune().clientTrackingRange(8).build(ExileFrontier.MOD_ID + ":collier"));

    /** A Bailey clamp's heart (#1942): a linked weak point of Kaplan's fight, at each mound's crown. */
    public static final DeferredHolder<EntityType<?>, EntityType<BaileyClamp>> BAILEY_CLAMP = ENTITIES.register("bailey_clamp",
            () -> EntityType.Builder.<BaileyClamp>of(BaileyClamp::new, MobCategory.MISC).sized(BaileyClamp.SIZE, BaileyClamp.SIZE)
                    .fireImmune().clientTrackingRange(8).updateInterval(20).build(ExileFrontier.MOD_ID + ":bailey_clamp"));

    /** The Core, where the keep stands at the centre. */
    static final ResourceKey<Level> CORE =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("exile_wilderness", "core"));
    /** The Bailey's clamps ({@code KeepWards.bailey}: mounds at x +-18, z 17 and 31, a campfire on top at y 4). */
    static final int[][] CLAMPS = {{-18, 17}, {18, 17}, {-18, 31}, {18, 31}};
    static final int CLAMP_TOP = 4;
    /** Colliers per clamp, and how far out from its centre they come out to work (the mound's radius is 4). */
    static final int PER_CLAMP = 2;
    static final int STAND_OFF = 6;
    /** Inside the walls: the side curtains' outer face (x +-52), the Bailey's south edge (z 39, the gate's inner side), the plinth's north edge. */
    static final int WALL_X = 52;
    static final int GATE_Z = 39;
    static final int PLINTH_NORTH = -122;
    /** The cavern floor the keep's plinth stands over, and the battlements' top: what counts as in the keep. */
    static final int KEEP_BOTTOM = -45;
    static final int KEEP_TOP = 96;
    /** A clamp is restocked only while no player is this near it, and only while a player is this near the keep. */
    static final double UNSEEN = 24.0;
    static final double NEAR = 128.0;
    static final int EVERY = 200;

    private KeepGarrison() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(COLLIER.get(), CollierEntity.attributes().build()));
        NeoForge.EVENT_BUS.addListener(KeepGarrison::onServerTick);
        NeoForge.EVENT_BUS.addListener(KeepSeat::onServerTick); // the keep seats him before the throne (#1942)
        NeoForge.EVENT_BUS.addListener(KaplanChar::onPlace); // blocks placed on his floor char (#1942)
        NeoForge.EVENT_BUS.addListener(KaplanChar::onBreak);
    }

    /** Whether {@code player} has come in through the keep's gate, in the collier's level. */
    static boolean insideWalls(CollierEntity collier, Player player) {
        if (player.level() != collier.level() || player.isCreative() || player.isSpectator()) {
            return false;
        }
        return Math.abs(player.getX()) <= WALL_X && player.getZ() <= GATE_Z + 1 && player.getZ() >= PLINTH_NORTH
                && player.getY() >= KEEP_BOTTOM && player.getY() <= KEEP_TOP;
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 53) {
            return;
        }
        ServerLevel level = event.getServer().getLevel(CORE);
        if (level == null || level.getDifficulty() == Difficulty.PEACEFUL || !anyoneNear(level, 0, 24, NEAR)) {
            return;
        }
        for (int[] c : CLAMPS) {
            BlockPos top = new BlockPos(c[0], CLAMP_TOP, c[1]);
            if (!level.isLoaded(top) || !level.getBlockState(top).is(Blocks.CAMPFIRE) || anyoneNear(level, c[0], c[1], UNSEEN)) {
                continue; // no keep here, or someone would see them come out
            }
            BlockPos clamp = new BlockPos(c[0], 0, c[1]);
            int working = level.getEntitiesOfClass(CollierEntity.class, new AABB(clamp).inflate(CollierEntity.WORK_RANGE + 4.0),
                    collier -> collier.job() == CollierEntity.Job.GARRISON).size();
            for (int i = working; i < PER_CLAMP; i++) {
                int side = i % 2 == 0 ? 1 : -1;
                stationAt(level, clamp, clamp.offset(side * STAND_OFF, 0, 0));
            }
        }
    }

    private static void stationAt(ServerLevel level, BlockPos clamp, BlockPos at) {
        CollierEntity collier = COLLIER.get().create(level);
        if (collier == null) {
            return;
        }
        collier.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
        if (!level.noCollision(collier)) {
            return;
        }
        EventHooks.finalizeMobSpawn(collier, level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        collier.workAt(clamp);
        level.addFreshEntity(collier);
    }

    private static boolean anyoneNear(ServerLevel level, double x, double z, double range) {
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (!p.isSpectator() && dx * dx + dz * dz <= range * range) {
                return true;
            }
        }
        return false;
    }
}
