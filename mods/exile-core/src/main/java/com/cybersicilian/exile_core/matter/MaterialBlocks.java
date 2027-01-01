package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.Material;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import java.util.*;
import java.util.function.ToDoubleBiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Nightly .11 opt-in. Native harvest, shape and protection checks keep their existing owners. */
public final class MaterialBlocks {
    public static final boolean ENABLED=Boolean.getBoolean("exile.materials11");
    private static ToDoubleBiFunction<ItemStack,Material> cutting=(s,m)->1;
    private MaterialBlocks() {}

    public static void init() {
        if (!ENABLED) return;
        NeoForge.EVENT_BUS.addListener(MaterialBlocks::work);
        Experiments.init();
    }
    public static void cutting(ToDoubleBiFunction<ItemStack,Material> reader) { cutting=reader; }

    public static Optional<Material> of(BlockState state) {
        if (!ENABLED || state.isAir()) return Optional.empty();
        if (state.getBlock() instanceof SpecimenBlock) return SpecimenBlock.bulk(state);
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return MakeupData.material(id);
    }

    /** Operator diagnostic, deliberately on demand. Does not load chunks or expose private evidence. */
    static String inventory(String selector) {
        net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> tag=null;
        if (selector.startsWith("#")) {
            var name=net.minecraft.resources.ResourceLocation.tryParse(selector.substring(1));
            if (name==null) return "Invalid block tag.";
            tag=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,name);
            if (BuiltInRegistries.BLOCK.getTag(tag).isEmpty()) return "Unregistered block tag.";
        }
        int registered=0,solids=0,full=0,partial=0;
        var gaps=new ArrayList<String>();
        for (var block:BuiltInRegistries.BLOCK) {
            var id=BuiltInRegistries.BLOCK.getKey(block);
            if (block.defaultBlockState().isAir()) continue;
            if (tag!=null ? !block.defaultBlockState().is(tag)
                    : !selector.isEmpty() && !selector.equals(id.getNamespace())) continue;
            registered++;
            if (MakeupData.material(id).isPresent()) solids++;
            else {
                double coverage=MakeupData.assembly(id).coverage();
                if (coverage>=1-1e-9) full++;
                else if (coverage>0) partial++;
                else if (!selector.isEmpty() && gaps.size()<6) gaps.add(id.toString());
            }
        }
        return registered+" non-air block types · "+solids+" bulk profiles · "+full+" complete assemblies · "
                +partial+" partial assemblies · "+(registered-solids-full-partial)+" unresolved"+(gaps.isEmpty()?"":" · "+String.join(", ",gaps));
    }

    /** Surface queries never reveal the hidden wire or grant a facade the machine's capabilities. */
    public static BlockState exposed(Level level,BlockPos pos,BlockState state) {
        if (!ENABLED || !state.hasBlockEntity() || !level.isLoaded(pos)) return state;
        return FormedParts.isFormed(state)?FormedParts.originalState(level,pos):state;
    }

    /** Paint is a returned pattern. Sample the paid outer layer, never its appearance or the conductor.
     * The binder is fired clay with variable aggregate. Only the fixed clay contributes symbols.
     * A hardened jacket exposes obsidian. Neither reading grants the wire a new network role. */
    public static Optional<Material> surface(Level level,BlockPos pos,BlockState exposed) {
        if (ENABLED && exposed.getBlock() instanceof SpecimenBlock && level.isLoaded(pos)
                && level instanceof net.minecraft.server.level.ServerLevel server)
            return SpecimenBlock.surface(server,pos);
        if (ENABLED && exposed.hasBlockEntity() && level.isLoaded(pos)
                && level.getBlockEntity(pos) instanceof com.cybersicilian.exile_core.wiring.WireBundleBlockEntity wire) {
            var look=wire.look();
            if (look.hasFacade()) {
                var kind=look.kind();
                var id=BuiltInRegistries.ITEM.getKey(com.cybersicilian.exile_core.wiring.Wiring.facade(kind));
                var sample=kind.hardened?net.minecraft.world.item.Items.OBSIDIAN:
                        kind.hidesWires?net.minecraft.world.item.Items.GLASS:net.minecraft.world.item.Items.CLAY_BALL;
                var form=kind.hardened?Material.Form.ROCK:kind.hidesWires?Material.Form.GLASS:Material.Form.FIRED;
                return Material.resolve(id.toString(),MakeupData.of(sample),form);
            }
        }
        return of(exposed);
    }

    public static Material.Shell shell(BlockState state,Material wall) {
        double occupied=1;
        var block=state.getBlock();
        if (block instanceof net.minecraft.world.level.block.SlabBlock
                && state.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
                   !=net.minecraft.world.level.block.state.properties.SlabType.DOUBLE) occupied=.5;
        else if (block instanceof net.minecraft.world.level.block.StairBlock) occupied=.75;
        else if (block instanceof net.minecraft.world.level.block.DoorBlock
                || block instanceof net.minecraft.world.level.block.TrapDoorBlock) occupied=3.0/16;
        else if (state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES)) occupied=.125;
        return wall.shell(occupied,state.getFluidState().is(FluidTags.WATER));
    }

    /** One reading for player progress, machine work and projectiles, leaving native permissions intact. */
    public static float workHardness(Level level,BlockPos pos,BlockState state,float nativeHardness) {
        if (!ENABLED || !(nativeHardness>0) || !level.isLoaded(pos)) return nativeHardness;
        var material=of(state);
        if (material.isEmpty()) return nativeHardness;
        var fluid=state.getFluidState();
        boolean water=fluid.is(FluidTags.WATER);
        boolean wet=water || level.isRainingAt(pos.above());
        var m=material.get();
        if (m.sorption()==0) return (float)(nativeHardness*m.work(wet));
        boolean saturated=water && fluid.isSource();
        if (!saturated && level.isLoaded(pos.above())) {
            var above=level.getFluidState(pos.above());
            saturated=above.is(FluidTags.WATER) && above.isSource();
        }
        boolean freezing=saturated && com.cybersicilian.exile_core.world.RoomClimates.outdoor(level,pos).tempC()<0;
        boolean restrained=freezing && (braced(level,pos,net.minecraft.core.Direction.UP)
                || braced(level,pos,net.minecraft.core.Direction.EAST)
                || braced(level,pos,net.minecraft.core.Direction.SOUTH));
        return (float)(nativeHardness*m.fractureWork(wet,saturated,freezing,restrained));
    }

    private static boolean braced(Level level,BlockPos pos,net.minecraft.core.Direction axis) {
        var a=pos.relative(axis);
        var b=pos.relative(axis.getOpposite());
        return level.isLoaded(a) && level.isLoaded(b)
                && level.getBlockState(a).isFaceSturdy(level,a,axis.getOpposite())
                && level.getBlockState(b).isFaceSturdy(level,b,axis);
    }

    private static void work(PlayerEvent.BreakSpeed e) {
        if (e.getNewSpeed()<=0 || e.getPosition().isEmpty()) return;
        var state=e.getState();
        var level=e.getEntity().level();
        var pos=e.getPosition().get();
        if (!level.isLoaded(pos)) return;
        float base=state.getDestroySpeed(level,pos);
        if (!(base>0)) return;
        of(state).ifPresent(m->{
            float work=workHardness(level,pos,state,base);
            double edge=cutting.applyAsDouble(e.getEntity().getMainHandItem(),m);
            if (work>0) e.setNewSpeed((float)(e.getNewSpeed()*edge*base/work));
        });
    }

    /** Do not reduce a fluid floor, a protection or another mod's resistance override. */
    public static float blast(BlockState state,float original) {
        if (!ENABLED || original<=0 || original>=1200 || original!=state.getBlock().getExplosionResistance()
                || !state.getFluidState().isEmpty()) return original;
        return of(state).map(m->(float)(original*m.blast(false))).orElse(original);
    }

    /** Survey only an already validated shaft. Read paid originals behind formed proxies. */
    public static double furnace(Level level,Collection<BlockPos> shell) {
        if (!ENABLED || shell.isEmpty()) return 1;
        double retained=0;
        int walls=0;
        for (BlockPos pos:shell) {
            if (!level.isLoaded(pos)) return 1;
            var state=FormedParts.originalState(level,pos);
            if (!state.is(com.cybersicilian.exile_core.smelting.SmeltingRegistry.BLAST_WALLS)) continue;
            walls++;
            var material=of(state);
            if (material.isPresent() && material.get().canLine(.5,.5))
                retained+=material.get().insulation()*(1-material.get().sorption());
        }
        return walls==0?1:1-.1*retained/walls;
    }
}
