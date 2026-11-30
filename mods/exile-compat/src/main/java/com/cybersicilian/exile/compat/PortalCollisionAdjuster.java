package com.cybersicilian.exile.compat;

import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAnnotationNode;
import com.bawnorton.mixinsquared.adjuster.tools.AdjustableRedirectNode;
import com.bawnorton.mixinsquared.api.MixinAnnotationAdjuster;
import java.util.List;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sable and Immersive Portals both {@code @Redirect} the {@code collide} call in {@code Entity.move}. Sable's redirect
 * (priority 1100) wins, and Immersive Portals' then fails its {@code require = 1} check, which crashes the game.
 *
 * <p>With both mods loaded this lowers that one redirect's {@code require} to 0, so it steps aside quietly, and
 * {@code SableCollidePortalMixin} runs the same portal collision inside Sable's redirect. Nothing else in Immersive
 * Portals' {@code MixinEntity} changes (its portal state and other injections stay).
 */
public final class PortalCollisionAdjuster implements MixinAnnotationAdjuster {
    private static final String IP_MIXIN = "qouteall.imm_ptl.core.mixin.common.collision.MixinEntity";
    private static final String IP_HANDLER = "redirectHandleCollisions";

    @Override
    public AdjustableAnnotationNode adjust(
            List<String> targetClassNames, String mixinClassName, MethodNode handlerNode, AdjustableAnnotationNode annotationNode) {
        boolean target = IP_MIXIN.equals(mixinClassName.replace('/', '.'))
                && IP_HANDLER.equals(handlerNode.name)
                && annotationNode.is(Redirect.class);
        if (!target || !CompatPatch.SABLE_PORTAL_COLLISION.active()) {
            return annotationNode;
        }
        return annotationNode.as(AdjustableRedirectNode.class).withRequire(require -> 0);
    }
}
