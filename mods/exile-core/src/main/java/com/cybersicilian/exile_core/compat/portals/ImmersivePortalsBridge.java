package com.cybersicilian.exile_core.compat.portals;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import qouteall.imm_ptl.core.api.PortalAPI;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.PortalManipulation;
import qouteall.imm_ptl.core.portal.nether_portal.BlockPortalShape;
import qouteall.q_misc_util.my_util.DQuaternion;

/** {@link SeeThroughPortals} on Immersive Portals 6.x. Loaded only when Immersive Portals is (see the holder). */
final class ImmersivePortalsBridge implements SeeThroughPortals {
    private static final DQuaternion FLIP = DQuaternion.rotationByDegrees(new Vec3(1, 0, 0), 180);

    @Override
    public List<UUID> open(Link link) {
        Portal portal = Portal.ENTITY_TYPE.create(link.from());
        if (portal == null) {
            throw new IllegalStateException("Immersive Portals refused to create a portal entity");
        }
        Face face = link.face();
        portal.setOriginPos(face.center());
        if (face.cells() != null) {
            // Immersive Portals' own shape cutter: a rectangle when the cells fill their box, else a mesh of them.
            new BlockPortalShape(face.cells(), Direction.Axis.Y).initPortalAxisShape(portal, face.center(), Direction.UP);
        } else {
            portal.setOrientationAndSize(face.axisW(), face.axisH(), face.width(), face.height());
        }
        portal.setDestDim(link.to());
        portal.setDestination(link.destination());
        // An unturned portal keeps no rotation at all (null), as Immersive Portals' own portals do.
        if (link.turn() == Turn.FLIP) portal.setRotationTransformationD(FLIP);
        else if (link.turn().yawDegrees() != 0) {
            // A positive rotation about +y takes +x to -z: Turn's counter-clockwise-from-above quarter turns.
            portal.setRotationTransformationD(DQuaternion.rotationByDegrees(new Vec3(0, 1, 0), link.turn().yawDegrees()));
        }
        dress(portal, link);
        PortalAPI.spawnServerEntity(portal);
        List<UUID> ids = new ArrayList<>(2);
        ids.add(portal.getUUID());
        if (link.bothWays()) {
            Portal back = PortalAPI.createReversePortal(portal);
            dress(back, link);
            back.setTeleportable(link.backTeleports());
            PortalAPI.spawnServerEntity(back);
            ids.add(back.getUUID());
        }
        return ids;
    }

    @Override
    public boolean close(ServerLevel level, UUID id) {
        Entity entity = level.getEntity(id);
        if (!(entity instanceof Portal portal)) return false;
        PortalManipulation.removeConnectedPortals(portal, p -> {});
        portal.remove(Entity.RemovalReason.KILLED);
        return true;
    }

    private static void dress(Portal portal, Link link) {
        portal.setInteractable(link.interactable());
        portal.portalTag = link.tag();
        if (!link.onArrive().isEmpty()) portal.setCommandsOnTeleported(link.onArrive());
    }
}
