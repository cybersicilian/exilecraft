package com.cybersicilian.exile.compat;

import com.mojang.logging.LogUtils;
import java.util.function.UnaryOperator;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import qouteall.imm_ptl.core.IPGlobal;
import qouteall.imm_ptl.core.collision.PortalCollisionHandler;
import qouteall.imm_ptl.core.ducks.IEEntity;

/**
 * Immersive Portals' collision step ({@code MixinEntity.redirectHandleCollisions} in 6.0.7), with vanilla's
 * {@code collide} passed in. Kept line for line with upstream so the behaviour matches it; only the caller changes.
 */
public final class PortalCollision {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Upstream skips collision past 60 blocks a tick, and drops cross-portal results past 20. */
    private static final double MAX_MOVE_SQR = 3600.0;
    private static final double MAX_PORTAL_RESULT_SQR = 400.0;
    private static int logBudget = 20;

    private PortalCollision() {
    }

    public static Vec3 collide(Entity entity, Vec3 move, UnaryOperator<Vec3> vanillaCollide) {
        if (!IPGlobal.enableServerCollision && !entity.level().isClientSide()) {
            return entity instanceof Player ? move : Vec3.ZERO;
        }
        if (move.lengthSqr() > MAX_MOVE_SQR) {
            log("[exile_compat] Skipping collision: {} moves too fast {}", entity, move);
            return Vec3.ZERO;
        }
        PortalCollisionHandler handler = ((IEEntity) entity).ip_getPortalCollisionHandler();
        if (IPGlobal.crossPortalCollision && handler != null && handler.hasCollisionEntry()) {
            Vec3 result = handler.handleCollision(entity, move);
            if (result.lengthSqr() > MAX_PORTAL_RESULT_SQR) {
                log("[exile_compat] Cross-portal collision result too large for {}: {}", entity, result);
                return Vec3.ZERO;
            }
            return result;
        }
        return vanillaCollide.apply(move);
    }

    private static void log(String message, Object entity, Vec3 value) {
        if (logBudget > 0) {
            logBudget--;
            LOGGER.error(message, entity, value);
        }
    }
}
