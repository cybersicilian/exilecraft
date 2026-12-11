package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Going to a Reach and coming back (#2378; docs/progression/acts/act-10-reaches.md § The door). A stabilized rift sends
 * a player to the Reach's landing at its origin, where a lodestone stands (set the first time anyone lands); the
 * player's way home is saved on them. A use on the landing's lodestone sends them back to where they left. A Reach is
 * one biome about 2,048 blocks across: past {@link #BOUND} from the landing a player is turned back.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class ReachTravel {
    /** How far from the landing a Reach reaches, each way. */
    static final int BOUND = 1024;
    /** How near the origin the landing's lodestone is looked for. */
    static final int LANDING_REACH = 8;
    private static final String FROM = ExileFrontier.MOD_ID + ".reach_from";

    private ReachTravel() {}

    /** Sends a player from where they stand to the Reach's landing, saving the way home. */
    public static boolean enter(ServerPlayer player, Reach reach) {
        ServerLevel to = player.server.getLevel(reach.dimension);
        if (to == null) {
            ExileFrontier.LOG.warn("No level for the Reach {}; is its dimension data loaded?", reach.id);
            return false;
        }
        CompoundTag from = new CompoundTag();
        from.putString("dim", player.level().dimension().location().toString());
        from.putDouble("x", player.getX());
        from.putDouble("y", player.getY());
        from.putDouble("z", player.getZ());
        player.getPersistentData().put(FROM, from);
        BlockPos landing = landing(to);
        player.stopRiding();
        player.teleportTo(to, landing.getX() + 0.5, landing.getY(), landing.getZ() + 2.5, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        flash(to, landing);
        ReachResidents.arrived(to, reach, landing);
        return true;
    }

    /** Sends a player home from a Reach, to where they left (or the world's spawn). */
    public static void leave(ServerPlayer player) {
        CompoundTag from = player.getPersistentData().getCompound(FROM);
        ServerLevel home = Optional.of(from.getString("dim")).filter(s -> !s.isBlank())
                .map(s -> player.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(s))))
                .orElse(null);
        double x, y, z;
        if (home != null) {
            x = from.getDouble("x"); y = from.getDouble("y"); z = from.getDouble("z");
        } else {
            home = player.server.overworld();
            BlockPos spawn = home.getSharedSpawnPos();
            x = spawn.getX() + 0.5; y = spawn.getY(); z = spawn.getZ() + 0.5;
        }
        player.getPersistentData().remove(FROM);
        player.stopRiding();
        player.teleportTo(home, x, y, z, player.getYRot(), player.getXRot());
        player.resetFallDistance();
    }

    /** The landing's lodestone, set on the Reach's ground at its origin the first time anyone lands. */
    static BlockPos landing(ServerLevel reach) {
        reach.getChunk(0, 0);
        for (int y = reach.getMaxBuildHeight() - 1; y > reach.getMinBuildHeight(); y--) {
            if (reach.getBlockState(new BlockPos(0, y, 0)).is(Blocks.LODESTONE)) return new BlockPos(0, y, 0);
        }
        BlockPos at = new BlockPos(0, reach.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0), 0);
        reach.setBlockAndUpdate(at, Blocks.LODESTONE.defaultBlockState());
        return at;
    }

    /** A use on the landing's lodestone in a Reach sends the player home. */
    @SubscribeEvent
    public static void useLodestone(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || Reach.of(player.level()).isEmpty()) return;
        BlockPos at = e.getPos();
        if (Math.abs(at.getX()) > LANDING_REACH || Math.abs(at.getZ()) > LANDING_REACH) return;
        if (!player.level().getBlockState(at).is(Blocks.LODESTONE)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        flash(player.serverLevel(), at);
        leave(player);
    }

    /** The Reach's edge: a player past {@link #BOUND} is set back inside. */
    @SubscribeEvent
    public static void bound(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        if (Reach.of(player.level()).isEmpty()) return;
        double x = player.getX(), z = player.getZ();
        if (Math.abs(x) <= BOUND && Math.abs(z) <= BOUND) return;
        double edge = BOUND - 4;
        player.teleportTo(Mth.clamp(x, -edge, edge), player.getY(), Mth.clamp(z, -edge, edge));
        com.cybersicilian.exile_core.cue.Cue.no(player, com.cybersicilian.exile_core.cue.Why.PLACE);   // the Reach's edge
    }

    static void flash(ServerLevel level, BlockPos at) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 48, 0.6, 1.0, 0.6, 0.05);
        level.playSound(null, at, SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 0.3f, 1.4f);
    }
}
