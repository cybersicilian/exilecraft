package com.cybersicilian.exile_core.multiblock.form;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Local coordinates start at the existing machine. Positive Z points toward the
 * service aisle. Nothing in the gap, including the controller, is placed or paid
 * for here. Witnesses establish contact, never a second right to run the host. */
record ServiceSite(String owner, String anchor, List<String> aliases, String integration,
                   String approach, String instrument, String guidance, boolean entity,
                   Map<String,List<String>> states, List<Witness> witnesses, Cell tap) {
    record Cell(int x, int y, int z) {
        Cell {
            if (x < -32 || x > 32 || y < -32 || y > 32 || z < -32 || z > 32)
                throw new IllegalArgumentException("Service witness outside local range");
        }
        BlockPos at(BlockPos root,Direction outward) {
            return root.relative(outward,z).relative(outward.getCounterClockWise(),x).above(y);
        }
    }

    record Witness(String name, List<String> blocks, List<Cell> cells, int count) {
        Witness {
            blocks=List.copyOf(blocks);
            cells=List.copyOf(cells);
            if (name.isBlank() || blocks.isEmpty() || blocks.stream().anyMatch(k->ResourceLocation.tryParse(k)==null)
                    || cells.size()>128 || new HashSet<>(cells).size()!=cells.size() || cells.contains(ZERO)
                    || count<1 || count>cells.size())
                throw new IllegalArgumentException("Invalid service witness "+name);
        }
        boolean present(ServerLevel level,BlockPos root,Direction outward) {
            int hit=0;
            // Optional alternatives in unloaded chunks cannot contribute.
            for (var cell:cells) {
                var at=cell.at(root,outward);
                if (!level.hasChunkAt(at)) continue;
                var key=id(level.getBlockState(at));
                boolean contact=blocks.contains(key);
                if (blocks.contains("exile_core:source_fluid")) {
                    var liquid=level.getFluidState(at);
                    contact |= !liquid.isEmpty() && liquid.isSource();
                }
                if (contact && ++hit>=count) return true;
            }
            return false;
        }
    }

    private static final Cell ZERO=new Cell(0,0,0);
    private static final Set<String> VIEWS=Set.of("any","front","back","side","off_front","cross");
    ServiceSite {
        var name=ResourceLocation.parse(owner);
        ResourceLocation.parse(anchor);
        aliases=List.copyOf(aliases);
        states=states.entrySet().stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                Map.Entry::getKey,e->List.copyOf(e.getValue())));
        witnesses=List.copyOf(witnesses);
        if (aliases.size()>2 || aliases.stream().anyMatch(s->!ResourceLocation.parse(s).getNamespace().equals(name.getNamespace()))
                || !Set.of("External","Installation").contains(integration) || !VIEWS.contains(approach)
                || instrument.isBlank() || guidance.isBlank() || tap==null || witnesses.size()>8
                || witnesses.stream().mapToInt(w->w.cells.size()).sum()>192
                || !tap.equals(ZERO) && witnesses.stream().noneMatch(w->w.cells.equals(List.of(tap))))
            throw new IllegalArgumentException("Unsafe service site "+owner);
    }

    static String id(BlockState state) { return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(); }

    private static <T extends Comparable<T>> String value(BlockState state,Property<T> property) {
        return property.getName(state.getValue(property));
    }

    static String property(BlockState state,String key) {
        var property=state.getBlock().getStateDefinition().getProperty(key);
        return property==null ? "" : value(state,property);
    }

    private boolean approaches(BlockState state,Direction out) {
        if ("any".equals(approach)) return true;
        if ("cross".equals(approach)) {
            var axis=property(state,"axis");
            return !axis.isEmpty() && !out.getAxis().getName().equals(axis);
        }
        var facing=Direction.byName(property(state,"facing"));
        if (facing==null) return false;
        return switch (approach) {
            case "front" -> facing==out;
            case "back" -> facing==out.getOpposite();
            case "side" -> facing.getAxis()!=out.getAxis();
            case "off_front" -> facing!=out;
            default -> false;
        };
    }

    boolean matches(String key) { return anchor.equals(key) || aliases.contains(key); }

    String fault(ServerLevel level,BlockPos root,Direction out) {
        if (!level.hasChunkAt(root)) return "Machine chunk unloaded";
        var state=level.getBlockState(root);
        if (!matches(id(state))) return "Restore "+anchor;
        if (entity) {
            var be=level.getBlockEntity(root);
            if (be==null || be.isRemoved() || be.getLevel()!=level || !root.equals(be.getBlockPos()))
                return "Waiting for the machine";
        }
        if (!approaches(state,out)) return "Move to the "+approach.replace('_',' ')+" approach";
        for (var field:states.entrySet())
            if (!field.getValue().contains(property(state,field.getKey())))
                return "Check "+field.getKey().replace('_',' ')+" at the machine";
        for (var step:witnesses)
            if (!step.present(level,root,out)) return "Check "+step.name();
        return null;
    }

    BlockPos port(BlockPos root,Direction outward) { return tap.at(root,outward); }
}
