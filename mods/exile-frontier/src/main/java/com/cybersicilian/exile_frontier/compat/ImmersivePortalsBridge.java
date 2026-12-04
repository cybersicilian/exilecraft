package com.cybersicilian.exile_frontier.compat;

import java.util.UUID;
import qouteall.imm_ptl.core.api.PortalAPI;
import qouteall.imm_ptl.core.portal.Portal;

/** {@link SeeThroughPortals} on Immersive Portals 6.x. Loaded only when Immersive Portals is (see the holder). */
final class ImmersivePortalsBridge implements SeeThroughPortals {
    @Override
    public UUID open(Spec spec) {
        Portal portal = Portal.ENTITY_TYPE.create(spec.from());
        if (portal == null) {
            throw new IllegalStateException("Immersive Portals refused to create a portal entity");
        }
        portal.setOriginPos(spec.center());
        portal.setOrientationAndSize(spec.axisW(), spec.axisH(), spec.width(), spec.height());
        portal.setDestDim(spec.to());
        portal.setDestination(spec.destination());
        portal.setInteractable(spec.interactable());
        PortalAPI.spawnServerEntity(portal);
        return portal.getUUID();
    }
}
