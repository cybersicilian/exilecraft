package com.cybersicilian.exile_scp.quiet;

import com.cybersicilian.exile_scp.ExileScp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/**
 * The Quiet: the Composers' echo world. A fog-bound town at endless dusk, its people gone, where the old order's
 * first expedition broke through and the Composers came back the other way. It is entered and left by a breach
 * ({@link BreachBlock}); the landing is the plaza at the town's heart, where a breach leads home.
 */
public final class Quiet {
    private Quiet() {}

    public static final ResourceKey<Level> LEVEL =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID, "the_quiet"));

    /** The flat ground's top block is at y 62 (dimension and noise data); you stand at 63. */
    public static final int GROUND = 62;
    /** The plaza's breach home, at the centre of chunk (0, 0), and where travellers arrive, a few steps north of it. */
    public static final BlockPos HOME_BREACH = new BlockPos(8, GROUND + 1, 8);
    public static final Vec3 ARRIVAL = new Vec3(8.5, GROUND + 1, 4.5);

    private static final String RETURN = ExileScp.MOD_ID + ":breach_return";

    public static boolean isQuiet(Level level) { return level.dimension().equals(LEVEL); }

    /** Sends a player through a breach: into the Quiet, remembering where they came from, or back home. */
    public static void travel(ServerPlayer player, BlockPos breach) {
        if (player.isOnPortalCooldown() || player.isPassenger() || player.isVehicle()) return;
        ServerLevel from = player.serverLevel();
        DimensionTransition to = isQuiet(from) ? home(player) : into(player, breach);
        if (to == null) return;
        player.setPortalCooldown();
        player.changeDimension(to);
        to.newLevel().playSound(null, BlockPos.containing(to.pos()), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),
                SoundSource.PLAYERS, 0.8F, 0.5F);
    }

    private static DimensionTransition into(ServerPlayer player, BlockPos breach) {
        ServerLevel quiet = player.server.getLevel(LEVEL);
        if (quiet == null) return null;
        CompoundTag back = new CompoundTag();
        back.putString("dim", player.level().dimension().location().toString());
        back.put("pos", NbtUtils.writeBlockPos(breach.relative(player.getDirection().getOpposite(), 2)));
        player.getPersistentData().put(RETURN, back);
        return new DimensionTransition(quiet, ARRIVAL, Vec3.ZERO, 180.0F, 0.0F, DimensionTransition.DO_NOTHING);
    }

    private static DimensionTransition home(ServerPlayer player) {
        CompoundTag back = player.getPersistentData().getCompound(RETURN);
        ServerLevel level = null;
        BlockPos pos = null;
        if (back.contains("dim")) {
            ResourceLocation dim = ResourceLocation.tryParse(back.getString("dim"));
            level = dim == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
            pos = NbtUtils.readBlockPos(back, "pos").orElse(null);
        }
        if (level == null || pos == null) {
            level = player.server.overworld();
            pos = level.getSharedSpawnPos();
        }
        player.getPersistentData().remove(RETURN);
        return new DimensionTransition(level, Vec3.atBottomCenterOf(pos), Vec3.ZERO, player.getYRot(), 0.0F,
                DimensionTransition.DO_NOTHING);
    }
}
