package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.form.client.BlockFaceGrid.Vertex;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** The static housing follows fittings in controller-relative world axes. Each mounting
 * plane gets a small backing recess and a clearance envelope for the moving parts.
 * Keep other detail in the same block. The mechanism keeps its own authored pivot. */
final class FaceOpenings {
    private static final double SETBACK = 1.0 / 64;
    private final Map<BlockPos, Opening> cuts = new HashMap<>();

    static FaceOpenings of(FormedMasterBlockEntity machine) {
        var openings = new FaceOpenings();
        var level = machine.getLevel();
        if (level == null) return openings;
        var origin = machine.getBlockPos();
        for (var offset : machine.frameOffsets()) {
            var pos = origin.offset(offset);
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part)
                    || part.isRemoved() || !part.fitted() || !origin.equals(part.masterPos())) continue;
            var rack = part.rack();
            for (var face : rack.faces()) openings.add(offset, face, rack.role(face));
        }
        return openings;
    }

    // Texels from surface_layers in machine_frames.py, including contact travel and the rotating handle.
    static double depth(Role role) {
        return switch (role) {
            case FRAME -> 0;
            case CRANK -> 5.5 / 16;
            case DYNAMO, SHAFT -> 4.125 / 16;
            case RECEIVER, GENERATOR -> 3.125 / 16;
            // The optical ring starts at 3.1 texels and travels another .288.
            case OPTICAL -> 3.5 / 16;
            case PANEL -> 2.5 / 16;
            default -> 2.125 / 16;
        };
    }

    void add(BlockPos cell, Direction face, Role role) {
        if (!face.getAxis().isHorizontal() || role == Role.FRAME) return;
        cuts.computeIfAbsent(cell, ignored -> new Opening()).back(face);
        cuts.computeIfAbsent(cell.relative(face), ignored -> new Opening()).clear(face.getOpposite(), depth(role));
    }

    boolean empty() { return cuts.isEmpty(); }

    /** Large presses have tens of thousands of authored faces. Reuse each
     * original baked quad outside the occupied cells, including untouched UVs. */
    boolean touches(List<Vertex> points) {
        double minX=Double.MAX_VALUE, minY=Double.MAX_VALUE, minZ=Double.MAX_VALUE;
        double maxX=-Double.MAX_VALUE, maxY=-Double.MAX_VALUE, maxZ=-Double.MAX_VALUE;
        for (var v:points) {
            minX=Math.min(minX,v.x()); minY=Math.min(minY,v.y()); minZ=Math.min(minZ,v.z());
            maxX=Math.max(maxX,v.x()); maxY=Math.max(maxY,v.y()); maxZ=Math.max(maxZ,v.z());
        }
        for (var pos:cuts.keySet()) {
            if (minX<=pos.getX()+1 && maxX>=pos.getX() && minY<=pos.getY()+1 && maxY>=pos.getY()
                    && minZ<=pos.getZ()+1 && maxZ>=pos.getZ()) return true;
        }
        return false;
    }

    void fit(BlockPos cell, Vertex a, Vertex b, Vertex c, Vertex d, BlockFaceGrid.Sink sink) {
        var opening = cuts.get(cell);
        if (opening == null) {
            sink.emit(cell.getX(), cell.getY(), cell.getZ(), a, b, c, d);
            return;
        }
        var face = c.equals(d) ? List.of(a,b,c) : List.of(a,b,c,d);
        face = opening.trim(face, cell);
        if (face.size() < 3) return;
        BlockFaceGrid.emit(face.stream().map(p -> opening.inset(cell, p)).toList(),
                cell.getX(), cell.getY(), cell.getZ(), sink);
    }

    private static final class Opening {
        private double west, east, north, south;
        private double minX, maxX = 1, minZ, maxZ = 1;

        void back(Direction side) {
            switch (side) {
                case WEST -> minX = SETBACK;
                case EAST -> maxX = 1 - SETBACK;
                case NORTH -> minZ = SETBACK;
                case SOUTH -> maxZ = 1 - SETBACK;
                default -> {}
            }
        }

        void clear(Direction side, double amount) {
            switch (side) {
                case WEST -> west = amount;
                case EAST -> east = amount;
                case NORTH -> north = amount;
                case SOUTH -> south = amount;
                default -> {}
            }
        }

        List<Vertex> trim(List<Vertex> face, BlockPos cell) {
            int x = cell.getX(), z = cell.getZ();
            if (west > 0) face = BlockFaceGrid.clip(face, 0, x + west, true);
            if (east > 0) face = BlockFaceGrid.clip(face, 0, x + 1 - east, false);
            if (north > 0) face = BlockFaceGrid.clip(face, 2, z + north, true);
            if (south > 0) face = BlockFaceGrid.clip(face, 2, z + 1 - south, false);
            return face;
        }

        Vertex inset(BlockPos cell, Vertex p) {
            double x = Math.clamp(p.x(), cell.getX() + minX, cell.getX() + maxX);
            double z = Math.clamp(p.z(), cell.getZ() + minZ, cell.getZ() + maxZ);
            return new Vertex(x, p.y(), z, p.u(), p.v());
        }
    }
}
