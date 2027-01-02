package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.wiring.ChargeCircuit;
import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** A face is an attachment point, never the structure itself. The old fitted block and properties
 * stay registered so their single existing fitting can be read into a rack on first load. */
public class FrameSocket extends FormedBlock {
    public enum Role implements StringRepresentable {
        FRAME(""), INPUT("input_hatch"), OUTPUT("output_hatch"), FLUID("fluid_hatch"), DRAIN("drain_hatch"),
        RECEIVER("power_receiver"), GENERATOR("generator_module"), PANEL("operator_panel"),
        METER("charge_meter"), RELAY("charge_relay"), SIGNAL("signal_interface"), CRANK("hand_crank"),
        SHAFT("mechanical_power_receiver"), DYNAMO("alternator_module"), UPGRADE("mounted_upgrade"), OPTICAL("optical_power_receiver");
        final String id;
        Role(String id) { this.id=id; }
        public boolean legacy() { return this==METER || this==RELAY; }
        boolean rotary() { return this==SHAFT || this==DYNAMO; }
        public boolean rated() { return this==INPUT || this==OUTPUT || this==FLUID || this==DRAIN || this==RECEIVER || this==GENERATOR || this==OPTICAL; }
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    private static final MapCodec<FrameSocket> CODEC=simpleCodec(FrameSocket::new);
    public static final EnumProperty<Role> ROLE=EnumProperty.create("role",Role.class,r->r!=Role.UPGRADE && r!=Role.OPTICAL);

    public FrameSocket(Properties props) {
        super(props);
        if (defaultBlockState().hasProperty(ROLE)) registerDefaultState(defaultBlockState().setValue(ROLE,Role.FRAME));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new FormedPartBlockEntity(pos,state); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROLE,BlockStateProperties.HORIZONTAL_FACING);
    }

    /** Operation accepts an unbroken paid receipt. Placement and previews always
     * use current geometry. All owner, clearance and capability checks remain in force. */
    public static boolean allows(FormedMasterBlockEntity m,BlockPos pos,Role role,Direction face) {
        return mayFit(m,pos,role,face) || role!=Role.OPTICAL && FramePlans.fitted(m)!=null
                && PaidSocketHistory.inPlace(m,pos,role,face);
    }

    private static boolean mayFit(FormedMasterBlockEntity m,BlockPos pos,Role role,Direction face) {
        if (role==Role.OPTICAL && !com.cybersicilian.exile_core.compat.laser.DirectBeams.lensesAvailable()) return false;
        var plan=FramePlans.fitted(m);
        var offset=pos.subtract(m.controllerPos());
        return plan!=null && face!=null && m.originalAt(offset).getBlock() instanceof MachineFrame
                && plan.allows(FramePlans.offset(offset),m.rotation(),role.getSerializedName(),face.getStepX(),face.getStepZ());
    }

    /** Validate synchronously before charging the player. Existing cables may remain after installation. */
    static boolean clear(Level level,BlockPos pos,Direction face) {
        var near=pos.relative(face);
        return level.isLoaded(near) && level.getBlockState(near).getCollisionShape(level,near).isEmpty();
    }

