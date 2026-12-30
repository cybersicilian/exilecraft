package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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

/** The existing part BE owns the original paid frame. A detent and face are all that must persist.
 * Reconfiguration leaves the stock, native controller and physical grade untouched. */
public final class FrameSocket extends FormedBlock {
    public enum Role implements StringRepresentable {
        FRAME, INPUT, OUTPUT, FLUID, RECEIVER, GENERATOR, PANEL, METER, RELAY;
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }
    private static final MapCodec<FrameSocket> CODEC=simpleCodec(FrameSocket::new);
    public static final EnumProperty<Role> ROLE=EnumProperty.create("role", Role.class);

    public FrameSocket(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(ROLE,Role.FRAME));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FormedPartBlockEntity(pos,state);
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROLE,BlockStateProperties.HORIZONTAL_FACING);
    }

    public static boolean allows(FormedMasterBlockEntity m, BlockPos pos, Role role, Direction face) {
        var plan=FramePlans.get(m.definition(),m.spec());
        var offset=pos.subtract(m.controllerPos());
        return plan!=null && m.originalAt(offset).getBlock() instanceof MachineFrame
                && plan.allows(FramePlans.offset(offset),m.rotation(),role.getSerializedName(),face.getStepX(),face.getStepZ());
    }

    static boolean fit(FormedMasterBlockEntity m, BlockPos pos, Direction side, Role next) {
        var level=m.level();
        if (level.isClientSide || FormedParts.loadedMaster(level,pos).orElse(null)!=m) return false;
        var state=level.getBlockState(pos);
        if (!(state.getBlock() instanceof FrameSocket) || !side.getAxis().isHorizontal()
                || next!=Role.FRAME && !allows(m,pos,next,side)) return false;
        if (!level.setBlockAndUpdate(pos,state.setValue(ROLE,next)
                .setValue(BlockStateProperties.HORIZONTAL_FACING,side))) return false;
        if (level.getBlockEntity(pos) instanceof FormedPartBlockEntity part) part.refitted();
        if (next==Role.RELAY) level.scheduleTick(pos,state.getBlock(),1);
        level.invalidateCapabilities(pos);
        return true;
    }

    static boolean preview(ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.BlockItem item && item.getBlock() instanceof MachineFrame;
    }

    static ItemInteractionResult showFit(Level level,BlockPos pos,Player player,Direction face) {
        if (!(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        var m=FormedParts.loadedMaster(level,pos).orElse(null);
        if (m==null || !sp.canInteractWithBlock(pos,1) || !level.mayInteract(sp,pos))
            return ItemInteractionResult.FAIL;
        var message=Component.empty();
        boolean found=false;
        if (level.getBlockState(pos).getBlock() instanceof FrameSocket) {
            for (var role:Role.values()) if (allows(m,pos,role,face)) {
                if (found) message.append(" · ");
                message.append(Component.translatable("exile_core.frame."+role.getSerializedName()));
                found=true;
            }
        }
        sp.displayClientMessage(found ? message : Component.translatable("exile_core.frame.fixed"),true);
        return ItemInteractionResult.SUCCESS;
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (preview(stack)) return showFit(level,pos,player,hit.getDirection());
        if (hand!=InteractionHand.MAIN_HAND || !stack.isEmpty() && !FormService.isTool(stack))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        var master=FormedParts.loadedMaster(level,pos).orElse(null);
        if (master==null || sp.isSpectator() || !sp.isAlive() || !sp.canInteractWithBlock(pos,1)
                || !level.mayInteract(sp,pos) || !level.mayInteract(sp,master.controllerPos())) return ItemInteractionResult.FAIL;
        var role=state.getValue(ROLE);
        var side=hit.getDirection();
        if (!stack.isEmpty()) {
            if (sp.isShiftKeyDown()) return showFit(level,pos,player,side);
            if (!sp.mayBuild()) return ItemInteractionResult.FAIL;
            var options=Role.values();
            for (int i=1;i<=options.length;i++) {
                var candidate=options[(role.ordinal()+i)%options.length];
                if (candidate==role && state.getValue(BlockStateProperties.HORIZONTAL_FACING)==side) continue;
                if (candidate==Role.FRAME && role==Role.FRAME) continue;
                if (fit(master,pos,side,candidate)) {
                    describe(sp,master,pos,candidate);
                    level.playSound(null,pos,net.minecraft.sounds.SoundEvents.LEVER_CLICK,
                            net.minecraft.sounds.SoundSource.BLOCKS,.35f,1f);
                    return ItemInteractionResult.SUCCESS;
                }
            }
            sp.displayClientMessage(Component.translatable("exile_core.frame.fixed"),true);
        } else if (role==Role.PANEL && state.getValue(BlockStateProperties.HORIZONTAL_FACING)==side
                && allows(master,pos,role,side)) {
            PanelWall.useExtension(sp,master,hit);
        } else describe(sp,master,pos,role);
        return ItemInteractionResult.SUCCESS;
    }

    @Override protected boolean isSignalSource(BlockState state) {
        return state.getValue(ROLE)==Role.METER || state.getValue(ROLE)==Role.RELAY;
    }
    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return state.getValue(ROLE)==Role.RELAY; }
    @Override protected int getAnalogOutputSignal(BlockState state,Level level,BlockPos pos) {
        return FrameTelemetry.demand(level,pos) ? 15 : 0;
    }

    @Override protected void tick(BlockState state,net.minecraft.server.level.ServerLevel level,
                                  BlockPos pos,net.minecraft.util.RandomSource random) {
        if (state.getValue(ROLE)!=Role.RELAY) return;
        if (level.getBlockEntity(pos) instanceof FormedPartBlockEntity part) {
            var face=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            var master=FormedParts.loadedMaster(level,pos).orElse(null);
            boolean active=master!=null && allows(master,pos,Role.RELAY,face)
                    && com.cybersicilian.exile_core.wiring.ChargeCircuit.read(level,pos,face).demand(part.demand(),20,80);
            part.demand(active);
        }
        level.scheduleTick(pos,this,5);
    }

    private static void describe(ServerPlayer who, FormedMasterBlockEntity master, BlockPos pos, Role role) {
        var label=Component.translatable("exile_core.frame."+role.getSerializedName());
        if (master.originalAt(pos.subtract(master.controllerPos())).getBlock() instanceof MachineFrame frame)
            label.append("  "+"ⅠⅡⅢ".charAt(frame.units-1)+FrameRates.rating(role,frame.units));
        var level=master.level();
        var facing=level.getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (role==Role.METER || role==Role.RELAY) {
            var local=role==Role.METER ? FrameTelemetry.sample(level,pos,facing) : null;
            var signal=role==Role.RELAY ? com.cybersicilian.exile_core.wiring.ChargeCircuit.read(level,pos,facing)
                    : local==null ? com.cybersicilian.exile.rules.wiring.ChargeSignal.NONE : local.charge();
            label.append(signal.sources()==0 ? "  ∅" : "  "+signal.joules()+" / "+signal.capacity()+" J  ×"+signal.sources());
            if (role==Role.RELAY) label.append(FrameTelemetry.demand(level,pos) ? "  ▶" : "  ‖");
        }
        who.displayClientMessage(label,true);
    }
}
