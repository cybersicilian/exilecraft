package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** A load-bearing member. Formation binds it to a controller without replacing the block.
 * Its grade constrains construction only. Each mounted interface carries its own rating. */
public final class MachineFrame extends FrameSocket {
    static final String[] GRADES = java.util.Arrays.stream(PanelGrade.values())
            .map(PanelGrade::id).toArray(String[]::new);
    // Only a frame that occupies a member in the authored body takes its geometry.
    // A foundation added below that body keeps the full joined block mesh.
    static final BooleanProperty CLAD = BooleanProperty.create("clad");
    static final BooleanProperty BOUND = BooleanProperty.create("bound");
    private static final List<Supplier<? extends Block>> FRAMES = new ArrayList<>();
    static final BooleanProperty STAGED = BooleanProperty.create("staged");
    final int grade;

    /** Loose members and fittings can be joined during construction. An unrelated loose block
     * against a completed wall never grows the machine. Preserve the seam between materials. */
    public static boolean joins(BlockState first,BlockState second) {
        return first.getBlock() instanceof MachineFrame && second.is(first.getBlock())
                && first.getValue(BOUND).equals(second.getValue(BOUND)) && !clad(first) && !clad(second);
    }

    public static boolean staged(BlockState state) {
        return state.getBlock() instanceof MachineFrame && state.getValue(STAGED) && !state.getValue(BOUND);
    }

    public static boolean clad(BlockState state) {
        return state.getBlock() instanceof MachineFrame && state.getValue(BOUND) && state.getValue(CLAD);
    }

    @Override protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return clad(state) ? net.minecraft.world.level.block.RenderShape.INVISIBLE : super.getRenderShape(state);
    }

    static boolean integrated(com.cybersicilian.exile.rules.multiblock.form.InterfacePlan plan,String model,
                              BlockPos offset,int rotation) {
        return plan!=null && !model.isEmpty() && !plan.frame().equals("@")
                && !plan.post(FramePlans.offset(offset),rotation);
    }

    static BlockState loose(BlockState state) {
        return state.setValue(STAGED,false).setValue(BOUND,false).setValue(CLAD,false);
    }

    private MachineFrame(int grade) {
        super(Properties.of().mapColor(MapColor.METAL).strength(3,6).sound(SoundType.METAL)
                .pushReaction(PushReaction.BLOCK).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(BOUND,false).setValue(STAGED,false).setValue(CLAD,false));
        this.grade = grade;
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(CLEAR,WATERLOGGED,BOUND,STAGED,CLAD);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) {
        return state.getValue(BOUND) || state.getValue(STAGED) ? super.newBlockEntity(pos,state) : null;
    }

    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moved) {
        if (!next.is(this) && level instanceof net.minecraft.server.level.ServerLevel world)
            SiteWatch.changed(world,pos,next.getBlock());
        if (staged(state) && !next.is(this) && level instanceof net.minecraft.server.level.ServerLevel server
                && level.getBlockEntity(pos) instanceof FormedPartBlockEntity part && part.fitted()) {
            part.rack().drop(server);
        }
        if (next.is(this) && (state.getValue(BOUND) || staged(state)) && !next.getValue(BOUND) && !staged(next)) {
            level.removeBlockEntity(pos);
            level.invalidateCapabilities(pos);
        }
        super.onRemove(state,level,pos,next,moved);
    }

    static Block[] hosts() {
        var hosts = new ArrayList<Block>();
        hosts.add(FormRegistry.PART.get());
        hosts.add(FormRegistry.SOCKET.get()); // saved fitted_machine_frame blocks
        FRAMES.forEach(s -> hosts.add(s.get()));
        return hosts.toArray(Block[]::new);
    }

    static void init(IEventBus bus) {
        var items = DeferredRegister.createItems(ExileCore.MODID);
        for (int i=0; i<GRADES.length; i++) {
            int tier = i;
            String name = GRADES[i]+"_machine_frame";
            var block = FormRegistry.BLOCKS.register(name, () -> new MachineFrame(tier));
            FRAMES.add(block);
            var item = items.registerSimpleBlockItem(block);
            bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
                if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(item.get());
            });
        }
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FrameSignals::sample);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FrameDrives::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(NativeWork::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(RackGrid::tick);
        FaceConsole.init(bus);
        FacadeItem.register(items,bus);
        ServiceReserve.register(items);
        com.cybersicilian.exile_core.soil.reclaimer.ReclaimerReserve.register(items);
        items.register(bus);
    }
}
