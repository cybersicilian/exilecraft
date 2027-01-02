package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Checks both declared mount arrangements at all four controller orientations. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MillMountGameTest {
    private static final String DRAWING = "celestech:magnetic_rolling_mill/magnetic_rolling_mill/horizontal/";
    private MillMountGameTest() {}

    @GameTest(template = "empty", batch = "mill_mounts")
    public static void bothMountArrangementsRotateWithTheirFaces(GameTestHelper h) {
        for (int turn = 0; turn < 4; turn++) {
            var layout = NativeFrames.get(DRAWING + turn);
            h.assertTrue(layout != null, "missing mill drawing turn " + turn);
            check(h, layout, turn, new BlockPos(2, -1, -1), Direction.NORTH, FrameSocket.Role.OUTPUT);
            check(h, layout, turn, new BlockPos(0, -1, -1), Direction.WEST, FrameSocket.Role.OUTPUT);
            check(h, layout, turn, new BlockPos(2, -1, 0), Direction.EAST, FrameSocket.Role.RECEIVER);
            check(h, layout, turn, new BlockPos(1, -1, 1), Direction.SOUTH, FrameSocket.Role.RECEIVER);
        }
        h.succeed();
    }

    private static void check(GameTestHelper h, NativeFrames.Layout layout, int turn,
                              BlockPos offset, Direction face, FrameSocket.Role role) {
        int x = offset.getX(), z = offset.getZ();
        for (int i = 0; i < turn; i++) {
            int nextX = -z;
            z = x;
            x = nextX;
            face = face.getClockWise();
        }
        var at = new BlockPos(x, offset.getY(), z);
        h.assertTrue(layout.frames().contains(at), "mount must be a paid frame member");
        h.assertTrue(layout.allows(at, face, role), "declared mount rejected: " + turn + " " + role);
        h.assertFalse(layout.allows(at, face.getOpposite(), role), "opposite face accepted: " + turn + " " + role);
    }
}
