package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Mounts the same cabinet on formed machines, block entity hosts and inset worktops. */
public final class MachinePlate {
    /** Beyond this, the plate isn't drawn. */
    static final double SEEN = MachinePlates.SEEN;
    static final float OUT = 0.502f;

    private MachinePlate() {}

    static Dusk.Material material(MachinePanel.Era era) {
        return switch (era) {
            case HEARTH -> Dusk.TIMBER;
            case MILL -> Dusk.BRASS;
            case FOUNDRY -> Dusk.IRON;
            case STAR -> Dusk.CERAMIC;
        };
    }

    /** Draws the plate; the pose is at the controller cell's corner, world axes (the master renderer's). */
    public static void draw(FormedMasterBlockEntity be, PoseStack pose, MultiBufferSource buffers) {
        Optional<MachinePlates.Plate> found = MachinePlates.of(be.data());
        if (found.isEmpty() || be.getLevel()==null) return;
        if (be.frameOffsets().isEmpty())
            draw(be.getLevel(), be.getBlockPos(), found.get(), pose, buffers, be.body().state());
        for (var tile : PanelWall.tiles(be)) {
            var plate = tile.mount(found.get());
            // Physical instruments remain in the world in F1. PlateOperator hides its input overlay.
            if (!inRange(Minecraft.getInstance(),be.getBlockPos(),plate)) continue;
            var operator = tile.operator() ? PlateOperator.target(Minecraft.getInstance(),be.getBlockPos(),plate,tile.shape()) : null;
            WorldCabinet.drawMount(be.getLevel(),be.getBlockPos(),plate,pose,buffers,
                    be.body().state(),operator,tile,found.get());
        }
    }

    /**
     * Draws a plate whose control cell is an offset from {@code origin}; the pose is at {@code origin}'s corner, world
     * axes. A formed machine's renderer and the block entity hosts' plates (#2588, {@link HostPlateRenderer}) share it.
     */
    public static void draw(Level level, BlockPos origin, MachinePlates.Plate plate, PoseStack pose, MultiBufferSource buffers) {
        draw(level, origin, plate, pose, buffers, null);
    }

    private static void draw(Level level, BlockPos origin, MachinePlates.Plate plate, PoseStack pose,
                             MultiBufferSource buffers, @javax.annotation.Nullable MachinePanel.Kind state) {
        if (!seen(origin, plate)) return;
        var custom = PlateStyles.of(plate.era());   // an add-on's style for this era (#705)
        Minecraft mc = Minecraft.getInstance();
        var operator=PlateOperator.target(mc,origin,plate);
        if (operator==null && custom.isPresent() && custom.get().draw(level, origin, plate, pose, buffers)) return;
        WorldCabinet.draw(level,origin,plate,pose,buffers,state,operator);
    }

    /**
     * Whether a plate at {@code origin} is drawn this frame: not with the GUI hidden (F1), and not beyond {@link #SEEN}
     * of the camera from its control cell. Callers test it before setting up a pose (#3089).
     */
    public static boolean seen(BlockPos origin, MachinePlates.Plate plate) {
        Minecraft mc = Minecraft.getInstance();
        return !mc.options.hideGui && inRange(mc,origin,plate);
    }

    private static boolean inRange(Minecraft mc,BlockPos origin,MachinePlates.Plate plate) {
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        return eye.distanceToSqr(Vec3.atCenterOf(origin.offset(plate.control()))) <= SEEN * SEEN;
    }
}
