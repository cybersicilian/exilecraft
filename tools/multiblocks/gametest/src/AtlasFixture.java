package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Private empty-world construction fixture. Uses the runtime definitions, materials,
 * formation service and real mounting service. Never fabricates a formed entity. */
public final class AtlasFixture {
    private final ServerLevel level;
    private final Map<BlockPos,BlockState> placed=new LinkedHashMap<>();
    private final List<Fitting> fittings=new ArrayList<>();
    private BlockPos controller;
    private InterfacePlan plan;
    private FormedMasterBlockEntity machine;
    private ResourceLocation identity;
    private int variant;

    public AtlasFixture(ServerLevel level) { this.level=level; }

    public FormedMasterBlockEntity machine() { return machine; }
    public int fittings() { return fittings.size(); }
    public static List<ResourceLocation> designs() {
        return FormTable.INSTANCE.all().keySet().stream().sorted(java.util.Comparator.comparing(ResourceLocation::toString)).toList();
    }

    static Block pick(List<BlockMatcher> options, int choice) {
        for (int i=0; i<options.size(); i++) {
            var m=options.get((i+Math.min(choice,options.size()-1))%options.size());
            if (m.kind()==BlockMatcher.Kind.AIR || m.kind()==BlockMatcher.Kind.ANY) return Blocks.AIR;
            var id=ResourceLocation.parse(m.value());
            if (m.kind()==BlockMatcher.Kind.EXACT) {
                var block=BuiltInRegistries.BLOCK.getOptional(id);
                if (block.isPresent()) return block.get();
            } else {
                var key=TagKey.create(Registries.BLOCK,id);
                var tag=BuiltInRegistries.BLOCK.getTag(key);
                if (tag.isEmpty()) continue;
                var blocks=tag.get().stream().map(h->h.value()).filter(b->b!=Blocks.AIR)
                        .sorted(java.util.Comparator.comparing(b->BuiltInRegistries.BLOCK.getKey(b).toString())).toList();
                if (!blocks.isEmpty()) return blocks.get(Math.min(choice,blocks.size()-1));
            }
        }
        throw new IllegalStateException("No registered option for "+options);
    }

