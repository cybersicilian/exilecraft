package com.cybersicilian.exile_core.multiblock.form;

import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import rearth.oritech.util.Geometry;
import rearth.oritech.util.MachineAddonController;
import rearth.oritech.util.MultiblockMachineController;

/** Registry-driven first-construction survey. Call in an empty disposable test volume.
 * Offsets are world-axis offsets from the controller, not GameTest-relative positions.
 * A part=unsupported record means that no generic part-footprint contract was found;
 * it must not be interpreted as an empty physical or rendered footprint. */
public final class NativeOritech {
    private static final List<String> IDS = List.of(
        "augment_application_block", "simple_augment_station", "advanced_augment_station",
        "arcane_augment_station", "big_solar_panel_block", "bio_generator_block",
        "fuel_generator_block", "lava_generator_block", "steam_engine_block", "deep_drill_block",
        "destroyer_block", "drone_port_block", "laser_arm_block", "power_pole_block", "shrinker_block",
        "assembler_block", "atomic_forge_block", "centrifuge_block", "cooler_block", "foundry_block",
        "fragment_forge_block", "powered_furnace_block", "refinery_block", "refinery_module_block",
        "tainted_refinery_block", "large_storage_block", "unstable_container");

    private NativeOritech() {}

    /** Prints one record per block-state facing. Builds each native machine on a clean test site. */
    public static void enumerate(GameTestHelper h,BlockPos pos,java.util.Set<String> found) {
        var level = h.getLevel();
        if (!level.getBlockState(pos).isAir() || level.getBlockEntity(pos) != null) {
            line("status=unsupported reason=survey_cell_not_empty");
            return;
        }
        var controllers=new java.util.TreeSet<>(found);
        for (String path:IDS) controllers.add("oritech:"+path);
        for (String id : controllers) {
            var registered = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id));
            if (registered.isEmpty()) {
                line("id=" + id + " status=unsupported reason=block_not_registered");
                continue;
            }
            Block block = registered.get();
            BlockState initial = block.defaultBlockState();
            DirectionProperty facing = initial.hasProperty(BlockStateProperties.FACING)
                ? BlockStateProperties.FACING : initial.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? BlockStateProperties.HORIZONTAL_FACING : null;
            if (facing == null) {
                inspect(h, pos, id, initial, "none");
            } else {
                for (Direction direction : facing.getPossibleValues()) {
                    inspect(h, pos, id, initial.setValue(facing, direction), direction.getName());
                }
            }
        }
    }

    private static void inspect(GameTestHelper h, BlockPos pos, String id, BlockState state, String facing) {
        var level = h.getLevel();
        var placed=new java.util.LinkedHashSet<BlockPos>();
        String prefix = "id=" + id + " state_facing=" + facing;
        try {
            // The Drone Port reads its facing back from the level.
            if (!level.setBlock(pos, state, 2)) {
                line(prefix + " status=unsupported reason=set_block_failed");
                return;
            }
            var entity = level.getBlockEntity(pos);
            if (entity == null) {
                line(prefix + " status=unsupported reason=no_registered_block_entity");
                return;
            }
            String type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType()).toString();
            String header = prefix + " be_type=" + type + " be_class=" + entity.getClass().getName();
            if (!(entity instanceof MultiblockMachineController core)) {
                line(header + " status=unsupported reason=no_multiblock_controller_contract");
                return;
            }
            Direction coreFacing = core.getFacingForMultiblock();
            String cores = offsets(core.getCorePositions(), coreFacing);
            String addons = "unsupported";
            String addonFacing = "none";
            if (entity instanceof MachineAddonController addon) {
                Direction direction = addon.getFacingForAddon();
                addonFacing = direction.getName();
                addons = offsets(addon.getAddonSlots(), direction);
            }
            line(header + " status=ok core_facing=" + coreFacing.getName() + " core=" + cores
                + " addon_facing=" + addonFacing + " addon=" + addons
                + " tier=unspecified part=unsupported reason=no_generic_part_contract");
            var targets=new java.util.LinkedHashSet<BlockPos>();
            for (var point:core.getCorePositions())
                targets.add(pos.offset(Geometry.rotatePosition(point,coreFacing)));
            if (targets.isEmpty() || targets.contains(pos) || targets.size()!=core.getCorePositions().size()) {
                line(prefix+" kind=formation status=unsupported reason=no_distinct_cores");
                return;
            }
            for (var point:targets) if (!level.hasChunkAt(point) || !level.isEmptyBlock(point)) {
                line(prefix+" kind=formation status=unsupported reason=site_obstructed");
                return;
            }
            if (id.equals("oritech:unstable_container")) {
                var hidden=new java.util.LinkedHashSet<BlockPos>();
                for (var point:core.getCorePositions()) hidden.add(pos.offset(point));
                if (!hidden.equals(targets)) {
                    line(prefix+" kind=formation status=unsupported reason=hidden_footprint_differs");
                    return;
                }
                placed.addAll(targets);
                state.getBlock().setPlacedBy(level,pos,state,null,net.minecraft.world.item.ItemStack.EMPTY);
            } else {
                var block=rearth.oritech.init.BlockContent.MACHINE_CORE_2;
                if (core.initMultiblock(state)) {
                    line(prefix+" kind=formation status=unsupported reason=accepted_without_native_cores");
                    return;
                }
                for (var point:targets) {
                    placed.add(point);
                    level.setBlock(point,block.defaultBlockState(),2);
                }
                if (!core.initMultiblock(state)) {
                    line(prefix+" kind=formation status=unsupported reason=formation_refused");
                    return;
                }
            }
            if (!targets.equals(new java.util.HashSet<>(core.getConnectedCores()))
                    || targets.size()!=core.getConnectedCores().size()) {
                line(prefix+" kind=formation status=unsupported reason=unexpected_members");
                return;
            }
            NativeFaces.survey(level,pos,id,ResourceLocation.parse(id).getPath(),facing);
            NativeFrameTest.build(h,pos,id,ResourceLocation.parse(id).getPath(),facing);
            line(prefix+" kind=formation status=formed quality="+core.getCoreQuality()+" parts="+targets.size());
        } catch (RuntimeException e) {
            line(prefix + " status=unsupported reason=" + clean(e.getClass().getName() + ":" + e.getMessage()));
        } finally {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            for (var point:placed) level.setBlock(point,Blocks.AIR.defaultBlockState(),2);
        }
    }

    private static String offsets(List<Vec3i> positions, Direction facing) {
        return positions.stream().map(p -> facing == null ? p : Geometry.rotatePosition(p, facing))
            .map(p -> "(" + p.getX() + "," + p.getY() + "," + p.getZ() + ")")
            .collect(Collectors.joining(";", "[", "]"));
    }

    private static String clean(String text) {
        return text.replace('%', '_').replace(' ', '_').replace('\n', '_').replace('\r', '_');
    }

    private static void line(String record) {
        System.out.println("M3845-OR " + record);
    }
}
