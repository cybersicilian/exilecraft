package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Read-only diagnosis of the native drill's current scan footprint. */
public final class DrillService {
    private static final TagKey<Block> NODES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("oritech", "resource_nodes"));
    private DrillService() {}

    /** Caller must enforce service-rail authorization and payment before reporting this result. */
    public static String inspect(BlockEntity owner, Direction face) {
        if (owner == null || face == null || owner.isRemoved() || owner.getLevel() == null
                || owner.getLevel().isClientSide() || !owner.getLevel().hasChunkAt(owner.getBlockPos())
                || owner.getLevel().getBlockEntity(owner.getBlockPos()) != owner
                || !owner.getClass().getName().equals("rearth.oritech.block.entity.interaction.DeepDrillEntity")
                || !BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString().equals("oritech:deep_drill_block")
                || !owner.getBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return null;
        var level = owner.getLevel();
        Direction facing = owner.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        // Geometry.rotatePosition((1,-1,0), facing) in Oritech, not the controller's facing.
        BlockPos center = switch (facing) {
            case NORTH -> owner.getBlockPos().offset(0, -1, 1);
            case SOUTH -> owner.getBlockPos().offset(0, -1, -1);
            case WEST -> owner.getBlockPos().offset(1, -1, 0);
            case EAST -> owner.getBlockPos().offset(-1, -1, 0);
            default -> throw new IllegalStateException("horizontal facing required");
        };
        List<String> nodes = new ArrayList<>();
        List<String> obstructions = new ArrayList<>();
        int unknown = 0;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            for (int y = 0; y >= -2; y--) {
                BlockPos at = center.offset(x, y, z);
                if (!level.hasChunkAt(at) || level.isOutsideBuildHeight(at)) { unknown++; break; }
                var state = level.getBlockState(at);
                if (state.is(NODES)) { nodes.add(location(at)); break; }
                if (!state.isAir()) {
                    obstructions.add(location(at) + " (" + BuiltInRegistries.BLOCK.getKey(state.getBlock()) + ")");
                    break;
                }
            }
        }
        String cached = "unknown";
        try {
            Object value = owner.getClass().getField("targetedOre").get(owner);
            if (value instanceof List<?> list) cached = Integer.toString(list.size());
        } catch (ReflectiveOperationException | SecurityException ignored) { /* Version mismatch: do not guess. */ }
        var output = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                owner.getBlockPos(), face);
        String stock = "unknown (native single-slot capability unavailable)";
        if (output != null && output.getSlots() == 1) {
            var stack = output.getStackInSlot(0);
            stock = stack.isEmpty() ? "empty" : stack.getCount() >= stack.getMaxStackSize()
                    ? "full (native work stops)" : "occupied (" + stack.getCount() + "/" + stack.getMaxStackSize() + ")";
        }
        String result = "Native spoil slot: " + stock + ". Drill scan center " + location(center) + "; cached node entries: " + cached
                + ". Current visible nodes: " + (nodes.isEmpty() ? "none" : String.join(", ", nodes)) + ". ";
        if (!obstructions.isEmpty()) result += "First blocking blocks by column: " + String.join(", ", obstructions)
                + ". Check below them; clear only where safe to expose a node. ";
        if (unknown > 0) result += unknown + " columns uninspected (unloaded or outside build height); inspect when accessible. ";
        return result + "The drill has no replaceable head or tool-wear slot. After changing the footprint, "
                + "use the native controller to rescan; inspect its output route and power if it still stops.";
    }

    private static String location(BlockPos pos) {
        return "(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }
}
