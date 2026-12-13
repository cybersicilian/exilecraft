package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.city.CityPlan;
import com.cybersicilian.exile_wilderness.city.Rect;
import com.cybersicilian.exile_wilderness.city.Side;
import com.cybersicilian.exile_wilderness.world.site.TemplateSitePiece;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * A capital's designed buildings (#3415): a building kind with a {@code template} is not built from a shell and rooms
 * but placed whole from a structure template (docs/structures-from-models.md), on the plot the planner reserved for
 * it. Each becomes a {@link TemplateSitePiece} of the city's start, laid a chunk at a time like the rest of the city,
 * after the city's own tiles so the terrace under it is levelled first.
 *
 * <p>A template's front is its south side (the model pipeline's rule: Blender's -Y is south). It is turned so that
 * side faces the building's front, about its own centre, and set so its box is exactly the planned plot.
 */
public final class CapitalTemplates {
    private CapitalTemplates() {
    }

    /** The template pieces of every templated building in the plan; a template that is missing or misfits is skipped and logged. */
    static List<TemplateSitePiece> pieces(StructureTemplateManager templates, CityPlan plan, BlockPos origin) {
        List<TemplateSitePiece> out = new ArrayList<>();
        if (plan == null) {
            return out;
        }
        for (CityPlan.Building b : plan.buildings()) {
            if (!b.kind().templated()) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(b.kind().template());
            Optional<StructureTemplate> template = id == null ? Optional.empty() : templates.get(id);
            if (template.isEmpty()) {
                ExileWilderness.LOGGER.error("Capital {}: building {} names template {}, which does not exist; its plot stays empty",
                        plan.style().id(), b.kind().id(), b.kind().template());
                continue;
            }
            Vec3i size = template.get().getSize();
            Rotation turn = turn(b.front());
            if (!fits(size, b.rect(), b.front())) {
                ExileWilderness.LOGGER.error("Capital {}: template {} is {} x {}, but building {} reserves {} x {}; set its width and depth to the template's size",
                        plan.style().id(), id, size.getX(), size.getZ(), b.kind().id(), b.rect().w(), b.rect().d());
                continue;
            }
            // Where an unmoved, turned template's box falls, and so how far to move it onto the plot.
            BoundingBox turned = template.get().getBoundingBox(TemplateSitePiece.settings(templates, id, turn), BlockPos.ZERO);
            BlockPos pos = new BlockPos(origin.getX() + b.rect().x0() - turned.minX(), origin.getY() + b.floorY(),
                    origin.getZ() + b.rect().z0() - turned.minZ());
            out.add(new TemplateSitePiece(templates, id, pos, turn, true, Optional.empty()));
        }
        return out;
    }

    /** The quarter turn that brings a template's south side round to {@code front}. */
    static Rotation turn(Side front) {
        return switch (front) {
            case SOUTH -> Rotation.NONE;
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
        };
    }

    /** Whether a template of this size, turned to {@code front}, covers the plot exactly. */
    static boolean fits(Vec3i size, Rect plot, Side front) {
        boolean sideways = front == Side.EAST || front == Side.WEST;
        return plot.w() == (sideways ? size.getZ() : size.getX()) && plot.d() == (sideways ? size.getX() : size.getZ());
    }
}
