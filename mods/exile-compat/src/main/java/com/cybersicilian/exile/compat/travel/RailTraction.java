package com.cybersicilian.exile.compat.travel;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.trains.entity.Carriage;
import de.mrjulsen.wires.WiresApi;
import de.mrjulsen.wires.graph.WireGraph;
import de.mrjulsen.wires.graph.WireGraphManager;
import de.mrjulsen.wires.graph.WireNode;
import de.mrjulsen.wires.graph.data.node.BlockConnectorNodeData;
import java.util.List;
import java.util.UUID;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.joml.Vector3d;

/** One powered span pays for one Create burn call. Never load chunks or walk the rail network. */
public final class RailTraction {
    private static final int COST = (int) Math.ceilDiv(EnergyUnits.JOULES_PER_BURN_TICK, EnergyUnits.JOULES_PER_FE);
    private static final ResourceLocation COLLECTOR = ResourceLocation.parse("pantographsandwires:pantograph");
    private static final ResourceLocation FEED = ResourceLocation.parse("pantographsandwires:tensioning_device");

    private RailTraction() {}

    public static boolean pay(List<Carriage> carriages) {
        boolean[] paid = {false};
        for (Carriage carriage : carriages) {
            carriage.forEachPresentEntity(entity -> {
                if (paid[0] || !(entity.level() instanceof ServerLevel level) || entity.getContraption() == null) return;
                for (var actor : entity.getContraption().getActors()) {
                    MovementContext ctx = actor.getRight();
                    if (ctx == null || ctx.disabled || ctx.position == null || ctx.rotation == null
                            || ctx.blockEntityData == null || !ctx.blockEntityData.getBoolean("IsExpandable")
                            || !COLLECTOR.equals(BuiltInRegistries.BLOCK.getKey(ctx.state.getBlock()))) continue;
                    if (contact(level, ctx)) {
                        paid[0] = true;
                        return;
                    }
                }
            });
            if (paid[0]) return true;
        }
        return false;
    }

    private static boolean contact(ServerLevel level, MovementContext ctx) {
        WireGraph graph = WireGraphManager.get(level, WiresApi.PAW_CATENARY_WIRES);
        if (graph == null) return false;
        // Match PAW's facing correction and collector sweep on the server, without a client block entity.
        Direction face = ctx.state.getValue(HorizontalDirectionalBlock.FACING);
        if (face.getAxis() == Direction.Axis.X) face = face.getOpposite();
        double yaw = face.toYRot();
        Vec3 forward = ctx.rotation.apply(VecHelper.rotate(new Vec3(0, 0, 1), yaw, Direction.Axis.Y));
        Vec3 right = ctx.rotation.apply(VecHelper.rotate(new Vec3(1, 0, 0), yaw, Direction.Axis.Y));
        Vec3 up = ctx.rotation.apply(new Vec3(0, 1, 0));
        Vec3 base = ctx.position.add(0, 0.81640625 - 0.5, 0).add(forward.scale(0.25));
        Vec3 half = right.scale(1.25);
        AABB bottom = new AABB(base.subtract(half), base.add(half));
        AABB sweep = bottom.expandTowards(up.scale(3.6)).inflate(1e-7);
        double lowest = 3.6;
        UUID span = null;
        BlockPos lo = BlockPos.containing(sweep.minX, sweep.minY, sweep.minZ);
        BlockPos hi = BlockPos.containing(sweep.maxX, sweep.maxY, sweep.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(lo, hi)) {
            if (!level.hasChunkAt(pos)) continue;
            for (var wire : graph.getCollisionsInBlock(pos)) {
                for (var part : wire.collisionsInBlock(pos)) {
                    if (!"contact".equals(part.getWireName())) continue;
                    Vec3 a = relative(part.getAbsoluteInVector(), base);
                    Vec3 b = relative(part.getAbsoluteOutVector(), base);
                    double height = intersection(a, b, forward, up, right);
                    if (height >= 0 && height < lowest) {
                        lowest = height;
                        span = wire.getId();
                    }
                }
            }
        }
        if (span == null) return false;
        var edge = graph.getEdge(span);
        return edge != null && (draw(level, graph.getNode(edge.getNodeAId()))
                || draw(level, graph.getNode(edge.getNodeBId())));
    }

    private static Vec3 relative(Vector3d point, Vec3 base) {
        return new Vec3(point.x - base.x, point.y - base.y, point.z - base.z);
    }

    // The segment must cross the collector plane within the width of the strip.
    static double intersection(Vec3 a, Vec3 b, Vec3 normal, Vec3 up, Vec3 right) {
        double start = a.dot(normal);
        double delta = start - b.dot(normal);
        if (Math.abs(delta) < 1e-9) return -1;
        double t = start / delta;
        if (t < 0 || t > 1) return -1;
        Vec3 hit = a.lerp(b, t);
        return Math.abs(hit.dot(right)) <= 1.25 ? hit.dot(up) : -1;
    }

    private static boolean draw(ServerLevel level, WireNode node) {
        if (node == null || !(node.getData() instanceof BlockConnectorNodeData connector)) return false;
        BlockPos pos = connector.getPos();
        if (!level.hasChunkAt(pos)
                || !FEED.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))) return false;
        for (Direction side : Direction.values()) {
            BlockPos source = pos.relative(side);
            if (!level.hasChunkAt(source)) continue;
            var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, source, side.getOpposite());
            if (energy != null && energy.canExtract() && energy.extractEnergy(COST, true) == COST)
                return energy.extractEnergy(COST, false) == COST;
        }
        return false;
    }
}
