package com.cybersicilian.exile_wilderness.world.globe;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Through a burrow ({@link Burrows}): a player who drops onto a mouth in the overworld comes out on the rim of the
 * matching burrow in the hive, at half the coordinates; one who drops onto a mouth in the hive comes out by the
 * overworld's burrow at twice them. Players only: biters, items and the rest stay at the foot of the shaft. The move
 * waits for the end of the server tick ({@link LayerCrossing#later}) and keeps the portal cooldown, so one drop is one
 * crossing.
 */
final class BurrowCrossing {
    private BurrowCrossing() {
    }

    static void enter(ServerLevel level, BlockPos mouth, Entity entity) {
        if (!(entity instanceof ServerPlayer player) || player.isPassenger() || player.isOnPortalCooldown()) {
            return;
        }
        ResourceKey<Level> to = far(level.dimension());
        if (to == null) {
            return;
        }
        player.setPortalCooldown();
        LayerCrossing.later(player, () -> cross(player, level, mouth, to));
    }

    /** The other side of a burrow: the hive from the overworld and back; null anywhere else. */
    static @Nullable ResourceKey<Level> far(ResourceKey<Level> from) {
        if (from.equals(Level.OVERWORLD)) {
            return GlobeLayers.HIVE;
        }
        return from.equals(GlobeLayers.HIVE) ? Level.OVERWORLD : null;
    }

    /** The column the burrow at {@code centre} leads to on its far side. */
    static int[] farColumn(BlockPos centre, boolean down) {
        return down
                ? new int[] {Math.floorDiv(centre.getX(), Burrows.SCALE), Math.floorDiv(centre.getZ(), Burrows.SCALE)}
                : new int[] {centre.getX() * Burrows.SCALE, centre.getZ() * Burrows.SCALE};
    }

    private static void cross(ServerPlayer player, ServerLevel from, BlockPos mouth, ResourceKey<Level> toKey) {
        if (player.isRemoved() || player.level() != from) {
            return;
        }
        ServerLevel to = from.getServer().getLevel(toKey);
        if (to == null) {
            return; // the hive's mod isn't on this server: the burrow stays a hole
        }
        int[] column = farColumn(Burrows.centreOf(from, mouth), toKey.equals(GlobeLayers.HIVE));
        BlockPos far = Burrows.findOrDig(to, column[0], column[1]);
        // The overworld's side of the burrow is written down for the guides (#2764), old burrows too.
        BurrowIndex.dug(Burrows.top(toKey.equals(Level.OVERWORLD) ? far : Burrows.centreOf(from, mouth)));
        player.stopRiding();
        LayerCrossing.send(player, new LayerCrossing.Arrival(to, Burrows.landing(to, far), player.getYRot()));
    }
}
