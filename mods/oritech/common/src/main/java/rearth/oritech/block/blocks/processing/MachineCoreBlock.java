package rearth.oritech.block.blocks.processing;

import rearth.oritech.util.Cues;
import net.minecraft.world.level.LevelAccessor;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import rearth.oritech.util.PortRole;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import rearth.oritech.block.base.block.MachineBlock;
import rearth.oritech.block.entity.MachineCoreEntity;
import rearth.oritech.block.entity.interaction.DeepDrillEntity;
import rearth.oritech.util.MultiblockMachineController;
import rearth.oritech.util.TagUtils;
import net.minecraft.tags.TagKey;

import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

public class MachineCoreBlock extends Block implements EntityBlock {
    
    public static final BooleanProperty USED = BooleanProperty.create("core_used");
    /** Pack change (#2971): the core's port role, mirrored from its entity so the model can draw the role's mark. */
    public static final EnumProperty<PortRole> PORT = EnumProperty.create("port", PortRole.class);
    private static final TagKey<Item> WRENCHES = TagUtils.cItemTag("tools/wrench");
    
    private final float coreQuality;
    
    public MachineCoreBlock(Properties settings, float coreQuality) {
        super(settings);
        this.registerDefaultState(defaultBlockState().setValue(USED, false).setValue(PORT, PortRole.NONE));
        this.coreQuality = coreQuality;
    }
    
    public float getCoreQuality() {
        return coreQuality;
    }
    
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(USED, PORT);
    }
    
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag options) {
        tooltip.add(Component.translatable("tooltip.oritech.machine_core_block").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, options);
    }
    
    @Override
    public RenderShape getRenderShape(BlockState state) {
        // A used core is hidden inside its machine, but a port core keeps its mark on the machine's skin (#2971).
        return state.getValue(USED) && state.getValue(PORT) == PortRole.NONE ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }
    
    @Override
    public BlockState playerWillDestroy(Level world, BlockPos pos, BlockState state, Player player) {
        onBlockRemoved(state, world, pos);
        return super.playerWillDestroy(world, pos, state, player);
    }
    
    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, ItemStack tool) {
        onBlockRemoved(state, level, pos);
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
    }
    
    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        onBlockRemoved(state, level, pos);
        super.destroy(level, pos, state);
    }
    
    @Override
    protected void onExplosionHit(BlockState state, Level world, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> stackMerger) {
        
        if (state.getValue(USED)) {
            var controller = getControllerPos(world, pos);
            var controllerState = world.getBlockState(controller);
            onBlockRemoved(state, world, pos);
            
            // forward explosion to refinery
            if (controllerState.getBlock() instanceof RefineryBlock refineryBlock) {
                refineryBlock.onExplosionHit(controllerState, world, controller, explosion, stackMerger);
                return;
            }
        }
        
        super.onExplosionHit(state, world, pos, explosion, stackMerger);
    }
    
    private static void onBlockRemoved(BlockState state, LevelAccessor world, BlockPos pos) {
        if (!world.isClientSide() && state.getValue(USED) && world.getBlockEntity(pos) instanceof MachineCoreEntity coreEntity) {
            var controllerPos = coreEntity.getControllerPos();
            if (controllerPos != null && world.getBlockEntity(controllerPos) instanceof MultiblockMachineController machineEntity) {
                machineEntity.onCoreBroken(pos);
            }
        }
    }
    
    @NotNull
    public static BlockPos getControllerPos(LevelAccessor world, BlockPos pos) {
        var coreEntity = (MachineCoreEntity) world.getBlockEntity(pos);
        return Objects.requireNonNull(coreEntity).getControllerPos();
    }
    
    @Nullable
    public static BlockEntity getControllerEntity(LevelAccessor world, BlockPos pos) {
        return world.getBlockEntity(getControllerPos(world, pos));
    }
    
    @Override
    public InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        
        if (!state.getValue(USED)) return InteractionResult.PASS;
        
        if (!world.isClientSide) {
            var controllerPos = getControllerPos(world, pos);
            var controllerBlock = world.getBlockState(controllerPos);
            var controllerEntity = world.getBlockEntity(controllerPos);
            if (controllerEntity instanceof DeepDrillEntity deepDrill && !deepDrill.init(true)) {
                Cues.no(player, pos);
                return InteractionResult.SUCCESS;
            } else {
                return controllerBlock.useWithoutItem(world, player, new BlockHitResult(hit.getLocation(), hit.getDirection(), controllerPos, hit.isInside()));
            }
        }
        
        return InteractionResult.SUCCESS;
        
    }
    
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        
        // Pack change (#449): a wrench steps the core's port role (plain, item in, item out, fluid in, fluid out, power).
        if (stack.is(WRENCHES) && world.getBlockEntity(pos) instanceof MachineCoreEntity core) {
            if (!world.isClientSide) {
                core.setPortRole(core.getPortRole().next());
                Cues.stepped(player, core.getPortRole().ordinal());
            }
            return ItemInteractionResult.sidedSuccess(world.isClientSide);
        }
        
        if (!state.getValue(USED)) super.useItemOn(stack, state, world, pos, player, hand, hit);
        
        if (!world.isClientSide) {
            var controllerPos = getControllerPos(world, pos);
            var controllerBlock = world.getBlockState(controllerPos);
            if (controllerBlock.getBlock() instanceof MachineBlock machineBlock) {
                return machineBlock.useItemOn(stack, state, world, pos, player, hand, hit);
            } else if (controllerBlock.getBlock() instanceof RefineryModuleBlock machineBlock) {
                return machineBlock.useItemOn(stack, state, world, pos, player, hand, hit);
            }
        }
        
        return super.useItemOn(stack, state, world, pos, player, hand, hit);
    }
    
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MachineCoreEntity(pos, state);
    }
}
