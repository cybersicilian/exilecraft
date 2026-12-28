import com.cybersicilian.exile_core.client.perf.QuarterTurn;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.Random;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.*;
import voltaic.common.block.voxelshapes.VoxelShapeProvider;

/** Toggle only the batch step on top of the same live set of transformed classes. */
public class QuarterCheck {
    static final String KEY = "exilecraft.optimize.voltaicBatches";
    static final ThreadMXBean COST = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);

    static void measure(boolean batch) {
        System.setProperty(KEY, Boolean.toString(batch));
        long bytes = COST.getCurrentThreadAllocatedBytes();
        long cpu = COST.getCurrentThreadCpuTime();
        TurnCheck.run();
        cpu = COST.getCurrentThreadCpuTime() - cpu;
        bytes = COST.getCurrentThreadAllocatedBytes() - bytes;
        System.out.printf("voltaicBatches=%s bytes=%d cpu_ns=%d%n", batch, bytes, cpu);
    }

    static void compare(VoxelShape source, Direction start) {
        System.clearProperty(KEY);
        var a = VoxelShapeProvider.createShapes(source, start);
        System.setProperty(KEY, "true");
        var b = VoxelShapeProvider.createShapes(source, start);
        for (var dir : Direction.values()) {
            var x = a[dir.ordinal()];
            var y = b[dir.ordinal()];
            if (x == null || y == null) {
                assert x == y;
                continue;
            }
            assert (x == source) == (y == source);
            AxisCheck.compare(x, y);
        }
    }

    static VoxelShape row(int count, double shift) {
        VoxelShape s = Shapes.empty();
        for (int i = 0; i < count; i++) {
            double x = i / 64.0 + shift;
            s = Shapes.joinUnoptimized(s, Shapes.create(x, 0, 0, x + 1.0 / 128, 1, 1), BooleanOp.OR);
        }
        return s;
    }

    public static void main(String[] args) throws Exception {
        Class.forName("electrodynamics.common.block.voxelshapes.ElectrodynamicsVoxelShapes");
        Class.forName("nuclearscience.common.block.voxelshapes.NuclearScienceVoxelShapes");
        assert TurnCheck.inputs.size() == 39;
        int supported = 0;
        for (var in : TurnCheck.inputs) {
            compare(in.source(), in.start());
            if (QuarterTurn.tryTurn(in.source()) != null) supported++;
        }
        assert supported >= 22 : supported;
        System.out.println("PASS 39 installed machines, eligible first turns " + supported);
        assert QuarterTurn.tryTurn(Shapes.block()) == null;
        assert QuarterTurn.tryTurn(row(3, 0)) == null;
        assert QuarterTurn.tryTurn(row(4, 0)) != null;
        assert QuarterTurn.tryTurn(row(33, 0)) == null;
        assert QuarterTurn.tryTurn(row(4, -6)) == null;
        assert QuarterTurn.tryTurn(row(4, 0.0000005)) == null;
        var rng = new Random(3709);
        var h = VoxelShapeProvider.HORIZONTAL_DIRECTIONS;
        for (int i = 0; i < 360; i++) {
            VoxelShape acc = Shapes.empty();
            double grid = switch(i % 4) { case 0 -> 16; case 1 -> 256; case 2 -> 71; default -> 13.071; };
            for (int j = 0; j < 4 + i % 9; j++) {
                double x = (rng.nextInt(40) - 8) / grid, y = (rng.nextInt(40) - 8) / grid;
                double z = (rng.nextInt(40) - 8) / grid;
                var part = Shapes.create(x, y, z, x + 5 / grid, y + 4 / grid, z + 7 / grid);
                acc = Shapes.joinUnoptimized(acc, part, BooleanOp.OR);
            }
            compare(acc, h[i % 4]);
        }
        System.out.println("PASS 360 generated shapes, guard cases, coordinate bits, ordered boxes and occupancy");
        for (boolean batch : new boolean[]{true, false, false, true}) measure(batch);
    }
}
