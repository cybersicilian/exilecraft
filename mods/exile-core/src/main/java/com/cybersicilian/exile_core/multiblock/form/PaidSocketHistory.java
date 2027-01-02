package com.cybersicilian.exile_core.multiblock.form;

import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Preserve already-paid positions removed by the approach and scaffold revisions.
 * Coordinates are relative to the historical controller, before rotation. This set
 * cannot place a frame, form a structure, restore a missing fitting or authorize a
 * new role. A removed fitting can be installed again only on a current socket. */
final class PaidSocketHistory {
    private PaidSocketHistory() {}
    private record Face(int x,int y,int z,int dx,int dz) {}
    private record Course(Set<String> roles, Set<Face> faces) {}

    // Delta from the paid A90 drawings (f7ff9cbcdc2e), not an extra build menu.
    private static final Map<String,Course> COURSES=Map.ofEntries(
            Map.entry("exile_core:ballast_breaker",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-3,1,-1,0,-1)))),
            Map.entry("exile_core:charge_retort",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-2,1,-2,0,-1)))),
            Map.entry("exile_core:deep_bore",new Course(Set.of("drain", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,-3,-1,-1,0),
                        new Face(-1,-3,-1,0,-1),
                        new Face(-1,-2,-1,-1,0),
                        new Face(-1,-2,-1,0,-1),
                        new Face(-1,-1,-1,-1,0),
                        new Face(-1,-1,-1,0,-1),
                        new Face(-1,-1,1,-1,0),
                        new Face(-1,-1,1,0,1),
                        new Face(1,-3,-1,0,-1),
                        new Face(1,-3,-1,1,0),
                        new Face(1,-3,1,0,1),
                        new Face(1,-3,1,1,0),
                        new Face(1,-2,-1,0,-1),
                        new Face(1,-2,-1,1,0),
                        new Face(1,-2,1,0,1),
                        new Face(1,-2,1,1,0),
                        new Face(1,-1,-1,0,-1),
                        new Face(1,-1,-1,1,0),
                        new Face(1,-1,1,0,1),
                        new Face(1,-1,1,1,0)))),
            Map.entry("exile_core:evaporation_tower_4",new Course(Set.of("fluid", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,0,-2,0,-1)))),
            Map.entry("exile_core:evaporation_tower_6",new Course(Set.of("fluid", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,0,-2,0,-1)))),
            Map.entry("exile_core:evaporation_tower_8",new Course(Set.of("fluid", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,0,-2,0,-1)))),
            Map.entry("exile_core:glazing_lehr",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,-1,-1,0,-1)))),
            Map.entry("exile_core:grain_silo_5",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,-1,-4,0,-1)))),
            Map.entry("exile_core:grain_silo_7",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,-1,-4,0,-1)))),
            Map.entry("exile_core:grain_silo_9",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,-1,-4,0,-1)))),
            Map.entry("exile_core:gravel_riddle",new Course(Set.of("crank", "input", "output", "panel", "relay", "shaft", "signal"),
                    Set.of(new Face(-1,0,0,0,-1)))),
            Map.entry("exile_core:greenhouse_5x5",new Course(Set.of("fluid", "input", "panel", "relay", "signal"),
                    Set.of(new Face(-1,0,-4,-1,0)))),
            Map.entry("exile_core:greenhouse_7x7",new Course(Set.of("fluid", "input", "panel", "relay", "signal"),
                    Set.of(new Face(-2,0,-6,-1,0)))),
            Map.entry("exile_core:greenhouse_9x9",new Course(Set.of("fluid", "input", "panel", "relay", "signal"),
                    Set.of(new Face(-3,0,-8,-1,0)))),
            Map.entry("exile_core:horizon_scope",new Course(Set.of("input", "panel", "relay", "signal"),
                    Set.of(new Face(-1,0,-2,-1,0),
                        new Face(-1,0,-2,0,-1)))),
            Map.entry("exile_core:kiln_1",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,-2,-1,0,-1)))),
            Map.entry("exile_core:kiln_2",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,-3,-1,0,-1)))),
            Map.entry("exile_core:kiln_2_mirrored",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,-3,-1,0,-1)))),
            Map.entry("exile_core:kiln_3",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-2,-4,-2,0,-1)))),
            Map.entry("exile_core:kiln_4",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-2,-5,-2,0,-1)))),
            Map.entry("exile_core:kiln_4_mirrored",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-2,-5,-2,0,-1)))),
            Map.entry("exile_core:kiln_5",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-3,-6,-3,0,-1)))),
            Map.entry("exile_core:latex_works",new Course(Set.of("dynamo", "fluid", "input", "meter", "output", "panel", "receiver", "relay", "signal"),
                    Set.of(new Face(-1,0,-1,0,-1)))),
            Map.entry("exile_core:pulp_beater",new Course(Set.of("crank", "input", "output", "panel", "relay", "shaft", "signal"),
                    Set.of(new Face(-1,-2,-1,0,-1)))),
            Map.entry("exile_core:relay_stripper",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-1,-1,-2,0,-1)))),
            Map.entry("exile_core:starfire_temper_works",new Course(Set.of("input", "panel", "relay", "signal"),
                    Set.of(new Face(-4,1,-46,0,-1)))),
            Map.entry("exile_core:storm_ground_works",new Course(Set.of("input", "output", "panel", "relay", "signal"),
                    Set.of(new Face(-10,1,-22,0,-1)))),
            Map.entry("exile_core:windmill",new Course(Set.of("panel", "relay", "signal"),
                    Set.of(new Face(-1,-5,0,-1,0)))),
            Map.entry("exile_frontier:rift_stabilizer",new Course(Set.of("panel", "relay", "signal"),
                    Set.of(new Face(-3,-5,-1,0,-1))))
    );

    static boolean covered(String id,BlockPos offset,int turn,String role,Direction side) {
        var entry=COURSES.get(id);
        if (entry==null || !entry.roles().contains(role) || !side.getAxis().isHorizontal()) return false;
        int x=offset.getX(),z=offset.getZ(),dx=side.getStepX(),dz=side.getStepZ();
        for (int n=turn&3;n>0;--n) {
            int t=x; x=z; z=-t;
            t=dx; dx=dz; dz=-t;
        }
        return entry.faces().contains(new Face(x,offset.getY(),z,dx,dz));
    }

    static boolean inPlace(FormedMasterBlockEntity machine,BlockPos pos,FrameSocket.Role role,Direction side) {
        if (side==null || role==FrameSocket.Role.FRAME || machine.isRemoved()
                || !(machine.level() instanceof ServerLevel level) || !level.hasChunkAt(pos)) return false;
        var root=machine.controllerPos();
        var offset=pos.subtract(root);
        if (!covered(machine.definition().toString(),offset,machine.rotation(),role.getSerializedName(),side)
                || !level.hasChunkAt(root) || level.getBlockEntity(root)!=machine
                || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part) || part.isRemoved()
                || !part.masterPos().equals(root) || !part.nativeDesign().isEmpty()
                || !(part.getBlockState().getBlock() instanceof FrameSocket)) return false;
        BlockState original=machine.originalAt(offset);
        return original.getBlock() instanceof MachineFrame && part.original().equals(original)
                && !part.rack().annex() && part.rack().paidBeforeChange(side,role);
    }
}
