package com.cybersicilian.exile_core.compat.create;

import com.cybersicilian.exile_core.lockpick.Locks;
import com.simibubi.create.content.logistics.box.PackageEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Only the stalled transport knows what it is waiting on. Never pull from a neighbour's inventory. */
public interface Obstruction {
    boolean exile$clear(ServerPlayer player);

    static boolean access(ServerPlayer p,BlockPos pos) {
        var l = p.serverLevel();
        return p.mayBuild() && !p.isSpectator() && l.hasChunkAt(pos) && l.getWorldBorder().isWithinBounds(pos)
                && l.mayInteract(p,pos) && p.mayUseItemAt(pos,Direction.UP,p.getMainHandItem())
                && !Locks.keepsOut(l,pos,p);
    }

    static boolean moveAside(ServerPlayer p, Entity piece, AABB mouth) {
        if (piece == null || piece.level()!=p.level() || !piece.isAlive() || piece.isPassenger()
                || piece.isVehicle() || !mouth.intersects(piece.getBoundingBox()) || !access(p,piece.blockPosition())) return false;
        if (piece instanceof ItemEntity drop) {
            if (drop.getTarget()!=null && !p.getUUID().equals(drop.getTarget())) return false;
        } else if (!(piece instanceof PackageEntity)) return false;
        var world = p.serverLevel();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Vec3 offset = Vec3.atLowerCornerOf(d.getNormal()).scale(1.25);
            AABB from = piece.getBoundingBox(), end = from.move(offset);
            if (end.intersects(mouth) || !access(p,BlockPos.containing(end.getCenter()))
                    || !world.noCollision(piece,from.expandTowards(offset))) continue;
            piece.setPos(piece.position().add(offset));
            piece.hurtMarked = true;
            return true;
        }
        return false;
    }
}
