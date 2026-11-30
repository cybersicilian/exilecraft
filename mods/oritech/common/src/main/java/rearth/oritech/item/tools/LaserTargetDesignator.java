package rearth.oritech.item.tools;

import rearth.oritech.util.Cues;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import rearth.oritech.Oritech;
import rearth.oritech.block.blocks.processing.MachineCoreBlock;
import rearth.oritech.block.entity.interaction.DronePortEntity;
import rearth.oritech.block.entity.interaction.LaserArmBlockEntity;
import rearth.oritech.block.entity.interaction.PowerPoleEntity;
import rearth.oritech.init.BlockContent;
import rearth.oritech.init.ComponentContent;

import java.util.List;

public class LaserTargetDesignator extends Item {
    public LaserTargetDesignator(Properties settings) {
        super(settings);
    }
    
    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        
        var targetPos = context.getClickedPos();
        
        var targetBlockState = context.getLevel().getBlockState(context.getClickedPos());
        if (targetBlockState.getBlock() instanceof MachineCoreBlock && targetBlockState.getValue(MachineCoreBlock.USED)) {
            // target the base instead
            var machineEntity = MachineCoreBlock.getControllerEntity(context.getLevel(), context.getClickedPos());
            if (machineEntity instanceof LaserArmBlockEntity || machineEntity instanceof PowerPoleEntity) {
                targetPos = MachineCoreBlock.getControllerPos(context.getLevel(), targetPos);
                targetBlockState = context.getLevel().getBlockState(targetPos);
            }
        }
        
        if (targetBlockState.getBlock().equals(BlockContent.LASER_ARM_BLOCK)
              && context.getLevel().getBlockEntity(targetPos) instanceof LaserArmBlockEntity laserEntity) {
            
            if (laserEntity.hunterAddons > 0) {
                laserEntity.cycleHunterTargetMode();
                Cues.stepped(context.getPlayer(), laserEntity.hunterTargetMode.ordinal());
                return InteractionResult.SUCCESS;
            } else if (context.getItemInHand().has(ComponentContent.TARGET_POSITION.get())) {
                var target = context.getItemInHand().get(ComponentContent.TARGET_POSITION.get());

                var success = laserEntity.setTargetFromDesignator(target);
                if (success)
                    Cues.done(context.getLevel(), context.getClickedPos());
                return success ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            }
        } else if (targetBlockState.getBlock().equals(BlockContent.DRONE_PORT_BLOCK)
              && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof DronePortEntity dronePortEntity
              && context.getItemInHand().has(ComponentContent.TARGET_POSITION.get())) {
            var target = context.getItemInHand().get(ComponentContent.TARGET_POSITION.get());
            
            var success = dronePortEntity.setTargetFromDesignator(target);
            if (success) {
                Cues.done(context.getLevel(), context.getClickedPos());
            } else {
                Cues.no(context.getPlayer(), context.getClickedPos());
            }
            return success ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        } else if (context.getLevel().getBlockEntity(targetPos) instanceof PowerPoleEntity powerPole && context.getItemInHand().has(ComponentContent.TARGET_POSITION.get())) {
            
            var target = context.getItemInHand().get(ComponentContent.TARGET_POSITION.get());
            powerPole.assignNewTarget(target, context.getPlayer());
            context.getItemInHand().remove(ComponentContent.TARGET_POSITION.get());
            return InteractionResult.SUCCESS;
        }
        
        if (!targetBlockState.getBlock().equals(Blocks.AIR)) {
            Oritech.LOGGER.debug(targetBlockState.toString());
            
            context.getItemInHand().set(ComponentContent.TARGET_POSITION.get(), context.getClickedPos());
            Cues.done(context.getLevel(), context.getClickedPos());
            
            return InteractionResult.SUCCESS;
        }
        
        return super.useOn(context);
    }
    
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag type) {
        super.appendHoverText(stack, context, tooltip, type);
        
        if (stack.has(ComponentContent.TARGET_POSITION.get())) {
            var data = stack.get(ComponentContent.TARGET_POSITION.get());
            tooltip.add(Component.translatable("tooltip.oritech.target_designator.set_to", data.toShortString()));
        } else {
            tooltip.add(Component.translatable("tooltip.oritech.target_designator.no_target"));
        }
    }
}