    private static Block palette(ServerLevel level, List<BlockMatcher> options,Block initial) {
        var state=initial.defaultBlockState();
        if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                || initial instanceof net.minecraft.world.level.block.FallingBlock
                || !state.isCollisionShapeFullBlock(level,BlockPos.ZERO)) return initial;
        var names = java.util.List.of("birch_planks","stripped_birch_log","birch_log","dark_oak_log","red_nether_bricks",
                "polished_andesite","polished_deepslate","mud_bricks","stone_bricks","copper_block","iron_block","blue_stained_glass","tinted_glass");
        for (var name:names) {
            var id=ResourceLocation.withDefaultNamespace(name);
            var block=BuiltInRegistries.BLOCK.get(id);
            if (block==initial || block==Blocks.AIR) continue;
            for (var m:options) {
                if (m.kind()==BlockMatcher.Kind.EXACT && id.toString().equals(m.value())) return block;
                if (m.kind()==BlockMatcher.Kind.TAG && block.builtInRegistryHolder().is(
                        TagKey.create(Registries.BLOCK,ResourceLocation.parse(m.value())))) return block;
            }
        }
        return initial;
    }

    public void prepare(ResourceLocation id, int mode, BlockPos base) {
        if (!placed.isEmpty()) throw new IllegalStateException("Uncleared fixture");
        identity=id;
        variant=mode;
        var def=MultiblockTable.INSTANCE.get(id).orElseThrow();
        var spec=FormTable.INSTANCE.get(id).orElseThrow();
        plan=mode==0?null:FramePlans.get(id,spec);
        if (mode!=0 && plan==null) throw new IllegalStateException("No registered modular pattern");
        MultiblockPattern p=mode==0?def.pattern():FramePlans.alternative(def,spec).pattern();
        var bounds=p.bounds(0);
        controller=base.offset(-bounds.minX(),-bounds.minY(),-bounds.minZ());
        var materials=new java.util.HashMap<Character,BlockState>();
        var slots=new LinkedHashMap<BlockPos,BlockState>();
        slots.put(controller,pick(p.keys().get(p.controller()),0).defaultBlockState());
        for (var cell:p.cells(0)) {
            var offset=controller.offset(cell.dx(),cell.dy(),cell.dz());
            var material=materials.computeIfAbsent(cell.key(),k->{
                var options=p.keys().get(k);
                if (options==null || options.isEmpty()) throw new IllegalStateException("No matcher for "+k);
                int ordinal=0;
                if (mode>1 && k==plan.frame().charAt(0)) ordinal=Math.min(options.size()-1,2);
                var stock=pick(options,ordinal);
                if (mode==2 && k!=plan.frame().charAt(0)) {
                    var alternative=palette(level,options,stock);
                    if (alternative!=stock) System.out.println("M3845-PALETTE "+id+" "+k+" "+
                        BuiltInRegistries.BLOCK.getKey(stock)+" "+BuiltInRegistries.BLOCK.getKey(alternative));
                    stock=alternative;
                }
                var state=stock.defaultBlockState();
                if (state.getBlock() instanceof com.cybersicilian.exile_core.pottery.KilnHatchBlock)
                    return state.setValue(com.cybersicilian.exile_core.pottery.KilnHatchBlock.FACING,Direction.SOUTH);
                return state;
            });
            if (!material.isAir()) slots.put(offset,material);
        }
        for (var at:slots.keySet())
            if (!level.hasChunkAt(at) || !level.getBlockState(at).isAir())
                throw new IllegalStateException("Unavailable test cell "+at+" "+level.getBlockState(at));
        for (var entry:slots.entrySet()) {
            var pos=entry.getKey();
            placed.put(pos,entry.getValue());
            level.setBlock(pos,entry.getValue(),FormService.QUIET);
        }
    }

    /** Physical position before the first hammer strike. */
    public BlockPos preparedPart(String name) {
        var def=MultiblockTable.INSTANCE.get(identity).orElseThrow();
        var spec=FormTable.INSTANCE.get(identity).orElseThrow();
        var drawn=variant==0?def:FramePlans.alternative(def,spec);
        var layout=new com.cybersicilian.exile.rules.multiblock.form.FormLayout(drawn.pattern(),0,spec);
        var cells=layout.cellsOf(name);
        if (cells.size()!=1) throw new IllegalStateException("Ambiguous part "+name);
        var part=cells.getFirst();
        return controller.offset(part.dx(),part.dy(),part.dz());
    }

    public BlockPos storedCell(Class<?> type) {
        return placed.keySet().stream().filter(p->type.isInstance(level.getBlockEntity(p))).findFirst().orElseThrow();
    }

    public void disassemble() {
        if (level.getBlockEntity(controller) instanceof FormedMasterBlockEntity)
            level.setBlock(controller,Blocks.AIR.defaultBlockState(),FormService.QUIET);
    }

    public void form(Player player) {
        var tool=FormGameTest.hammer();
        if (tool.isEmpty()) throw new IllegalStateException("Missing actual forming hammer");
        var outcome=FormService.strike(level,controller,player,tool);
        if (outcome!=FormService.Outcome.FORMED ||
                !(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
            throw new IllegalStateException("Strike returned "+outcome+" at "+controller);
        machine=master;
        if (!identity.equals(machine.definition())) throw new IllegalStateException("Wrong identity "+machine.definition());
        long expected=placed.values().stream().filter(s->s.getBlock() instanceof MachineFrame).count();
        if (machine.frameOffsets().size()!=expected || (variant!=0)!=(expected!=0))
            throw new IllegalStateException("Frame inventory "+expected+" vs "+machine.frameOffsets().size());
        for (var offset:machine.frameOffsets()) checkFrame(offset);
        if (variant!=0) mount(variant-1);
    }

    private void checkFrame(BlockPos offset) {
        var at=controller.offset(offset);
        var state=level.getBlockState(at);
        if (!(state.getBlock() instanceof MachineFrame) || !state.getValue(MachineFrame.BOUND)
                || !state.is(placed.get(at).getBlock()) || !machine.originalAt(offset).is(state.getBlock()))
            throw new IllegalStateException("Frame changed at "+at);
    }

    private record Fitting(BlockPos at,Direction side,Role role) {}

    public void mount(int layout) {
        if (!fittings.isEmpty()) throw new IllegalStateException("Fittings still installed");
        for (var entry:plan.arrangements().get(layout)) {
            var coord=entry.at(machine.rotation());
            var normal=entry.normal(machine.rotation());
            var face=Direction.fromDelta(normal.x(),0,normal.z());
            var at=controller.offset(coord.x(),coord.y(),coord.z());
            var role=Role.valueOf(entry.role().toUpperCase(Locale.ROOT));
            if (!FrameSocket.mount(machine,at,face,FacadeItem.stack(role,role.rated() && layout==1?PanelGrade.BRONZE:PanelGrade.BRASS)))
                throw new IllegalStateException("Mount refused "+role+" "+at+" "+face);
            fittings.add(new Fitting(at,face,role));
        }
        verify();
    }

    public void verify() {
        if (machine==null || machine.isRemoved() || level.getBlockEntity(controller)!=machine)
            throw new IllegalStateException("Assembly disappeared");
        for (var f:fittings) {
            checkFrame(f.at.subtract(controller));
            if (!(level.getBlockEntity(f.at) instanceof FormedPartBlockEntity part)
                    || !part.fitted() || part.rack().role(f.side)!=f.role || !part.masterPos().equals(controller))
                throw new IllegalStateException("Lost fitting "+f);
        }
    }

    public void remove() {
        for (var f:fittings) {
            if (!FrameSocket.mount(machine,f.at,f.side,ItemStack.EMPTY))
                throw new IllegalStateException("Removal refused "+f);
            checkFrame(f.at.subtract(controller));
        }
        fittings.clear();
    }

    public void clear(boolean check) {
        String failed=null;
        if (!placed.isEmpty()) {
            disassemble();
            for (var e:placed.entrySet()) {
                var pos=e.getKey();
                if (check && !pos.equals(controller) && e.getValue().getBlock() instanceof MachineFrame
                        && (!level.getBlockState(pos).is(e.getValue().getBlock()) || FormedParts.isFormed(level.getBlockState(pos))))
                    failed="Frame not restored at "+pos;
                level.setBlock(pos,Blocks.AIR.defaultBlockState(),FormService.QUIET);
            }
        }
        placed.clear();
        fittings.clear();
        machine=null;
        if (failed!=null) throw new IllegalStateException(failed);
    }
}
