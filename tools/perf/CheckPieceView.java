package com.cybersicilian.exile_core.world.structure;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Real positions, piece stages and records with offline state tokens. */
public final class CheckPieceView {
    private static final BlockState FIRST = new BlockState();
    private static final BlockState SECOND = new BlockState();

    private static StructureBlockInfo block(BlockPos p) {
        return new StructureBlockInfo(p, FIRST, null);
    }

    private static void check(PieceView view, List<StructureBlockInfo> blocks) {
        var reference = new Long2IntOpenHashMap();
        reference.defaultReturnValue(-1);
        int x = Integer.MAX_VALUE, y = x, z = x;
        int maxX = Integer.MIN_VALUE, maxY = maxX, maxZ = maxX;
        for (int i = 0; i < blocks.size(); i++) {
            var p = blocks.get(i).pos();
            reference.put(p.asLong(), i);
            x = Math.min(x, p.getX()); y = Math.min(y, p.getY()); z = Math.min(z, p.getZ());
            maxX = Math.max(maxX, p.getX()); maxY = Math.max(maxY, p.getY()); maxZ = Math.max(maxZ, p.getZ());
        }
        assert view.size() == blocks.size();
        for (var b : blocks) {
            var p = b.pos();
            for (var probe : List.of(p, p.above(), p.below(), p.north(), p.south(), p.west(), p.east(),
                    p.offset(0, 4096, 0), p.offset(1 << 26, 0, -(1 << 26)))) {
                assert view.index(probe) == reference.get(probe.asLong()) : probe;
                assert view.inside(probe) == (probe.getX() >= x && probe.getX() <= maxX
                        && probe.getY() >= y && probe.getY() <= maxY && probe.getZ() >= z && probe.getZ() <= maxZ);
            }
        }
    }

    private static void stages(Rotation rotation, Mirror mirror) {
        var start = BlockPos.ZERO;
        var hole = start.above();
        var edge = start.above(2);
        var first = List.of(block(start), block(edge), block(start));
        var piece = new PieceView(first, mirror, rotation);
        check(piece, first);
        assert piece.index(start) == 2;
        assert piece.inside(hole) && piece.index(hole) == -1;
        piece.fill(hole, SECOND);
        assert piece.worldAt(hole) == SECOND && piece.at(hole) == null;
        piece.discard();
        assert piece.settle() == first && piece.worldAt(hole) == null;
        var tag = new CompoundTag();
        piece.put(start, SECOND, tag);
        assert piece.taken(start) && piece.at(start) == FIRST && piece.worldAt(start) == SECOND;
        var second = piece.settle();
        assert second != first && first.get(2).state() == FIRST;
        assert second.get(2).nbt() == tag && piece.at(start) == SECOND && !piece.taken(start);
        piece.fill(hole, SECOND);
        var third = piece.settle();
        assert third.get(3).pos().equals(hole) && piece.world(3) == SECOND;
        check(piece, third);
        var outside = edge.offset(40000, 1, -27);
        piece.fill(outside, FIRST);
        assert !piece.inside(outside);
        var last = piece.settle();
        assert piece.index(outside) == 4 && piece.inside(outside);
        check(piece, last);
    }

    private static void snapshot() {
        var mutable = new BlockPos.MutableBlockPos(1, 1, 1);
        var piece = new PieceView(List.of(block(mutable)), Mirror.NONE, Rotation.NONE);
        mutable.set(2, 2, 2);
        assert piece.index(new BlockPos(1, 1, 1)) == 0 && piece.index(mutable) == -1;
        assert !piece.inside(mutable);
    }

    private static void allocation() {
        var cpu = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        var data = new ArrayList<StructureBlockInfo>();
        for (int i = 0; i < 65536; i++) data.add(block(new BlockPos(i & 63, i >> 12, (i >> 6) & 63)));
        long before = cpu.getCurrentThreadAllocatedBytes();
        var view = new PieceView(data, Mirror.NONE, Rotation.NONE);
        for (int i = 0; i < data.size(); i++) assert view.index(data.get(i).pos()) == i;
        long allocated = cpu.getCurrentThreadAllocatedBytes() - before;
        if (Boolean.parseBoolean(System.getProperty("exilecraft.optimize.templatePositions", "true")))
            assert allocated < 8L * data.size() : allocated;
        System.out.println("Dense piece allocated " + allocated + " bytes");
    }

    public static void main(String[] args) {
        if (!CheckPieceView.class.desiredAssertionStatus()) throw new AssertionError("Run with -ea");
        for (var rotation : Rotation.values()) for (var mirror : Mirror.values()) stages(rotation, mirror);
        snapshot();
        allocation();
        var empty = new PieceView(List.of(), Mirror.NONE, Rotation.NONE);
        assert empty.index(BlockPos.ZERO) == -1 && !empty.inside(BlockPos.ZERO);
        empty.fill(BlockPos.ZERO, FIRST);
        check(empty, empty.settle());
        var random = new Random(3709);
        for (int range : new int[]{1, 3, 10, 21, 300, 60000000}) {
            var data = new ArrayList<StructureBlockInfo>();
            for (int i = 0; i < 5000; i++)
                data.add(block(new BlockPos(random.nextInt(range) - range / 2, random.nextInt(range) - range / 2,
                        random.nextInt(range) - range / 2)));
            check(new PieceView(data, Mirror.NONE, Rotation.NONE), data);
        }
        var packed = List.of(block(new BlockPos(-33554432, -2048, -33554432)),
                block(new BlockPos(33554431, 2047, 33554431)));
        check(new PieceView(packed, Mirror.NONE, Rotation.NONE), packed);
        var extremes = List.of(block(new BlockPos(Integer.MIN_VALUE, -2048, -33554432)),
                block(new BlockPos(Integer.MAX_VALUE, 2047, 33554431)), block(BlockPos.ZERO));
        check(new PieceView(extremes, Mirror.NONE, Rotation.NONE), extremes);
        System.out.println("PieceView passed compact=" + Boolean.getBoolean("exilecraft.compact"));
    }
}
