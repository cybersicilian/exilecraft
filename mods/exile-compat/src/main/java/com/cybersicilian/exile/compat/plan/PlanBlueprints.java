package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.rules.multiblock.plan.BlockPlan;
import com.cybersicilian.exile_core.multiblock.ConstructionPlans;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.projectreddog.minetorio.blueprint.BlueprintInfo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/**
 * Exile multiblock definitions as MineTorio blueprints (#2376, docs/multiblocks.md § Plans). The layout is the pure
 * {@link BlockPlan}; this class only reads the registries and writes MineTorio's unpacked blueprint tag:
 * {@code {Size:[x,y,z], Facing, Blocks:[{Pos:[x,y,z], State}]}}, which its preview, stamping and ghosts read as they
 * read a captured one.
 */
public final class PlanBlueprints {
    /** A pattern is written front to the south, so a builder facing north sees its front: no turn when stamped so. */
    private static final int WRITTEN_FACING = Direction.NORTH.get2DDataValue();

    private PlanBlueprints() {}

    /** Flatten the same selected symbols the journal draws. Air and free cells have no item. */
    public static BlockPlan layout(FrameGuide guide) {
        List<BlockPlan.Cell> cells = new ArrayList<>();
        for (int y = 0; y < guide.height(); y++) for (int z = 0; z < guide.depth(); z++) {
            var row = guide.layers().get(y).get(z);
            for (int x = 0; x < row.length(); x++) {
                char key = row.charAt(x);
                var material = guide.palette().get(key);
                if (material != null && !material.chosen().isEmpty())
                    cells.add(new BlockPlan.Cell(x, y, z, key, material.chosen()));
            }
        }
        return new BlockPlan(guide.width(), guide.height(), guide.depth(), cells, Set.of());
    }

    /** A definition laid out, choosing blocks by what the builder carries ({@code b -> 0} for the defaults). */
    public static Optional<BlockPlan> plan(ResourceLocation id, ToIntFunction<String> carried) {
        return MultiblockTable.INSTANCE.get(id).map(def -> ConstructionPlans.resolve(def, carried));
    }

    /** A definition's plan as a MineTorio blueprint tag, labelled with its name; empty when it is incomplete. */
    public static Optional<CompoundTag> blueprint(ResourceLocation id, String label, ToIntFunction<String> carried) {
        return plan(id, carried).filter(BlockPlan::complete).map(p -> {
            CompoundTag tag = blueprint(p);
            BlueprintInfo.set(tag, BlueprintInfo.cleanLabel(label), "", List.of());
            return tag;
        });
    }

    static CompoundTag blueprint(BlockPlan plan) {
        return blueprint(plan, null);
    }

    public static CompoundTag blueprint(BlockPlan plan, Design design) {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("Size", new int[]{plan.sizeX(), plan.sizeY(), plan.sizeZ()});
        tag.putInt("Facing", WRITTEN_FACING);
        ListTag blocks = new ListTag();
        Map<String, CompoundTag> states = new HashMap<>();
        for (BlockPlan.Cell c : plan.cells()) {
            CompoundTag block = new CompoundTag();
            block.putIntArray("Pos", new int[]{c.x(), c.y(), c.z()});
            block.put("State", design == null ? states.computeIfAbsent(c.block(), PlanBlueprints::stateOf).copy()
                    : NbtUtils.writeBlockState(design.state(c.key())));
            blocks.add(block);
        }
        tag.put("Blocks", blocks);
        return tag;
    }

    private static CompoundTag stateOf(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Block block = rl == null ? null : BuiltInRegistries.BLOCK.getOptional(rl).orElse(null);
        if (block == null) throw new IllegalArgumentException("no block " + id);
        return NbtUtils.writeBlockState(block.defaultBlockState());
    }
}
