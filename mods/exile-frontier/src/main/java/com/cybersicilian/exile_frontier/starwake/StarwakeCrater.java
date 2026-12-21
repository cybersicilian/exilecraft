package com.cybersicilian.exile_frontier.starwake;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.dissonance.SourSpread;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.world.StarfallLanding;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Second Starfall craters and the Starwake's entry into the overworld (#2288):
 * <ul>
 *   <li>When the Ender Dragon falls, a Second Starfall crater comes down in the overworld (immediately if someone is
 *       there, or as soon as the first player returns from the End) and seeds alien Starwake matter around its bowl.</li>
 *   <li>Any subsequent crater placed by {@link StarfallLanding} after the Seal breaks also seeds the Starwake.</li>
 *   <li>Operators can place a Second Starfall crater directly with {@code /exile starwake crater [<pos>]}.</li>
 * </ul>
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class StarwakeCrater {
    private static final ResourceLocation ENDER_DRAGON = ResourceLocation.withDefaultNamespace("ender_dragon");
    /** World flag held while waiting for a player to return to the overworld after killing the Ender Dragon. */
    static final String PENDING_CRATER = "starwake/pending_crater";
    /** Default seeding radius around a crater centre, in blocks. */
    public static final int DEFAULT_RADIUS = 8;

    private StarwakeCrater() {
    }

    /**
     * Places a Second Starfall crater at {@code center} and seeds its rim with Starwake matter. If AE2's
     * {@code exile_frontier:starfall_crater} structure is loaded, places it first; otherwise carves a compact alien
     * impact bowl directly so commands and GameTests work even without AE2. Returns the number of Starwake blocks
     * seeded.
     */
    public static int place(ServerLevel level, BlockPos center) {
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ());
        BlockPos surface = new BlockPos(center.getX(), Math.max(level.getMinBuildHeight() + 4, surfaceY), center.getZ());
        BlockPos structureCenter = StarfallLanding.placeAt(level, surface);
        if (structureCenter == null) {
            carveBowl(level, surface, 5);
        } else {
            surface = structureCenter;
        }
        int seeded = seed(level, surface, DEFAULT_RADIUS);
        level.playSound(null, surface, SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 2.0F, 0.45F);
        level.sendParticles(StarwakeSpread.CYAN, surface.getX() + 0.5, surface.getY() + 1.5, surface.getZ() + 0.5,
                40, 3.5, 1.5, 3.5, 0.04);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, surface.getX() + 0.5, surface.getY() + 1.0, surface.getZ() + 0.5,
                32, 3.0, 1.0, 3.0, 0.03);
        return seeded;
    }

    /**
     * Seeds alien Starwake blocks across exposed natural or Dissonant ground within {@code radius} blocks of
     * {@code center}. Inner floor turns to Starwake Slate, outer rim to Starwake Crust/Loam, with tendrils sprouting
     * along the rim. Returns how many blocks turned to Starwake matter.
     */
    public static int seed(ServerLevel level, BlockPos center, int radius) {
        int r = Math.max(2, radius);
        int innerSq = (r / 2) * (r / 2);
        int outerSq = r * r;
        int seeded = 0;
        RandomSource random = level.getRandom();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 > outerSq) continue;
                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                int minY = Math.max(level.getMinBuildHeight() + 1, center.getY() - r);
                int maxY = Math.min(level.getMaxBuildHeight() - 2, center.getY() + r);
                for (int y = minY; y <= maxY; y++) {
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0) continue;
                    if (!SourSpread.exposed(level, pos)) continue;
                    Block target = state.getBlockHolder().getData(StarwakeGround.WAKES_TO);
                    if (target == null) continue;
                    Block placed = d2 <= innerSq ? StarwakeGround.STARWAKE_SLATE.get() : target;
                    level.setBlock(pos, placed.defaultBlockState(), Block.UPDATE_ALL);
                    seeded++;
                    if (placed == StarwakeGround.STARWAKE_CRUST.get() && random.nextInt(5) == 0) {
                        BlockPos above = pos.above();
                        if (level.getBlockState(above).isAir()) {
                            level.setBlock(above, StarwakeGround.STARWAKE_TENDRIL.get().defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
            }
        }
        return seeded;
    }

    /** Fallback crater depression used when AE2's meteorite structure is not loaded. */
    private static void carveBowl(ServerLevel level, BlockPos center, int radius) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > radius) continue;
                int depth = Math.max(1, (int) Math.round((radius - dist) * 0.7));
                for (int dy = 2; dy >= -depth; dy--) {
                    pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState existing = level.getBlockState(pos);
                    if (existing.hasBlockEntity() || existing.getDestroySpeed(level, pos) < 0) continue;
                    if (dy > -depth) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    } else {
                        level.setBlock(pos, StarwakeGround.STARWAKE_SLATE.get().defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onDragonDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        if (!ENDER_DRAGON.equals(type)) return;
        var server = level.getServer();
        FoundryData data = FoundryData.get(server);
        data.setFlag(SourSpread.SEAL_FLAG);
        ServerLevel overworld = server.overworld();
        if (!overworld.players().isEmpty()) {
            bringDown(overworld, overworld.players().get(0).position());
        } else {
            data.setFlag(PENDING_CRATER);
        }
    }

    @SubscribeEvent
    public static void onReturnToOverworld(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getTo() != Level.OVERWORLD) return;
        ServerLevel overworld = player.serverLevel();
        FoundryData data = FoundryData.get(overworld.getServer());
        if (!data.hasFlag(PENDING_CRATER)) return;
        data.clearFlag(PENDING_CRATER);
        bringDown(overworld, player.position());
    }

    /** Drops a Second Starfall crater in reach of {@code near} (structure if AE2 is loaded, else direct alien crater). */
    private static void bringDown(ServerLevel overworld, Vec3 near) {
        com.cybersicilian.exile_commons.world.SettlementData.get(overworld.getServer()).setFlag("starfall/second");
        if (StarfallLanding.fall(overworld, near)) return;
        RandomSource random = overworld.getRandom();
        double angle = random.nextDouble() * Mth.TWO_PI;
        double dist = Mth.nextDouble(random, 56.0, 96.0);
        BlockPos pos = BlockPos.containing(near.x + Math.cos(angle) * dist, near.y, near.z + Math.sin(angle) * dist);
        place(overworld, pos);
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile")
                .then(Commands.literal("starwake").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("crater")
                                .executes(c -> runCrater(c, BlockPos.containing(c.getSource().getPosition())))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(c -> runCrater(c, BlockPosArgument.getBlockPos(c, "pos")))))));
    }

    private static int runCrater(CommandContext<CommandSourceStack> ctx, BlockPos pos) {
        ServerLevel level = ctx.getSource().getLevel();
        int seeded = place(level, pos);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Placed Starwake crater at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                        + " (" + seeded + " alien blocks seeded)."), true);
        return Math.max(1, seeded);
    }
}
