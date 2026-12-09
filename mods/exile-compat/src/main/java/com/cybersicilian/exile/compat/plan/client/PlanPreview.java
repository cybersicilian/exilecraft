package com.cybersicilian.exile.compat.plan.client;

import com.projectreddog.minetorio.client.BlueprintPreview;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * The plan's tooltip picture: MineTorio's own 3D blueprint preview (its tooltip factory is registered for the
 * component it returns), honouring its "blueprint preview" client setting. Client only.
 */
public final class PlanPreview {
    private PlanPreview() {}

    public static Optional<TooltipComponent> of(CompoundTag page) {
        return BlueprintPreview.of(page);
    }
}
