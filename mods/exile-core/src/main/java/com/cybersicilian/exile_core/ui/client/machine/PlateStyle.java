package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * How a machine's plate is drawn for one era (#705): bezel, background and widgets. Exile Core's own looks
 * ({@link MachinePlate}) cover every era; an add-on replaces an era's style through {@link PlateStyles#register}, e.g.
 * the private CelesTech adapter installs its monitor renderer for {@code Era.STAR} (Acts 8-9). Core depends on no
 * add-on: it only calls this interface. A style may draw the plate as a lit screen or hologram instead of a flat plate.
 */
@FunctionalInterface
public interface PlateStyle {
    /**
     * Draws {@code plate}; the pose is at {@code origin}'s corner in world axes (as for {@link MachinePlate#draw}).
     * Return false to decline, and Core's own look draws instead.
     */
    boolean draw(Level level, BlockPos origin, MachinePlates.Plate plate, PoseStack pose, MultiBufferSource buffers);
}
