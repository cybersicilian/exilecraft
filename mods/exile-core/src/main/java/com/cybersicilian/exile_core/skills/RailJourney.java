package com.cybersicilian.exile_core.skills;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Ask a scheduled train, or follow the connected track of a cart to an actual brake or rail end. */
final class RailJourney {
    private RailJourney() {}

    static boolean train(Entity e) { return ModList.get().isLoaded("create") && Trains.carriage(e); }

    private static final class Trains {
        static boolean carriage(Entity e) {
            return e instanceof com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
        }
        static BlockPos stop(ServerPlayer p) {
            var car = (com.simibubi.create.content.trains.entity.CarriageContraptionEntity)
                    (p.getVehicle() instanceof RoofSeat seat ? seat.train() : p.getVehicle());
            var carriage = car.getCarriage();
            if (carriage == null || carriage.train == null || carriage.train.navigation == null) return null;
            var station = carriage.train.navigation.destination;
            return station != null && p.level().dimension().equals(station.getBlockEntityDimension())
                    ? station.getBlockEntityPos() : null;
        }
    }

    static Direction toward(RailShape shape, Direction entry, Vec3 motion) {
        Direction result = null;
        double best = -Double.MAX_VALUE;
        for (Direction exit : Direction.Plane.HORIZONTAL) {
            if (exit == entry || RailEar.height(shape,exit) < 0) continue;
            double dot = motion.x * exit.getStepX() + motion.z * exit.getStepZ();
            if (dot > best) {
                result = exit;
                best = dot;
            } else if (Math.abs(dot - best) < 1e-6) result = null;
        }
        return result;
    }

    private static BlockPos track(ServerLevel level, Minecart cart) {
        var pos = cart.blockPosition();
        return RailEar.shape(level,pos,cart) != null ? pos : pos.below();
    }

    static Direction kick(ServerPlayer p, Minecart cart) {
        var shape = RailEar.shape(p.serverLevel(),track(p.serverLevel(),cart),cart);
        if (shape == null) return null;
        Direction exit = toward(shape,null,p.getLookAngle());
        if (exit == null || p.getLookAngle().dot(Vec3.atLowerCornerOf(exit.getNormal())) < .25) return null;
        return exit;
    }

    static BlockPos destination(ServerPlayer p) {
        if (train(p.getVehicle()) || p.getVehicle() instanceof RoofSeat seat && train(seat.train())) return Trains.stop(p);
        if (!(p.getVehicle() instanceof Minecart cart)) return null;
        var motion = cart.getDeltaMovement();
        if (motion.horizontalDistanceSqr() < .0001) motion = p.getLookAngle();
        return stop(p.serverLevel(),cart,track(p.serverLevel(),cart),motion);
    }

    static BlockPos stop(ServerLevel level, Minecart cart, BlockPos at, Vec3 motion) {
        var seen = new HashSet<BlockPos>();
        Direction entry = null;
        while (seen.size() < 192 && seen.add(at)) {
            var shape = RailEar.shape(level,at,cart);
            if (shape == null) return null;
            var state = level.getBlockState(at);
            if (entry != null && state.is(Blocks.POWERED_RAIL) && !state.getValue(PoweredRailBlock.POWERED)) return at;
            Direction exit = toward(shape,entry,motion);
            if (exit == null) return null;
            var next = at.relative(exit).above(RailEar.height(shape,exit));
            if (!level.hasChunkAt(next)) return null;
            entry = exit.getOpposite();
            var flat = RailEar.shape(level,next,cart);
            if (flat != null && RailEar.height(flat,entry) == 0) at = next;
            else {
                var slope = RailEar.shape(level,next.below(),cart);
                if (slope == null || RailEar.height(slope,entry) != 1) return seen.size() == 1 ? null : at;
                at = next.below();
            }
        }
        return null;
    }
}
