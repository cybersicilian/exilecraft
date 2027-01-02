package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.cybersicilian.exile_core.multiblock.panel.PanelHost;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A panel may only add an inhibitor; it never changes Oritech's redstone state. */
public final class OritechPanelVeto {
    private static final Set<String> HOSTS = Set.of(
            "oritech:assembler_block", "oritech:atomic_forge_block", "oritech:centrifuge_block",
            "oritech:cooler_block", "oritech:foundry_block", "oritech:fragment_forge_block",
            "oritech:powered_furnace_block", "oritech:refinery_block", "oritech:tainted_refinery_block",
            "oritech:bio_generator_block", "oritech:fuel_generator_block", "oritech:lava_generator_block",
            "oritech:destroyer_block");

    public static boolean disabled(boolean nativeDisabled, BlockEntity host) {
        if (nativeDisabled || !HOSTS.contains(BuiltInRegistries.BLOCK.getKey(host.getBlockState().getBlock()).toString()))
            return nativeDisabled;
        if (host.getLevel() == null) return true;
        PanelHost.Input input = FrameTelemetry.nativeInput(host.getLevel(), host.getBlockPos());
        return input != PanelHost.Input.LEGACY && input != PanelHost.Input.HIGH;
    }

    private OritechPanelVeto() { }
}
