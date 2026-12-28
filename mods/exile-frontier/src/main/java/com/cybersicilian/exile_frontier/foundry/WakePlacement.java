package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.reach.ReturnFooting;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A permanent entry in the ledger is only a preference for this wake. Check the room on the server thread. */
final class WakePlacement {
    private WakePlacement() {}

    static CryopodBlockEntity freePod(ServerLevel level, ServerPlayer player, CryoData.Pod home,
                                       List<CryoData.Pod> pods) {
        return select(home, pods, pod -> {
            if (!(level.getBlockEntity(pod.at()) instanceof CryopodBlockEntity be) || be.busy()) return null;
            return vacant(level, player, podSpace(pod)) ? be : null;
        });
    }

    /** Return the first usable destination without keeping a rejected candidate as a fallback. */
    static <T> T select(CryoData.Pod home, List<CryoData.Pod> pods, Function<CryoData.Pod, T> available) {
        T preferred = available.apply(home);
        if (preferred != null) return preferred;
        for (CryoData.Pod pod : pods) {
            if (pod.equals(home)) continue;
            T other = available.apply(pod);
            if (other != null) return other;
        }
        return null;
    }

    private static AABB podSpace(CryoData.Pod pod) {
        return new AABB(pod.at()).expandTowards(0, 1, 0);
    }

    private static boolean vacant(ServerLevel level, ServerPlayer player, AABB box) {
        // A first wake's camera holds the player longer than the door cycle. Players can also just stand there.
        return level.getEntitiesOfClass(Player.class, box, p -> p != player && p.isAlive() && !p.isSpectator()).isEmpty();
    }

    /** Only a login saved inside a reused or interrupted pod needs moving. Never restart somebody else's cycle. */
    static void rejoin(ServerPlayer player, List<CryoData.Pod> pods) {
        ServerLevel level = player.serverLevel();
        if (level != player.server.overworld()) return;
        for (CryoData.Pod pod : pods) {
            if (!pod.at().equals(player.blockPosition())) continue;
            if (level.getBlockEntity(pod.at()) instanceof CryopodBlockEntity be) {
                if (be.waking(player)) return;
                if (!be.busy() && vacant(level, player, podSpace(pod))) {
                    // The door state survives a restart, the timer does not.
                    CryopodBlock.setOpen(level, pod.at(), true);
                    return;
                }
            }
            land(level, player, pod);
            return;
        }
    }

    static boolean land(ServerLevel level, ServerPlayer player, CryoData.Pod home) {
        var size = player.getDimensions(Pose.STANDING);
        BlockPos at = aisle(home, pos -> {
            Vec3 feet = Vec3.atBottomCenterOf(pos);
            return ReturnFooting.safe(level, feet, size, player) && vacant(level, player, size.makeBoundingBox(feet));
        });
        if (at == null) return false;
        player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, home.out().toYRot(), 8.0F);
        player.setDeltaMovement(0, 0, 0);
        player.fallDistance = 0;
        return true;
    }

    /** Start beyond the doorway, then search only the interior of the hall centred above the Foundry shaft. */
    static BlockPos aisle(CryoData.Pod home, Predicate<BlockPos> safe) {
        BlockPos start = home.at().relative(home.out(), 3);
        int r = WakeHall.R - 2;
        for (BlockPos pos : BlockPos.withinManhattan(start, 2 * r, 0, 2 * r)) {
            if (Math.abs(pos.getX()) <= r && Math.abs(pos.getZ()) <= r && safe.test(pos)) return pos.immutable();
        }
        return null;
    }
}