    static boolean mount(FormedMasterBlockEntity m,BlockPos pos,Direction side,ItemStack next) {
        var level=m.level();
        if (level.isClientSide || side==null || FormedParts.loadedMaster(level,pos).orElse(null)!=m
                || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part)
                || !(part.getBlockState().getBlock() instanceof FrameSocket)) return false;
        var rack=part.rack();
        if (next.isEmpty()) {
            if (rack.role(side)==Role.FRAME) return false;
        } else if (!(next.getItem() instanceof FacadeItem item) || !mayFit(m,pos,item.role(),side)
                || item instanceof FrameTool tool && !RackFit.accepts(m,tool)
                || !clear(level,pos,side) || ItemStack.isSameItemSameComponents(next,rack.item(side))) return false;
        rack.replace(side,next);
        return true;
    }

    static boolean preview(ItemStack stack) {
        return stack.getItem() instanceof FacadeItem ||
                stack.getItem() instanceof net.minecraft.world.item.BlockItem item && item.getBlock() instanceof MachineFrame;
    }

    static ItemInteractionResult showFit(Level level,BlockPos pos,Player player,Direction face) {
        if (!(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        var m=FormedParts.loadedMaster(level,pos).orElse(null);
        if (m==null || !sp.canInteractWithBlock(pos,1) || !level.mayInteract(sp,pos)) return ItemInteractionResult.FAIL;
        var message=Component.empty();
        boolean found=false;
        if (level.getBlockState(pos).getBlock() instanceof FrameSocket) {
            for (var role:Role.values()) if (!role.legacy() && mayFit(m,pos,role,face)) {
                if (found) message.append(" · ");
                message.append(Component.translatable("exile_core.frame."+role.getSerializedName()));
                found=true;
            }
        }
        sp.displayClientMessage(!found ? Component.translatable("exile_core.frame.fixed")
                : !clear(level,pos,face) ? Component.translatable("exile_core.frame.clearance") : message,true);
        return ItemInteractionResult.SUCCESS;
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
            Player player,InteractionHand hand,BlockHitResult hit) {
        if (!FormedParts.isFormed(state))
            return FrameAssembly.use(stack,state,level,pos,player,hand,hit.getDirection());
        boolean install=stack.getItem() instanceof FacadeItem;
        var side=hit.getDirection();
        if (!install && preview(stack)) return showFit(level,pos,player,side);
        boolean sample=!install && !stack.isEmpty() && !FormService.isTool(stack)
                && com.cybersicilian.exile_core.api.ExileServices.itemSelectors().compile(level,stack).isPresent();
        if (hand!=InteractionHand.MAIN_HAND || !install && !sample && !stack.isEmpty() && !FormService.isTool(stack))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        var master=FormedParts.loadedMaster(level,pos).orElse(null);
        if (master==null || sp.isSpectator() || !sp.isAlive() || !sp.canInteractWithBlock(pos,1)
                || !level.mayInteract(sp,pos) || !level.mayInteract(sp,master.controllerPos())
                || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part)) return ItemInteractionResult.FAIL;
        var rack=part.rack();
        var role=rack.role(side);
        if (sample) {
            if (role!=Role.INPUT && role!=Role.OUTPUT) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!sp.mayBuild() || sp.getItemInHand(hand)!=stack || !allows(master,pos,role,side)
                    || !rack.teach(side,stack,sp.isShiftKeyDown())) return ItemInteractionResult.FAIL;
            sp.displayClientMessage(Component.translatable(sp.isShiftKeyDown()?"exile_core.face.denied":"exile_core.face.allowed",
                    stack.getHoverName()),true);
        } else if (!stack.isEmpty()) {
            if (sp.isShiftKeyDown() || !install && role==Role.FRAME) return showFit(level,pos,player,side);
            if (!sp.mayBuild() || sp.getItemInHand(hand)!=stack) return ItemInteractionResult.FAIL;
            var previous=rack.item(side);
            if (!mount(master,pos,side,install?FacadeItem.recovered(stack):ItemStack.EMPTY)) return showFit(level,pos,player,side);
            FrameAssembly.pay(sp,pos,stack,previous,install);
            describe(sp,master,pos,side,rack);
        } else if (role==Role.CRANK && !sp.isShiftKeyDown()) {
            if (!clear(level,pos,side)) {
                sp.displayClientMessage(Component.translatable("exile_core.frame.clearance"),true);
                return ItemInteractionResult.FAIL;
            }
            if (!sp.mayBuild() || !allows(master,pos,role,side)
                    || !(FormBehaviours.of(master.definition()).orElse(null) instanceof HandProcess job))
                return ItemInteractionResult.FAIL;
            if (job.turn(master,sp)) level.blockEvent(pos,state.getBlock(),FaceRack.MOVE,side.get3DDataValue());
        } else if (role==Role.PANEL && allows(master,pos,role,side)) {
            PanelWall.useExtension(sp,master,hit);
        } else if ((role.rated() || role==Role.SIGNAL) && !sp.isShiftKeyDown() && sp.mayBuild() && allows(master,pos,role,side)) {
            FaceConsole.open(sp,master,part,side);
        } else describe(sp,master,pos,side,rack);
        return ItemInteractionResult.SUCCESS;
    }

    @Override protected void neighborChanged(BlockState state,Level level,BlockPos pos,Block from,BlockPos fromPos,boolean moving) {
        super.neighborChanged(state,level,pos,from,fromPos,moving);
        if (level instanceof ServerLevel server && server.getBlockEntity(pos) instanceof FormedPartBlockEntity part
                && part.fitted()) RackGrid.changed(part);
    }

    @Override protected boolean isSignalSource(BlockState state) { return FormedParts.isFormed(state); }
    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return FormedParts.isFormed(state); }
    @Override protected int getAnalogOutputSignal(BlockState state,Level level,BlockPos pos) {
        return FrameTelemetry.demand(level,pos,true) ? 15 : 0;
    }

    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,net.minecraft.util.RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part) || !part.fitted()) return;
        var rack=part.rack();
        boolean listen=false;
        for (var face:rack.faces()) if (rack.role(face)==Role.RELAY) {
            var master=FormedParts.loadedMaster(level,pos).orElse(null);
            var supply=master!=null && allows(master,pos,Role.RELAY,face)
                    ? ChargeCircuit.read(level,pos,face) : com.cybersicilian.exile.rules.wiring.ChargeSignal.NONE;
            boolean active=supply.demand(rack.demand(face),20,80);
            rack.dial(face,supply.sources()==0?-1:active?15:0);
            rack.demand(face,active);
            listen=true;
        }
        if (listen) level.scheduleTick(pos,this,5);
    }

    private static void describe(ServerPlayer who,FormedMasterBlockEntity master,BlockPos pos,Direction face,FaceRack rack) {
        var role=rack.role(face);
        var module=rack.module(face);
        var label=module==null ? Component.translatable("exile_core.frame.frame")
                : module.getDescription().copy().append(FrameRates.rating(module));
        var level=master.level();
        if (role.rotary()) label.append(FrameDrives.describe(master,pos,face));
        if (role==Role.METER || role==Role.RELAY) {
            var local=role==Role.METER ? FrameTelemetry.sample(level,pos,face) : null;
            var signal=role==Role.RELAY ? ChargeCircuit.read(level,pos,face)
                    : local==null ? com.cybersicilian.exile.rules.wiring.ChargeSignal.NONE : local.charge();
            label.append(signal.sources()==0 ? "  ∅" : "  "+signal.joules()+" / "+signal.capacity()+" J  ×"+signal.sources());
            if (role==Role.RELAY) label.append(rack.demand(face) ? "  ▶" : "  ‖");
        }
        who.displayClientMessage(label,true);
    }
}
