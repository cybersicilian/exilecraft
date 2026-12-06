package com.cybersicilian.exile_tinkers.station;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.assembly.Plan;
import com.cybersicilian.exile_tinkers.assembly.PlanSource;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/**
 * Arrows are fletched on an assembly bench (#2415; the vanilla fletching table is cut): lay a head, a shaft and a
 * fletching of {@code tconstruct:arrow} as for any tool, and seating them makes {@link FletchingTable#ARROWS_PER_SET}
 * arrows of those materials, training Archery. Arrows are ammunition, so the fit's grade is not stamped on them.
 */
public final class ArrowPlans implements PlanSource {
    public static final ArrowPlans INSTANCE = new ArrowPlans();

    private ArrowPlans() {}

    @Override
    public List<Plan> plans(Level level, List<ItemStack> laid) {
        return FletchingTable.arrow().flatMap(arrow -> {
            List<IToolPart> parts = ToolPartsHook.parts(arrow.getToolDefinition());
            List<Predicate<ItemStack>> wanted = new ArrayList<>();
            for (IToolPart part : parts) wanted.add(s -> FletchingTable.fits(part, s));
            return ToolPlans.match(wanted, laid).map(ordered -> (Plan) new ArrowPlan(arrow, ordered));
        }).map(List::of).orElse(List.of());
    }

    /** A set of arrows from three laid parts, in the arrow's part order. */
    record ArrowPlan(IModifiable arrow, List<ItemStack> ordered) implements Plan {
        @Override
        public ResourceLocation id() {
            return FletchingTable.ARROW;
        }

        @Override
        public Item output() {
            return arrow.asItem();
        }

        @Override
        public ItemStack build() {
            List<MaterialVariant> materials = new ArrayList<>();
            for (ItemStack part : ordered) materials.add(MaterialVariant.of(IMaterialItem.getMaterialFromStack(part)));
            return FletchingTable.arrows(arrow, materials);
        }

        @Override
        public ItemStack finish(ForgeQuality fit) {
            return build();
        }

        @Override
        public Skill skill() {
            return Skill.ARCHERY;
        }
    }
}
